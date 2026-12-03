package com.muedsa.tvbox.novipnoad.util

/** 拆分后的标题。 */
data class ParsedTitle(
    /** 去掉前后【】的正题。 */
    val title: String,
    /** 前缀【】里的内容，通常是类型（如 `历史/奇幻`）；没有则为空串。 */
    val subtitle: String,
)

/**
 * 智能拆分站点标题。
 *
 * 站点标题形如 `【历史/奇幻】奥德赛 (2026)【中英字幕】`：
 *  - 前缀 `【历史/奇幻】` 作为子标题；
 *  - 中间 `奥德赛 (2026)` 作为标题；
 *  - 结尾的 `【中英字幕】` 直接丢弃（可能连续多个）。
 *
 * 没有前缀时只去结尾后缀；整条标题只有【】时原样返回，避免出现空标题。
 * 连续空白（含不换行空格）压缩成一个空格，避免标题里出现双空格。
 */
object TitleParser {

    private val WHITESPACE = Regex("""[\s\u00a0]+""")

    /** 标题开头的【类型】前缀。 */
    private val PREFIX = Regex("""^【([^】]+)】""")

    /** 标题末尾的一个或多个【】后缀（字幕、更新状态等）。 */
    private val SUFFIX = Regex("""(?:\s*【[^】]*】)+\s*$""")

    fun parse(raw: String): ParsedTitle {
        val text = normalize(raw)
        val prefix = PREFIX.find(text)
            ?: return ParsedTitle(title = stripSuffix(text).ifEmpty { text }, subtitle = "")
        val rest = stripSuffix(text.substring(prefix.range.last + 1))
        if (rest.isEmpty()) {
            // 整条标题只有【】时保持原样，避免空标题
            return ParsedTitle(title = text, subtitle = "")
        }
        return ParsedTitle(title = rest, subtitle = prefix.groupValues[1].trim())
    }

    private fun stripSuffix(text: String): String = SUFFIX.replace(text, "").trim()

    private fun normalize(text: String): String = WHITESPACE.replace(text, " ").trim()
}
