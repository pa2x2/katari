package eu.kanade.tachiyomi.ui.category

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import eu.kanade.tachiyomi.ui.home.navigation.LocalHomeNavigation
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category

/**
 * Brings a category dialog back once the category editor it opened has closed, with what was picked in it and the
 * categories made since. The dialog can't wait open: the editor is a screen of its own over the one that shows it. The
 * screen calls [CategoryEditReturnEffect].
 */
class CategoryEditReturn(
    private val scope: CoroutineScope,
    private val getCategories: GetCategories,
) {
    private class Left(
        val picked: List<CheckboxState<Category>>,
        val abandon: () -> Unit,
        val reopen: (List<CheckboxState<Category>>, added: Category?) -> Unit,
    )

    private var left: Left? = null

    /**
     * The dialog makes way for the editor with [picked] in it. [reopen] shows it again, given the first category
     * made since, if any; [abandon] runs instead when the person goes on to another page of the app from the editor.
     */
    fun leave(
        picked: List<CheckboxState<Category>>,
        abandon: () -> Unit = {},
        reopen: (List<CheckboxState<Category>>, added: Category?) -> Unit,
    ) {
        left = Left(picked, abandon, reopen)
    }

    fun forget() {
        left = null
    }

    internal fun onScreenShown(staying: Boolean) {
        val left = left ?: return
        forget()
        if (!staying) {
            left.abandon()
            return
        }
        scope.launchIO {
            val pickedById = left.picked.associateBy { it.value.id }
            val categories = getCategories.await().filterNot(Category::isSystemCategory)
            left.reopen(
                categories.map { pickedById[it.id]?.of(it) ?: CheckboxState.State.None(it) },
                categories.firstOrNull { it.id !in pickedById },
            )
        }
    }

    // The editor may have renamed it
    private fun CheckboxState<Category>.of(category: Category): CheckboxState<Category> = when (this) {
        is CheckboxState.State.Checked -> copy(category)
        is CheckboxState.State.None -> copy(category)
        is CheckboxState.TriState.Include -> copy(category)
        is CheckboxState.TriState.Exclude -> copy(category)
        is CheckboxState.TriState.None -> copy(category)
    }
}

/** Tells [editReturn] when the screen that opened the category editor shows again. */
@Composable
fun CategoryEditReturnEffect(editReturn: CategoryEditReturn) {
    val homeNavigation = LocalHomeNavigation.current
    var openedWhenShown by rememberSaveable { mutableIntStateOf(homeNavigation.openedDestinations) }
    // By being resumed, as a home tab beside the open one is started too
    LifecycleResumeEffect(editReturn) {
        // A destination picked beside the editor returns here on its way, or once it is left
        editReturn.onScreenShown(staying = homeNavigation.openedDestinations <= openedWhenShown)
        openedWhenShown = homeNavigation.openedDestinations
        onPauseOrDispose {}
    }
}
