package tachiyomi.source.local.server

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** A file of a title couldn't be brought here from the server. */
class ServerFileException(val problem: ServerFileProblem, cause: Throwable? = null) :
    Exception("Can't download a file of a local title: $problem", cause)

/** Why a file of a title can't come here from the server, with the [message] that tells the person. */
enum class ServerFileProblem(val message: StringResource) {
    SERVER_UNREACHABLE(MR.strings.local_file_server_unreachable),

    /** The device that has it is still sending it. */
    NOT_SENT_YET(MR.strings.local_file_not_sent_yet),
    GONE_FROM_SERVER(MR.strings.local_file_gone_from_server),
    NO_SPACE(MR.strings.local_file_no_space),
    STORAGE_UNAVAILABLE(MR.strings.local_file_storage_unavailable),

    /** The storage here can't hold a file or folder called so, as on Android names with a colon in them. */
    NAME_NOT_ALLOWED(MR.strings.local_file_name_not_allowed),

    /** Its bytes don't match its name. */
    DAMAGED(MR.strings.local_file_damaged),
}
