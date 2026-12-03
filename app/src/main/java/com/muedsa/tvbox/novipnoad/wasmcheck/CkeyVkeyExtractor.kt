package com.muedsa.tvbox.novipnoad.wasmcheck

import com.muedsa.tvbox.novipnoad.wasmcheck.hash.Djb2
import com.muedsa.tvbox.novipnoad.wasmcheck.js.FingerprintParams
import com.muedsa.tvbox.novipnoad.wasmcheck.js.FingerprintV5
import com.muedsa.tvbox.novipnoad.wasmcheck.js.JsFingerprintExtractor
import com.muedsa.tvbox.novipnoad.wasmcheck.js.WasmBlobExtractor
import com.muedsa.tvbox.novipnoad.wasmcheck.wasm.MiniInterpreter
import com.muedsa.tvbox.novipnoad.wasmcheck.wasm.WasmModule

/**
 * 完整性检查脚本的指纹形态。
 *
 * 站点目前会下发两种脚本：
 *  - v4：指纹拼成字符串 → DJB2 作为种子，wasm 只导入 `env.auth`；
 *  - v5：指纹收集成数组 → FNV-1a 作为种子，wasm 导入 `env.auth` 与 `env.step`。
 */
internal sealed interface IntegrityProfile {

    /** v4：字符串指纹 + DJB2，追加检测段需要「多 → 少」回退。 */
    data class V4(val params: FingerprintParams) : IntegrityProfile

    /** v5：数组指纹 + FNV-1a + `env.step`。 */
    data class V5(val values: List<Int>) : IntegrityProfile {
        /** 映射成通用的指纹视图，便于日志与手动派生。 */
        fun asFingerprintParams(): FingerprintParams = FingerprintParams(
            gridWidth = values[0],
            canvasOk = true,
            domOk = true,
            cssWidth = values[3],
            extraMagics = values.drop(4),
        )
    }
}

/**
 * 门面：从完整性检查 JS 或 Wasm 字节中派生 `ckey / vkey`。
 *
 * 用法：
 * ```kotlin
 * val ex = CkeyVkeyExtractor.fromJs(js)      // 自动识别 v4 / v5 并提取指纹
 *
 * // 1) 直接出结果（使用自动提取的指纹）
 * val (ckey, vkey) = ex.deriveKeys()
 *
 * // 2) 手动指定指纹（真实浏览器实测值，v4 语义）
 * val (ckey, vkey) = ex.deriveKeys(FingerprintParams(gridWidth=132, true, true, 179))
 *
 * // 3) 给定 hash
 * val (ckey, vkey) = ex.deriveKeys(hash = 1234567890)
 * ```
 */
class CkeyVkeyExtractor internal constructor(
    private val wasmBytes: ByteArray,
    private val profile: IntegrityProfile?,
) {

    /** 使用 32 位 hash 派生；v5 脚本会同时提供 `env.step` 回调。 */
    fun deriveKeys(hash: Int): Pair<String, String> = execute(hash, stepFor(profile))

    /** 使用显式指纹（v4 语义）派生。 */
    fun deriveKeys(fp: FingerprintParams): Pair<String, String> =
        deriveKeys(Djb2.envHash(fp))

    /**
     * 使用自动提取的指纹派生。
     *
     * v4：站点会不定期往指纹串末尾追加检测段（例如 location 检测），追加段的数量
     * 只能从 JS 里推断，因此按「保留全部追加段 → 逐级减少」的顺序试，返回第一个
     * 格式正常的 ckey/vkey，避免指纹对不上时静默产出乱码。
     *
     * v5：指纹数组已知，直接按 FNV-1a 种子 + `env.step` 混入。
     */
    fun deriveKeys(): Pair<String, String> = when (val current = profile) {
        null -> throw IllegalStateException(
            "该实例未携带指纹，请使用 deriveKeys(fp) / deriveKeys(hash)，" +
                    "或改用 CkeyVkeyExtractor.fromJs(js) 创建",
        )
        is IntegrityProfile.V5 -> deriveV5(current)
        is IntegrityProfile.V4 -> deriveV4(current)
    }

    /** 查看自动提取到的指纹（从 fromWasm 创建时为 null）。 */
    fun fingerprint(): FingerprintParams? = when (val current = profile) {
        null -> null
        is IntegrityProfile.V4 -> current.params
        is IntegrityProfile.V5 -> current.asFingerprintParams()
    }

    /** 自动识别到的脚本版本（`v4` / `v5`）；未携带指纹时为 null。 */
    fun variant(): String? = when (profile) {
        null -> null
        is IntegrityProfile.V4 -> "v4"
        is IntegrityProfile.V5 -> "v5"
    }

    private fun deriveV4(current: IntegrityProfile.V4): Pair<String, String> {
        val params = current.params
        var first: Pair<String, String>? = null
        for (count in params.extraMagics.size downTo 0) {
            val keys = deriveKeys(
                Djb2.envHash(params.copy(extraMagics = params.extraMagics.take(count))),
            )
            if (first == null) first = keys
            if (looksLikeKeys(keys)) return keys
        }
        return checkNotNull(first)
    }

    private fun deriveV5(current: IntegrityProfile.V5): Pair<String, String> {
        val values = current.values
        val keys = execute(FingerprintV5.seed(values)) { index, state ->
            FingerprintV5.step(values, index, state)
        }
        check(looksLikeKeys(keys)) { "完整性检查脚本（v5）派生出的 ckey/vkey 格式异常" }
        return keys
    }

    /** 用给定种子执行 wasm，并从线性内存读回 ckey / vkey。 */
    private fun execute(seed: Int, step: ((Int, Int) -> Int)?): Pair<String, String> {
        val module = WasmModule(wasmBytes)
        var ckey = ""
        var vkey = ""
        val interpreter = MiniInterpreter(
            module = module,
            host = { cp, cl, vp, vl ->
                ckey = String(module.memory, cp, cl, Charsets.ISO_8859_1)
                vkey = String(module.memory, vp, vl, Charsets.ISO_8859_1)
            },
            step = step,
        )
        val runIdx = if (module.runFuncIdx >= 0) module.runFuncIdx else module.numImportedFuncs
        interpreter.run(runIdx, seed)
        return ckey to vkey
    }

    private fun stepFor(profile: IntegrityProfile?): ((Int, Int) -> Int)? =
        when (profile) {
            is IntegrityProfile.V5 -> { index, state ->
                FingerprintV5.step(profile.values, index, state)
            }
            else -> null
        }

    /** 正常输出：ckey 是 40 位小写十六进制，vkey 是 JSON 对象。 */
    private fun looksLikeKeys(keys: Pair<String, String>): Boolean {
        val (ckey, vkey) = keys
        return ckey.length == CKEY_HEX_LENGTH &&
                ckey.all { it in HEX_DIGITS } &&
                vkey.startsWith("{")
    }

    companion object {

        /**
         * 从完整 JS 源码创建：按脚本结构识别 v4 / v5，并自动提取指纹。
         * 指纹提取失败时仍可创建实例，只是调用无参 deriveKeys() 会抛异常。
         */
        fun fromJs(js: String): CkeyVkeyExtractor {
            val wasm = WasmBlobExtractor.extractWasmBytes(js)
            val profile = if (FingerprintV5.matches(js)) {
                runCatching { IntegrityProfile.V5(FingerprintV5.extractValues(js)) }.getOrNull()
            } else {
                runCatching { IntegrityProfile.V4(JsFingerprintExtractor.extract(js)) }.getOrNull()
            }
            return CkeyVkeyExtractor(wasm, profile)
        }

        /** 只有 Wasm 字节时使用，需要手动传指纹或 hash。 */
        fun fromWasm(wasmBytes: ByteArray): CkeyVkeyExtractor =
            CkeyVkeyExtractor(wasmBytes, null)

        private const val CKEY_HEX_LENGTH = 40
        private const val HEX_DIGITS = "0123456789abcdef"
    }
}
