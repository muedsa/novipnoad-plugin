package com.muedsa.tvbox.novipnoad.wasmcheck

import com.muedsa.tvbox.novipnoad.wasmcheck.js.FingerprintParams
import com.muedsa.tvbox.novipnoad.wasmcheck.js.FingerprintV5
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 线上第 5 版完整性检查脚本（2026-12-03 抓取，存为测试资源）。
 *
 * 与 v4 的差异：
 *  - 指纹收集成数组 `M`：列宽单独赋值、魔数是 `A*B*el+C` 表达式、
 *    cssWidth 的高优先级选择器是 `#id>.class`；
 *  - 种子从 DJB2 换成 FNV-1a；
 *  - wasm 新增 `env.step` 导入，指令集用到 `call_indirect` 与 i32 读写。
 *
 * 黄金值由线上脚本推导，并与 Plugscape 参考实现逐项对齐。
 */
class CkeyVkeyExtractorV5Test {

    private val js = resource("wasm/integrity-v5.js")

    @Test
    fun extractsFingerprintArray() {
        assertEquals(GOLDEN_VALUES, FingerprintV5.extractValues(js))
    }

    @Test
    fun seedMatchesGolden() {
        assertEquals(GOLDEN_SEED, FingerprintV5.seed(GOLDEN_VALUES))
    }

    @Test
    fun derivesGoldenKeys() {
        val extractor = CkeyVkeyExtractor.fromJs(js)
        assertEquals("v5", extractor.variant())
        assertEquals(
            FingerprintParams(
                gridWidth = 136,
                canvasOk = true,
                domOk = true,
                cssWidth = 156,
                extraMagics = listOf(85879),
            ),
            extractor.fingerprint(),
        )

        val (ckey, vkey) = extractor.deriveKeys()
        assertEquals(GOLDEN_CKEY, ckey)
        assertEquals(decodeGolden(GOLDEN_VKEY_BASE64), vkey)
    }

    @Test
    fun v4ScriptStaysOnV4Path() {
        val v4 = CkeyVkeyExtractor.fromJs(resource("wasm/integrity-v4.js"))
        assertEquals("v4", v4.variant())
    }

    private fun resource(path: String): String =
        requireNotNull(javaClass.classLoader?.getResourceAsStream(path)) { "缺少测试资源 $path" }
            .use { it.readBytes().decodeToString() }

    private companion object {
        /** 指纹数组：gridWidth, canvas, dom, cssWidth, location。 */
        val GOLDEN_VALUES = listOf(136, 60338, 41697, 156, 85879)

        /** FNV-1a 种子。 */
        const val GOLDEN_SEED = -42098959

        const val GOLDEN_CKEY = "96a3f805ce6ed253f82317d4042b27c32df978e2"

        /** `{"ref":"https://www.novipnoad.uk/movie/155144.html",...}`。 */
        const val GOLDEN_VKEY_BASE64 =
            "eyJyZWYiOiJodHRwczovL3d3dy5ub3ZpcG5vYWQudWsvbW92aWUvMTU1MTQ0Lmh0bWwiLCJpcCI6IjE4MC4xNjUuMjguMTgzIiwidGltZSI6IjE3OTYyODM0NjYifQ=="
    }
}
