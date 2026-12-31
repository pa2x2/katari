package app.katari.sync.server.web.page.localsource.editor

import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH

/** Takes a [app.katari.sync.server.localtitle.editor.TitleDraft] and answers with what the server makes of it. */
internal const val ARRANGE_TITLE_PATH = "$LOCAL_SOURCE_PATH/arrange"

/** Under it, each file is sent to an id that the page made up for it. */
internal const val TITLE_UPLOADS_PATH = "$LOCAL_SOURCE_PATH/uploads"

/** Takes a [LinkedPicture] and answers with the picture itself. */
internal const val LINKED_PICTURE_PATH = "$LOCAL_SOURCE_PATH/linked-picture"

/** Takes a [LookUp] and answers with a [LookUpAnswer]. */
internal const val LOOK_UP_PATH = "$LOCAL_SOURCE_PATH/look-up"

/** Takes a [DescriptionLookUp] and answers with a [DescriptionAnswer]. */
internal const val LOOK_UP_DESCRIPTION_PATH = "$LOOK_UP_PATH/description"

/** Answers with [app.katari.sync.server.localtitle.UsedDetails]. */
internal const val USED_DETAILS_PATH = "$LOCAL_SOURCE_PATH/used-details"

/** Under it is each zip that a [ZipAnswer] names. */
internal const val TITLE_ZIPS_PATH = "$LOCAL_SOURCE_PATH/zips"

/** Takes [app.katari.sync.server.localtitle.editor.TitleChanges] and answers with a [SaveAnswer]. */
internal const val SAVE_TITLE_PATH = "$LOCAL_SOURCE_PATH/save"
