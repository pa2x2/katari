package app.katari.sync.client.localsource.file

import tachiyomi.source.local.title.LocalTitleFile
import app.katari.sync.data.Sync_local_source_copies as Copy

/** Whether [file] is still the one this was written of, as far as that shows without reading it. */
internal fun Copy.describes(file: LocalTitleFile): Boolean =
    disk_size == file.size && modified_at == file.modifiedAt && is_picture_folder == file.isPictureFolder
