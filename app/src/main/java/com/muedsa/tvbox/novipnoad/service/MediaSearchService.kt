package com.muedsa.tvbox.novipnoad.service

import com.muedsa.tvbox.api.data.MediaCard
import com.muedsa.tvbox.api.data.MediaCardRow
import com.muedsa.tvbox.api.service.IMediaSearchService
import com.muedsa.tvbox.novipnoad.NoVipNoadConst
import com.muedsa.tvbox.novipnoad.util.TitleParser
import com.muedsa.tvbox.tool.checkSuccess
import com.muedsa.tvbox.tool.feignChrome
import com.muedsa.tvbox.tool.get
import com.muedsa.tvbox.tool.parseHtml
import com.muedsa.tvbox.tool.toRequestBuild
import okhttp3.OkHttpClient

class MediaSearchService(
    private val okHttpClient: OkHttpClient
) : IMediaSearchService {

    override suspend fun searchMedias(query: String): MediaCardRow {
        val body = "${NoVipNoadConst.URL}/?s=$query".toRequestBuild()
            .feignChrome()
            .get(okHttpClient = okHttpClient)
            .checkSuccess()
            .parseHtml()
            .body()
        return MediaCardRow(
            title = "search list",
            cardWidth = NoVipNoadConst.CARD_WIDTH,
            cardHeight = NoVipNoadConst.CARD_HEIGHT,
            list = body.select("#body #content .search-listing-content .video-item").map {
                val aEl = it.selectFirst(".item-thumbnail a")!!
                val imgEl = it.selectFirst(".item-thumbnail img")!!
                val detailUrl = aEl.attr("href").removePrefix(NoVipNoadConst.URL)
                // 标题统一拆成「正题 + 类型」；带【类型】前缀时优先用类型作子标题
                val parsed = TitleParser.parse(it.selectFirst(".item-head h3")!!.text())
                val subtitle = parsed.subtitle.ifEmpty {
                    it.selectFirst(".blog-excerpt")?.text()?.trim().orEmpty()
                }
                MediaCard(
                    id = detailUrl,
                    title = parsed.title,
                    detailUrl = detailUrl,
                    coverImageUrl = imgEl.attr("data-original"),
                    coverImageHttpHeaders = NoVipNoadConst.IMAGE_HTTP_HEADERS,
                    subTitle = subtitle.ifEmpty { null },
                )
            }
        )
    }
}