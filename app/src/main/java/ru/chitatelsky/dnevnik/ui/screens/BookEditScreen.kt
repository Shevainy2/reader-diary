package ru.chitatelsky.dnevnik.ui.screens

import ru.chitatelsky.dnevnik.ui.i18n.AppTranslator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.ui.components.BookForm
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.BookEditViewModel

@Composable
fun BookEditScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    viewModel: BookEditViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val i18nContext = LocalContext.current
    val showLocalizedMessage: suspend (String) -> Unit = { snackbar.showSnackbar(AppTranslator.translate(i18nContext, it)) }
    LaunchedEffect(state.message) {
        state.message?.let { showLocalizedMessage(it); viewModel.consumeMessage() }
    }
    LaunchedEffect(state.savedId) {
        state.savedId?.let(onSaved)
    }
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding()) {
        DiaryTopBar(
            title = if (state.isExisting) "Редактировать книгу" else "Новая книга",
            subtitle = if (state.isExisting) "Изменения сохранятся только после нажатия «Сохранить»" else "Заполните основные поля — остальное можно добавить позже",
            onBack = onBack,
        )
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.green) }
        } else {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
                    item {
                        BookForm(
                            draft = state.draft,
                            onDraftChange = { draft -> viewModel.update { draft } },
                            onPickCover = viewModel::pickCover,
                            onRemoveCover = viewModel::removeCover,
                        )
                    }
                }
                SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
            }
            Surface(color = p.card, shadowElevation = 12.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)) {
                    PrimaryButton(
                        text = if (state.saving) "Сохраняем…" else if (state.isExisting) "Сохранить изменения" else "Добавить в библиотеку",
                        onClick = viewModel::save,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.draft.title.isNotBlank() && !state.saving,
                        icon = Icons.Rounded.Check,
                        loading = state.saving,
                    )
                }
            }
        }
    }
}
