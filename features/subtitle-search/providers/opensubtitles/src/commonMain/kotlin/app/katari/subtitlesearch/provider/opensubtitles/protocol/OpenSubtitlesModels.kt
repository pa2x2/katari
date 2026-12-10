package app.katari.subtitlesearch.provider.opensubtitles.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class SearchPage(
    @SerialName("total_pages") val totalPages: Int = 1,
    val data: List<SearchEntry> = emptyList(),
)

@Serializable
internal data class SearchEntry(val attributes: SubtitleAttributes)

@Serializable
internal data class SubtitleAttributes(
    val language: String? = null,
    @SerialName("download_count") val downloadCount: Int = 0,
    @SerialName("hearing_impaired") val hearingImpaired: Boolean = false,
    @SerialName("from_trusted") val fromTrusted: Boolean = false,
    @SerialName("foreign_parts_only") val foreignPartsOnly: Boolean = false,
    @SerialName("ai_translated") val aiTranslated: Boolean = false,
    @SerialName("machine_translated") val machineTranslated: Boolean = false,
    val release: String? = null,
    val files: List<SubtitleFile> = emptyList(),
)

@Serializable
internal data class SubtitleFile(
    @SerialName("file_id") val fileId: Long,
    @SerialName("file_name") val fileName: String? = null,
)

@Serializable
internal data class DownloadRequest(@SerialName("file_id") val fileId: Long)

/** [remaining] is -1 once none are left; [resetTimeUtc] is ISO 8601, such as "2026-12-11T00:00:00.000Z". */
@Serializable
internal data class DownloadAnswer(
    val link: String? = null,
    @SerialName("file_name") val fileName: String? = null,
    val requests: Int? = null,
    val remaining: Int? = null,
    @SerialName("reset_time_utc") val resetTimeUtc: String? = null,
)

@Serializable
internal data class LoginRequest(val username: String, val password: String)

/** [baseUrl] is the host the account is served from, such as "vip-api.opensubtitles.com" for a VIP one. */
@Serializable
internal data class LoginAnswer(
    val user: LoginUser,
    val token: String,
    @SerialName("base_url") val baseUrl: String,
)

@Serializable
internal data class LoginUser(@SerialName("allowed_downloads") val allowedDownloads: Int)

@Serializable
internal data class UserInfoAnswer(val data: UserInfo)

@Serializable
internal data class UserInfo(
    @SerialName("allowed_downloads") val allowedDownloads: Int,
    @SerialName("remaining_downloads") val remainingDownloads: Int,
)
