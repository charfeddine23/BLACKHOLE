package com.example.vault.instagram

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

@Serializable
data class InstagramResolveRequest(
    @SerialName("page_url") val pageUrl: String,
)

@Serializable
data class InstagramCarouselItemDto(
    @SerialName("title") val title: String = "",
    @SerialName("thumbnail") val thumbnail: String? = null,
    @SerialName("duration") val duration: Double = 0.0,
    @SerialName("stream_url") val streamUrl: String = "",
    @SerialName("ext") val ext: String = "mp4",
    @SerialName("quality_label") val qualityLabel: String = "HD",
    @SerialName("width") val width: Int = 0,
    @SerialName("height") val height: Int = 0,
)

@Serializable
data class InstagramResolveResponse(
    @SerialName("normalized_url") val normalizedUrl: String = "",
    @SerialName("shortcode") val shortcode: String? = null,
    @SerialName("title") val title: String = "",
    @SerialName("thumbnail") val thumbnail: String? = null,
    @SerialName("duration") val duration: Double = 0.0,
    @SerialName("stream_url") val streamUrl: String = "",
    @SerialName("ext") val ext: String = "mp4",
    @SerialName("quality_label") val qualityLabel: String = "HD",
    @SerialName("width") val width: Int = 0,
    @SerialName("height") val height: Int = 0,
    @SerialName("carousel_items") val carouselItems: List<InstagramCarouselItemDto> = emptyList(),
    @SerialName("error") val error: String? = null,
)

@Serializable
data class InstagramBackendErrorBody(
    @SerialName("detail") val detail: String? = null,
    @SerialName("error") val error: String? = null,
)

/**
 * Retrofit contract for the BlackHole Python FastAPI + yt-dlp resolver microservice.
 * Strictly receives ONLY sanitized public Instagram URLs — never user session cookies.
 */
interface InstagramResolverApi {
    @POST("api/instagram/resolve")
    suspend fun resolveInstagram(
        @Body request: InstagramResolveRequest,
    ): InstagramResolveResponse

    @GET("health")
    suspend fun health(): okhttp3.ResponseBody
}
