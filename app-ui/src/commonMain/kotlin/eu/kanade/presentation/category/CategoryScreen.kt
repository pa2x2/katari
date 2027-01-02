package eu.kanade.presentation.category

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.ReorderableRowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.DataSyncMark
import eu.kanade.presentation.category.components.CategoryFloatingActionButton
import eu.kanade.presentation.category.components.CategoryListItem
import eu.kanade.tachiyomi.ui.category.CategoryScreenState
import kotlinx.coroutines.flow.first
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun CategoryScreen(
    state: CategoryScreenState.Success,
    createdName: String?,
    onCreatedShown: () -> Unit,
    onClickCreate: () -> Unit,
    onClickEdit: (Category) -> Unit,
    onClickDelete: (Category) -> Unit,
    onChangeOrder: (Category, Int) -> Unit,
    navigateUp: () -> Unit,
) {
    val lazyListState = rememberLazyListState()
    Scaffold(
        topBar = {
            AppBar(
                titleContent = {
                    AppBarTitle(
                        title = stringResource(MR.strings.action_edit_categories),
                        titleSuffix = { DataSyncMark(DataGroup.CATEGORIES, TextRole.ScreenTitle) },
                    )
                },
                navigateUp = navigateUp,
            )
        },
        floatingActionButton = {
            CategoryFloatingActionButton(
                lazyListState = lazyListState,
                onCreate = onClickCreate,
            )
        },
    ) { paddingValues ->
        if (state.isEmpty) {
            EmptyScreen(
                stringRes = platformPresentation.pointer.emptyCategoriesLabel,
                modifier = Modifier.padding(paddingValues),
            )
            return@Scaffold
        }

        CategoryContent(
            categories = state.categories,
            createdName = createdName,
            onCreatedShown = onCreatedShown,
            lazyListState = lazyListState,
            paddingValues = paddingValues,
            onClickEdit = onClickEdit,
            onClickDelete = onClickDelete,
            onChangeOrder = onChangeOrder,
        )
    }
}

@Composable
private fun CategoryContent(
    categories: List<Category>,
    createdName: String?,
    onCreatedShown: () -> Unit,
    lazyListState: LazyListState,
    paddingValues: PaddingValues,
    onClickEdit: (Category) -> Unit,
    onClickDelete: (Category) -> Unit,
    onChangeOrder: (Category, Int) -> Unit,
) {
    val categoriesState = remember { categories.toMutableStateList() }
    fun move(from: Int, to: Int) {
        val item = categoriesState.removeAt(from)
        categoriesState.add(to, item)
        onChangeOrder(item, to)
    }
    val reorderableState = rememberReorderableLazyListState(lazyListState, paddingValues) { from, to ->
        move(from.index, to.index)
    }

    LaunchedEffect(categories) {
        if (!reorderableState.isAnyItemDragging) {
            categoriesState.clear()
            categoriesState.addAll(categories)
        }
    }

    LaunchedEffect(createdName, categories) {
        if (createdName == null) return@LaunchedEffect
        val index = categories.indexOfLast { it.name == createdName }
        if (index < 0) return@LaunchedEffect
        // The list lays the new row out a frame after it arrives
        val _ = snapshotFlow { lazyListState.layoutInfo.totalItemsCount }.first { it > index }
        lazyListState.animateScrollToItem(index)
        onCreatedShown()
    }

    RowList(
        modifier = Modifier.fillMaxSize(),
        state = lazyListState,
        contentPadding = paddingValues + PaddingValues(top = KatariTheme.spacing.s),
    ) {
        itemsIndexed(
            items = categoriesState,
            key = { _, category -> category.key },
        ) { index, category ->
            ReorderableRowGroupItem(
                state = reorderableState,
                key = category.key,
                position = RowGroupPosition.of(index, categoriesState.size),
                reorder = ReorderPosition(index, categoriesState.size) { to -> move(index, to) },
            ) {
                CategoryListItem(
                    category = category,
                    onEdit = { onClickEdit(category) },
                    onDelete = { onClickDelete(category) },
                )
            }
        }
    }
}

private val Category.key inline get() = "category-$id"
