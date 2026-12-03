package com.muedsa.tvbox.novipnoad.util

import org.junit.Assert.assertEquals
import org.junit.Test

/** 标题智能拆分：覆盖线上常见的 5 类输入。 */
class TitleParserTest {

    @Test
    fun prefixAndSuffix() {
        assertEquals(
            ParsedTitle(title = "奥德赛 (2026)", subtitle = "历史/奇幻"),
            TitleParser.parse("【历史/奇幻】奥德赛 (2026)【中英字幕】"),
        )
    }

    @Test
    fun multipleSuffixesAreDropped() {
        assertEquals(
            ParsedTitle(title = "天才保姆 The Nanny S06E09", subtitle = "美剧"),
            TitleParser.parse("【美剧】天才保姆 The Nanny S06E09【大大字幕组】【更新至9集】"),
        )
    }

    @Test
    fun withoutPrefixOnlySuffixIsDropped() {
        assertEquals(
            ParsedTitle(title = "雷神4 (2022)", subtitle = ""),
            TitleParser.parse("雷神4 (2022)【官方中字】"),
        )
        assertEquals(
            ParsedTitle(title = "普通标题", subtitle = ""),
            TitleParser.parse("普通标题"),
        )
    }

    @Test
    fun collapsesConsecutiveSpaces() {
        assertEquals(
            ParsedTitle(title = "误杀瞒天记3 (2026)", subtitle = "惊悚/犯罪"),
            TitleParser.parse("【惊悚/犯罪】误杀瞒天记3  (2026)【官方中字】"),
        )
    }

    @Test
    fun onlyBracketsKeepsOriginal() {
        assertEquals(
            ParsedTitle(title = "【暂无资源】", subtitle = ""),
            TitleParser.parse("【暂无资源】"),
        )
    }
}
