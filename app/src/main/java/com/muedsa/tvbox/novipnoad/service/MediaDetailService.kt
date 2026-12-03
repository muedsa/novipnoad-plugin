package com.muedsa.tvbox.novipnoad.service

import com.muedsa.tvbox.api.data.DanmakuData
import com.muedsa.tvbox.api.data.DanmakuDataFlow
import com.muedsa.tvbox.api.data.MediaCard
import com.muedsa.tvbox.api.data.MediaCardRow
import com.muedsa.tvbox.api.data.MediaCardType
import com.muedsa.tvbox.api.data.MediaDetail
import com.muedsa.tvbox.api.data.MediaEpisode
import com.muedsa.tvbox.api.data.MediaHttpSource
import com.muedsa.tvbox.api.data.MediaPlaySource
import com.muedsa.tvbox.api.data.MediaSniffingSource
import com.muedsa.tvbox.api.data.SavedMediaCard
import com.muedsa.tvbox.api.service.IMediaDetailService
import com.muedsa.tvbox.novipnoad.NoVipNoadConst
import com.muedsa.tvbox.novipnoad.model.PlayInfo
import com.muedsa.tvbox.novipnoad.model.VKey
import com.muedsa.tvbox.novipnoad.model.VideoUrlInfo
import com.muedsa.tvbox.novipnoad.util.JsonDecrypt
import com.muedsa.tvbox.novipnoad.util.TitleParser
import com.muedsa.tvbox.novipnoad.wasmcheck.CkeyVkeyExtractor
import com.muedsa.tvbox.tool.ChromeUserAgent
import com.muedsa.tvbox.tool.LenientJson
import com.muedsa.tvbox.tool.checkSuccess
import com.muedsa.tvbox.tool.feignChrome
import com.muedsa.tvbox.tool.get
import com.muedsa.tvbox.tool.parseHtml
import com.muedsa.tvbox.tool.stringBody
import com.muedsa.tvbox.tool.toRequestBuild
import okhttp3.OkHttpClient
import org.jsoup.nodes.Element
import timber.log.Timber

class MediaDetailService(
    private val okHttpClient: OkHttpClient
) : IMediaDetailService {

    override suspend fun getDetailData(mediaId: String, detailUrl: String): MediaDetail {
        val pageUrl = "${NoVipNoadConst.URL}$detailUrl"
        val doc = pageUrl.toRequestBuild()
            .feignChrome()
            .get(okHttpClient = okHttpClient)
            .checkSuccess()
            .parseHtml()
        val body = doc.body()
        val videoItemEl = body.selectFirst("#content .video-item")!!
        // 详情标题与列表统一：只展示正题，前缀里的类型进子标题
        val parsedTitle = TitleParser.parse(videoItemEl.selectFirst("h1")!!.text())
        val title = parsedTitle.title
        val imgUrl = doc.head().selectFirst("meta[property=\"og:image\"]")
            ?.attr("content")
            ?: ""
        var description = videoItemEl.selectFirst(".item-content p")!!.text().trim()
        videoItemEl.selectFirst(".item-content .item-tax-list")!!.children().forEach {
            val text = it.text().trim()
            if (text.isNotBlank()) {
                description += "\n$text"
            }
        }
        return MediaDetail(
            id = mediaId,
            title = title,
            subTitle = parsedTitle.subtitle.ifEmpty { null },
            description = description,
            detailUrl = detailUrl,
            backgroundImageUrl = imgUrl,
            backgroundImageHttpHeaders = NoVipNoadConst.IMAGE_HTTP_HEADERS,
            playSourceList = getMediaPlaySource(body = body, title = title, pageUrl = pageUrl),
            favoritedMediaCard = SavedMediaCard(
                id = mediaId,
                title = title,
                detailUrl = detailUrl,
                subTitle = parsedTitle.subtitle.ifEmpty { null },
                coverImageUrl = imgUrl,
                coverImageHttpHeaders = NoVipNoadConst.IMAGE_HTTP_HEADERS,
                cardWidth = NoVipNoadConst.CARD_WIDTH,
                cardHeight = NoVipNoadConst.CARD_HEIGHT,
            ),
            rows = getDetailRows(body = body)
        )
    }

    private fun getMediaPlaySource(
        body: Element,
        title: String,
        pageUrl: String
    ): List<MediaPlaySource> {
        val playInfoJson = PLAY_INFO_REGEX.find(body.html())?.groups?.get(1)?.value
        if (playInfoJson.isNullOrEmpty()) {
            return emptyList()
        }
        val playInfo = LenientJson.decodeFromString<PlayInfo>(playInfoJson)
        val episodeList = if (playInfo.vid.isNotBlank()) {
            listOf(
                MediaEpisode(
                    id = playInfo.vid,
                    name = title,
                    flag5 = playInfo.vid,
                    flag6 = playInfo.pkey,
                    flag7 = pageUrl
                )
            )
        } else {
            body.select("#content .tm-multilink .multilink-btn[data-vid]").map { btnEl ->
                val vid = btnEl.attr("data-vid")
                val eTitle = btnEl.text().trim()
                MediaEpisode(
                    id = vid,
                    name = eTitle,
                    flag5 = vid,
                    flag6 = playInfo.pkey,
                    flag7 = pageUrl
                )
            }
        }
        return listOf(
            MediaPlaySource(
                id = "novipnoad",
                name = "novipnoad",
                episodeList = episodeList
            )
        )
    }

    private fun getDetailRows(body: Element): List<MediaCardRow> {
        return buildList {
            val navItemCards =
                body.select("#content .simple-navigation .row .simple-navigation-item")
                    .mapIndexedNotNull { index, it ->
                        if (it.children().isNotEmpty()) {
                            val aEl = it.selectFirst("a")!!
                            val detailUrl = aEl.attr("href").removePrefix(NoVipNoadConst.URL)
                            val parsed = TitleParser.parse(
                                it.selectFirst(".simple-navigation-item-content h4")!!.text(),
                            )
                            MediaCard(
                                id = detailUrl,
                                title = parsed.title,
                                detailUrl = detailUrl,
                                subTitle = parsed.subtitle.ifEmpty { null },
                                backgroundColor = NoVipNoadConst.CARD_COLORS[index % NoVipNoadConst.CARD_COLORS.size]
                            )
                        } else null
                    }
            if (navItemCards.isNotEmpty()) {
                add(
                    MediaCardRow(
                        title = "Next&Previous",
                        list = navItemCards,
                        cardWidth = NoVipNoadConst.CARD_WIDTH,
                        cardHeight = NoVipNoadConst.CARD_HEIGHT / 2,
                        cardType = MediaCardType.NOT_IMAGE
                    )
                )
            }
            val relatedItemCards =
                body.select("#content .related-single .smart-box-content .video-item").map {
                    val aEl = it.selectFirst(".item-thumbnail a")!!
                    val imgEl = it.selectFirst(".item-thumbnail img")!!
                    val detailUrl = aEl.attr("href").removePrefix(NoVipNoadConst.URL)
                    // 关联视频与列表一致：正题 + 类型子标题
                    val parsed = TitleParser.parse(it.selectFirst(".item-head h3")!!.text())
                    MediaCard(
                        id = detailUrl,
                        title = parsed.title,
                        detailUrl = detailUrl,
                        subTitle = parsed.subtitle.ifEmpty { null },
                        coverImageUrl = imgEl.attr("data-original"),
                        coverImageHttpHeaders = NoVipNoadConst.IMAGE_HTTP_HEADERS,
                    )
                }
            if (relatedItemCards.isNotEmpty()) {
                add(
                    MediaCardRow(
                        title = "关联视频",
                        list = relatedItemCards,
                        cardWidth = NoVipNoadConst.CARD_WIDTH,
                        cardHeight = NoVipNoadConst.CARD_HEIGHT,
                        cardType = MediaCardType.STANDARD
                    )
                )
            }
        }
    }

    override suspend fun getEpisodePlayInfo(
        playSource: MediaPlaySource,
        episode: MediaEpisode
    ): MediaHttpSource {
        return try {
            parseEpisodePlayInfo(episode = episode)
        } catch (throwable: Throwable) {
            Timber.e(throwable, "解析视频地址失败")
            MediaSniffingSource(
                url = episode.flag7 ?: throw RuntimeException("解析视频地址失败 ref"),
                httpHeaders = mapOf(
                    "Origin" to NoVipNoadConst.URL,
                    "User-Agent" to ChromeUserAgent
                )
            )
        }
    }

    fun parseEpisodePlayInfo(
        episode: MediaEpisode
    ): MediaHttpSource {
        if (episode.flag5.isNullOrEmpty()
            || episode.flag6.isNullOrEmpty()
            || episode.flag7.isNullOrEmpty()
        ) {
            throw RuntimeException("解析视频地址失败 vid&pkey&ref")
        }
        val videoUrlInfo = parseVideoUrlInfo(
            vid = episode.flag5!!,
            pKey = episode.flag6!!,
            videoPageUrl = episode.flag7!!
        )
        if (videoUrlInfo.quality.isEmpty()) {
            throw RuntimeException("解析视频地址失败 videoUrlInfo.quality")
        }
        val i =
            if (videoUrlInfo.defaultQuality < videoUrlInfo.quality.size) videoUrlInfo.defaultQuality else 0
        return MediaHttpSource(
            url = videoUrlInfo.quality[i].url,
            httpHeaders = mapOf(
                "Origin" to "${NoVipNoadConst.PLAY_URL}/",
                "User-Agent" to ChromeUserAgent
            )
        )
    }

    fun parseVideoUrlInfo(
        vid: String,
        pKey: String,
        videoPageUrl: String
    ): VideoUrlInfo {
        val (device, encryptedJs) = getDeviceAndEncryptedJs(vid = vid, pKey = pKey, videoPageUrl =videoPageUrl)
        Timber.tag("encryptedJs").d(encryptedJs)
        val (ckey, vkey) = getCkeyVkey(encryptedJs)
        val encryptedVideoUrl = getEncryptedVideoUrl(id = vid, device = device, ckey = ckey, vkey = vkey)
        val decryptedVideoUrl = JsonDecrypt.decrypt(
            ciphertext = encryptedVideoUrl,
            host = NoVipNoadConst.PLAY_HOST,
        )
        Timber.tag("decryptedVideoUrl").d(decryptedVideoUrl)
        return LenientJson.decodeFromString<VideoUrlInfo>(decryptedVideoUrl)
    }

    fun getDeviceAndEncryptedJs(
        vid: String,
        pKey: String,
        videoPageUrl: String
    ): Pair<String, String> {
        val pageBodyHtml = "${NoVipNoadConst.PLAY_URL}/v1/?url=${vid}&pkey=${pKey}&ref=$videoPageUrl"
            .toRequestBuild()
            .feignChrome(referer = "${NoVipNoadConst.URL}/")
            .get(okHttpClient = okHttpClient)
            .checkSuccess()
            .parseHtml()
            .body()
            .html()
        val device = DEVICE_REGEX.find(pageBodyHtml)?.groups?.get(1)?.value
            ?: throw RuntimeException("解析播放信息失败 device")
        val encryptedJs = pageBodyHtml.substringAfter("/*-- 浏览器完整性检查 --*/")
            .substringBefore("</script>")
        Timber.tag("encryptedJs").d(encryptedJs)
        return Pair(device, encryptedJs)
    }

    fun getCkeyVkey(
        encryptedJs: String,
    ): Pair<String, VKey> {
        val extractor = CkeyVkeyExtractor.fromJs(encryptedJs)
        // 脚本版本与指纹是判断「站点改版」的关键信息，先记下来再派生
        Timber.tag("ckey").d("variant=${extractor.variant()} fingerprint=${extractor.fingerprint()}")
        val (ckey, vkeyStr) = extractor.deriveKeys()
        Timber.tag("ckey").d(ckey)
        Timber.tag("vkey").d(vkeyStr)
        val vkey = LenientJson.decodeFromString<VKey>(vkeyStr)
        return Pair(ckey, vkey)
    }

    fun getEncryptedVideoUrl(
        id: String,
        device: String,
        ckey: String,
        vkey: VKey,
    ): String {
        val playerPageBodyHtml = "${NoVipNoadConst.PLAY_URL}/v1/player.php?id=${id}&device=$device"
            .toRequestBuild()
            .feignChrome(referer = "${NoVipNoadConst.URL}/")
            .get(okHttpClient = okHttpClient)
            .checkSuccess()
            .parseHtml()
            .body()
            .html()
        val jsApi = JSAPI_REGEX.find(playerPageBodyHtml)?.groups?.get(1)?.value
            ?: throw RuntimeException("解析播放信息失败 jsapi")
        // jsapi 是脚本资源：必须用资源式请求头。带文档导航标记
        // （Accept: text/html + Upgrade-Insecure-Requests: 1）会被播放器域名的 WAF 403。
        val jsApiContent =
            "${jsApi}?ckey=${ckey.uppercase()}&ref=${vkey.ref}&ip=${vkey.ip}&time=${vkey.time}"
                .toRequestBuild()
                .header("User-Agent", ChromeUserAgent)
                .header("Referer", "${NoVipNoadConst.URL}/")
                .header("Accept", "*/*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Cache-Control", "no-cache")
                .header("Pragma", "no-cache")
                .header("Priority", "u=0, i")
                .header(
                    "Sec-Ch-Ua",
                    "\"Chromium\";v=\"130\", \"Google Chrome\";v=\"130\", \"Not?A_Brand\";v=\"99\""
                )
                .header("Sec-Ch-Ua-Platform", "\"Windows\"")
                .get(okHttpClient = okHttpClient)
                .checkSuccess()
                .stringBody()
        val encryptedVideoUrl = VIDEO_URL_REGEX.find(jsApiContent)?.groups?.get(1)?.value
            ?: throw RuntimeException("解析播放信息失败 videoUrl")
        Timber.tag("encryptedVideoUrl").d(encryptedVideoUrl)
        return encryptedVideoUrl
    }

    override suspend fun getEpisodeDanmakuDataList(episode: MediaEpisode): List<DanmakuData> =
        emptyList()

    override suspend fun getEpisodeDanmakuDataFlow(episode: MediaEpisode): DanmakuDataFlow? = null

    companion object {
        val PLAY_INFO_REGEX = "<script>window.playInfo=(\\{.*?\\});</script>".toRegex()
        // val ID_REGEX = "params\\['id'] = '(\\w+)'".toRegex()
        val DEVICE_REGEX = "params\\['device'] = '(\\w+)'".toRegex()

        val JSAPI_REGEX = "const jsapi = '(.*?)';".toRegex()

        val VIDEO_URL_REGEX =
            "var\\s+videoUrl\\s*=\\s*JSON.decrypt\\(\\s*['\"](.*?)['\"]\\s*\\)\\s*;".toRegex()

    }
}