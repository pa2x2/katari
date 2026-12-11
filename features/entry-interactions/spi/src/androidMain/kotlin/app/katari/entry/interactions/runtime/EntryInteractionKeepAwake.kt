package app.katari.entry.interactions.runtime

import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.katari.core.platform.power.ScreenIdleInhibitor
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Keeps this reader's or player's screen awake while the latest [wanted] is true, until the activity is destroyed. */
fun AppCompatActivity.keepEntryInteractionAwake(inhibitor: ScreenIdleInhibitor, reason: String, wanted: Flow<Boolean>) {
    lifecycleScope.launch {
        var hold: AutoCloseable? = null
        try {
            wanted.distinctUntilChanged().collect { on ->
                if (on) {
                    if (hold == null) hold = inhibitor.keepAwake(this@keepEntryInteractionAwake, reason)
                } else {
                    hold?.close()
                    hold = null
                }
            }
            // A flow that ends keeps its last answer until the activity is destroyed
            awaitCancellation()
        } finally {
            hold?.close()
        }
    }
}
