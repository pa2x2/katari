package app.katari.android.di

import app.katari.android.share.AndroidShareSheet
import app.katari.core.platform.share.ShareSheet
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface ShareBindings {
    @Binds
    val AndroidShareSheet.shareSheet: ShareSheet?
}
