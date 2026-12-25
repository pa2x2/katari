package eu.kanade.tachiyomi.ui.category

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.rememberScreenMessages
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.CategoryScreen
import eu.kanade.presentation.category.components.CategoryCreateDialog
import eu.kanade.presentation.category.components.CategoryDeleteDialog
import eu.kanade.presentation.category.components.CategoryEditDialog
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.flow.collectLatest

class CategoryScreen : Screen() {

    @Composable
    override fun Content() {
        val messages = rememberScreenMessages()
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<CategoryViewModel>()

        val state by viewModel.state.collectAsStateWithLifecycle()

        if (state is CategoryScreenState.Loading) {
            LoadingScreen()
            return
        }

        val successState = state as CategoryScreenState.Success

        var createdName by rememberSaveable { mutableStateOf<String?>(null) }
        CategoryScreen(
            state = successState,
            createdName = createdName,
            onCreatedShown = { createdName = null },
            onClickCreate = { viewModel.showDialog(CategoryDialog.Create) },
            onClickEdit = viewModel::showEditDialog,
            onClickDelete = viewModel::showDeleteDialog,
            onChangeOrder = viewModel::changeOrder,
            navigateUp = navigator::pop,
        )

        when (val dialog = successState.dialog) {
            null -> {}
            CategoryDialog.Create -> {
                CategoryCreateDialog(
                    onDismissRequest = viewModel::dismissDialog,
                    onCreate = { name ->
                        createdName = name
                        viewModel.createCategory(name)
                    },
                    categories = successState.categories.fastMap { it.name },
                )
            }
            is CategoryDialog.Edit -> {
                CategoryEditDialog(
                    onDismissRequest = viewModel::dismissDialog,
                    onConfirm = { name, autoUpdate ->
                        viewModel.editCategory(dialog.category, dialog.rules, name, autoUpdate)
                    },
                    categories = successState.categories.fastMap { it.name },
                    category = dialog.category.name,
                    autoUpdate = dialog.rules.autoUpdate,
                )
            }
            is CategoryDialog.Delete -> {
                CategoryDeleteDialog(
                    onDismissRequest = viewModel::dismissDialog,
                    onDelete = { viewModel.deleteCategory(dialog.category.id) },
                    category = dialog.category.name,
                    titles = dialog.titles,
                    movingToDefault = dialog.movingToDefault,
                )
            }
        }

        LaunchedEffect(Unit) {
            viewModel.events.collectLatest { event ->
                if (event is CategoryEvent.LocalizedMessage) {
                    messages.show(event.stringRes)
                }
            }
        }
    }
}
