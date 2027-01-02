package app.katari.android.di

import android.app.Application
import app.katari.android.sync.InstantSyncGraph
import app.katari.android.work.RetiredWorkBindings
import app.katari.appupdate.ui.AppUpdateGraph
import app.katari.core.work.workmanager.WorkManagerWork
import app.katari.data.di.DatabaseBindings
import app.katari.data.di.RepositoryBindings
import app.katari.entry.interactions.host.AndroidEntryHostBindings
import app.katari.entry.interactions.host.AppEntryHostBindings
import app.katari.extension.runtime.injekt.ExtensionInjektGraph
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import eu.kanade.core.util.SourceLoadGraph
import eu.kanade.presentation.components.ComponentsPresentationGraph
import eu.kanade.tachiyomi.AppStartupGraph
import eu.kanade.tachiyomi.data.coil.ImageLoaderGraph
import eu.kanade.tachiyomi.data.notification.NotificationReceiverGraph
import eu.kanade.tachiyomi.data.schedule.ClockChangeScheduleGraph
import eu.kanade.tachiyomi.extension.ExtensionGraph
import eu.kanade.tachiyomi.ui.base.delegate.ActivityDelegateGraph
import eu.kanade.tachiyomi.ui.main.MainGraph
import eu.kanade.tachiyomi.ui.security.SecurityGraph
import eu.kanade.tachiyomi.util.system.TabletUiGraph
import eu.kanade.tachiyomi.widget.WidgetGraph

@DependencyGraph(
    AppScope::class,
    additionalScopes = [AppUiScope::class],
    bindingContainers = [
        AppBindings::class,
        ImageBindings::class,
        PreferenceBindings::class,
        ProfileBindings::class,
        DatabaseBindings::class,
        RepositoryBindings::class,
        AppEntryHostBindings::class,
        AndroidEntryHostBindings::class,
        BackgroundWorkBindings::class,
        RetiredWorkBindings::class,
        BackupBindings::class,
        TranslationSetupBindings::class,
        LinkBindings::class,
        ClipboardBindings::class,
        ShareBindings::class,
        DestinationBindings::class,
        WebViewBindings::class,
        PictureBindings::class,
        AudioBindings::class,
        ThemeBindings::class,
        DisplayBindings::class,
        LanguageBindings::class,
        ViewerSettingsBindings::class,
        PickedImageBindings::class,
        AuthenticationBindings::class,
        ExtensionBindings::class,
        AdvancedSettingsBindings::class,
        AboutBindings::class,
        DataSettingsBindings::class,
        OnboardingBindings::class,
        SyncBindings::class,
        NotificationBindings::class,
    ],
)
interface AppGraph :
    AppUiGraph,
    AppStartupGraph,
    ExtensionInjektGraph,
    ActivityDelegateGraph,
    AppUpdateGraph,
    ClockChangeScheduleGraph,
    ComponentsPresentationGraph,
    ExtensionGraph,
    ImageLoaderGraph,
    MainGraph,
    NotificationReceiverGraph,
    SecurityGraph,
    SourceLoadGraph,
    InstantSyncGraph,
    TabletUiGraph,
    WidgetGraph {
    val workManagerWork: WorkManagerWork

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides application: Application): AppGraph
    }
}
