package com.muedsa.tvbox.novipnoad.wasmcheck.js

/**
 * v5 完整性检查脚本（数组指纹 + FNV-1a）的识别、提取与哈希。
 *
 * 与 v4 的区别：
 *  - 指纹不再拼成字符串，而是按顺序收集成数字数组 `M`；
 *  - `grid-template-columns` 改成单独的 `p.style.gridTemplateColumns` 赋值，
 *    列宽不在 cssText 里；
 *  - 检测魔数写成表达式 `(A*B*el+C)`，浏览器里 `el = Node.ELEMENT_NODE = 1`；
 *  - cssWidth 的高优先级选择器是 `#id>.class`（没有空格）；
 *  - 种子哈希从 DJB2 换成 FNV-1a（按 13 位循环右移）；
 *  - wasm 通过 `env.step` 导入按 `M[i % M.length]` 混入指纹。
 */
internal object FingerprintV5 {

    /** 浏览器里 `window.Node.ELEMENT_NODE` 恒为 1，魔数表达式按 `el = 1` 计算。 */
    private const val ELEMENT_NODE = 1

    private val ARRAY_SCRIPT = Regex("""var\s+M\s*=\s*\[""")
    private val ARRAY_MAGIC = Regex("""\(\s*(\d+)\s*\*\s*(\d+)\s*\*el\s*\+\s*(\d+)\s*\)""")
    private val ARRAY_GRID_CSS = Regex("""\.style\.cssText\s*=\s*'([^']*display:grid[^']*)'""")
    private val ARRAY_GRID_COLUMNS =
        Regex("""\.style\.gridTemplateColumns\s*=\s*'(\d+)px\s+1fr\s+(\d+)px'""")
    private val ARRAY_CSS_TEXT = Regex("""\.textContent\s*=\s*'([^']*!important[^']*)'""")

    /** 允许 `#id>.class` 与 `#id .class` 两种写法，否则会错误地退回第一个 width。 */
    private val ARRAY_HIGH_RULE =
        Regex("""#[\w-]+\s*(?:>|\s)\s*\.[\w-]+\s*\{[^}]*?width\s*:\s*(\d+)px\s*!important""")
    private val GRID_WIDTH = Regex("""(?<!min-)width:\s*(\d+)px""")
    private val FIRST_WIDTH = Regex("""width\s*:\s*(\d+)px""")

    /** 是否为 v5（数组指纹）脚本。 */
    fun matches(js: String): Boolean = ARRAY_SCRIPT.containsMatchIn(js)

    /**
     * 提取指纹数组 `M`，顺序与脚本一致：
     * `[gridWidth, canvas, dom, cssWidth, ...追加检测]`。
     */
    fun extractValues(js: String): List<Int> {
        val cssText = ARRAY_GRID_CSS.find(js)?.groupValues?.get(1)
            ?: error("未找到 grid 测试的 style.cssText")
        val widthMatch = GRID_WIDTH.find(cssText)
            ?: error("未解析到 grid 测试的 width:Npx")
        val columns = ARRAY_GRID_COLUMNS.find(js)
            ?: error("未解析到 gridTemplateColumns: Npx 1fr Mpx")
        val gridWidth = widthMatch.groupValues[1].toInt() -
                columns.groupValues[1].toInt() - columns.groupValues[2].toInt()

        val cssWidth = extractCssWidth(js)

        val magics = ARRAY_MAGIC.findAll(js).map {
            it.groupValues[1].toInt() * it.groupValues[2].toInt() * ELEMENT_NODE +
                    it.groupValues[3].toInt()
        }.toList()
        require(magics.size >= 3) { "未能从完整性检查脚本中提取检测魔数" }

        return listOf(gridWidth, magics[0], magics[1], cssWidth) + magics.drop(2)
    }

    private fun extractCssWidth(js: String): Int {
        val cssText = ARRAY_CSS_TEXT.find(js)?.groupValues?.get(1)
            ?: error("未找到含 !important 的 textContent")
        ARRAY_HIGH_RULE.find(cssText)?.let { return it.groupValues[1].toInt() }
        FIRST_WIDTH.find(cssText)?.let { return it.groupValues[1].toInt() }
        error("未能从 CSS 规则中提取宽度")
    }

    /**
     * v5 种子：FNV-1a 变体（对数组而不是字符串）。
     *
     * ```js
     * var h=0x811c9dc5;
     * for (var k=0;k<m.length;k++){h=Math.imul(h^m[k],16777619);h=(h<<13)|(h>>>19);}
     * return h|0;
     * ```
     */
    fun seed(values: List<Int>): Int {
        var hash = 0x811C9DC5.toInt()
        for (value in values) {
            hash = (hash xor value) * 16777619
            hash = (hash shl 13) or (hash ushr 19)
        }
        return hash
    }

    /**
     * v5 的 `env.step(i32 index, i32 state) -> i32`：按 `M[i % M.length]` 混入指纹。
     *
     * ```js
     * var m=M[i%M.length];
     * var s=(Math.imul(state,16777619)^m^Math.imul(i,1013904223));
     * s=(s<<7)|(s>>>25);
     * ```
     */
    fun step(values: List<Int>, index: Int, state: Int): Int {
        val magic = values[index.mod(values.size)]
        val mixed = (state * 16777619) xor magic xor (index * 1013904223)
        return (mixed shl 7) or (mixed ushr 25)
    }
}
