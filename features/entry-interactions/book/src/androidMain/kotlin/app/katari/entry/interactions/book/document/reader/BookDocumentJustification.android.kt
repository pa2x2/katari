package app.katari.entry.interactions.book.document.reader

import android.os.Build

internal actual val JUSTIFIED_TEXT_KEEPS_LETTER_SPACING: Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM
