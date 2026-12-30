package eu.kanade.presentation.more.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.katari.presentation.kit.feedback.GuidePageHeading
import app.katari.presentation.kit.feedback.PageArt
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.mascot.PonPose
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.screen.data.canChooseBackupFile
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** How someone starts with Katari, chosen on the guide's first page. It decides the pages that follow. */
internal enum class OnboardingStart { New, Backup, OtherApp, OtherDevice }

/**
 * The guide's first page: whether the person starts new, from a Katari backup, from another app's backup (D019), or
 * already uses Katari on another device. Linking to a sync account has its own page later, which everyone passes; for
 * someone who already uses Katari it is the point of the guide.
 */
internal class WelcomeStep(
    private val start: OnboardingStart,
    private val onStartChange: (OnboardingStart) -> Unit,
) : OnboardingStep {

    @Composable
    override fun heading() = GuidePageHeading(
        art = PageArt.Mascot(PonPose.Hello),
        heading = stringResource(MR.strings.onboarding_welcome_heading, stringResource(MR.strings.app_name)),
        subtitle = stringResource(MR.strings.onboarding_welcome_subtitle),
    )

    override val isComplete: Boolean = true

    @Composable
    override fun Content() {
        val appName = stringResource(MR.strings.app_name)
        val converter = LocalAppUiGraph.current.backupConverter
        val formats = remember(converter) { converter.formats }
        val choosesFile = canChooseBackupFile()
        RowGroup {
            row {
                ChoiceRow(
                    title = stringResource(MR.strings.onboarding_start_new, appName),
                    subtitle = stringResource(MR.strings.onboarding_start_new_summary),
                    selected = start == OnboardingStart.New,
                    onClick = { onStartChange(OnboardingStart.New) },
                )
            }
            row {
                ChoiceRow(
                    title = stringResource(MR.strings.onboarding_start_backup),
                    subtitle = stringResource(MR.strings.onboarding_start_backup_summary),
                    selected = start == OnboardingStart.Backup,
                    onClick = { onStartChange(OnboardingStart.Backup) },
                )
            }
            if (choosesFile) {
                row {
                    ChoiceRow(
                        title = stringResource(MR.strings.onboarding_other_app_title),
                        subtitle = pluralStringResource(
                            MR.plurals.backup_conversion_entry_summary,
                            formats.size,
                            formats.joinToString { it.appName },
                        ),
                        selected = start == OnboardingStart.OtherApp,
                        onClick = { onStartChange(OnboardingStart.OtherApp) },
                    )
                }
            }
            row {
                ChoiceRow(
                    title = stringResource(MR.strings.onboarding_start_other_device, appName),
                    subtitle = stringResource(MR.strings.onboarding_start_other_device_summary),
                    selected = start == OnboardingStart.OtherDevice,
                    onClick = { onStartChange(OnboardingStart.OtherDevice) },
                )
            }
        }
    }
}
