package ru.chitatelsky.dnevnik.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.update.UpdateFailure
import ru.chitatelsky.dnevnik.ui.i18n.AppTranslator
import ru.chitatelsky.dnevnik.ui.i18n.Text
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.AppUpdatePhase
import ru.chitatelsky.dnevnik.ui.viewmodels.AppUpdateUiState
import ru.chitatelsky.dnevnik.ui.viewmodels.AppUpdateViewModel
import java.util.Locale

/** Watches app resume, checks GitHub Releases and shows the update dialog above all screens. */
@Composable
fun AppUpdateHost(viewModel: AppUpdateViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onAppResumed()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.onAppResumed()
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (state.info != null) {
        AppUpdateDialog(
            state = state,
            onDismiss = viewModel::dismiss,
            onDownload = viewModel::download,
            onRetry = viewModel::retry,
            onInstall = viewModel::install,
        )
    }
}

@Composable
private fun AppUpdateDialog(
    state: AppUpdateUiState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onRetry: () -> Unit,
    onInstall: () -> Unit,
) {
    val info = state.info ?: return
    val p = DiaryTheme.palette
    val context = LocalContext.current
    val language = AppTranslator.currentLanguage(context)
    val notes = info.notes[language] ?: info.notes["ru"] ?: info.notes.values.firstOrNull()
    val dismissible = !info.required
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = dismissible, dismissOnClickOutside = dismissible),
    ) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.card, tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp)) {
                Text(
                    "Доступно обновление",
                    style = MaterialTheme.typography.headlineSmall,
                    color = p.ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Версия ${info.versionName}",
                    color = p.greenDeep,
                    fontFamily = Manrope,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
                info.sizeBytes?.let { size ->
                    Text(
                        "Размер: ${formatUpdateSize(size, language)}",
                        color = p.inkSoft,
                        fontFamily = Manrope,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (!notes.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 210.dp).verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            notes,
                            color = p.inkSoft,
                            fontFamily = Manrope,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                when (state.phase) {
                    AppUpdatePhase.AVAILABLE -> UpdateActions(
                        dismissible = dismissible,
                        onDismiss = onDismiss,
                        primaryText = "Обновить",
                        onPrimary = onDownload,
                    )
                    AppUpdatePhase.DOWNLOADING -> {
                        Text("Загрузка обновления…", color = p.ink, fontFamily = Manrope, fontSize = 12.5.sp)
                        Spacer(Modifier.height(8.dp))
                        ProgressBar(state.progress / 100f, Modifier.fillMaxWidth())
                        Text(
                            "${state.progress}%",
                            color = p.inkSoft,
                            fontFamily = Manrope,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        if (dismissible) {
                            SecondaryButton("Отмена", onDismiss, Modifier.fillMaxWidth())
                        }
                    }
                    AppUpdatePhase.READY -> {
                        Text(
                            "Обновление загружено и проверено.",
                            color = p.inkSoft,
                            fontFamily = Manrope,
                            fontSize = 12.5.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        UpdateActions(
                            dismissible = dismissible,
                            onDismiss = onDismiss,
                            primaryText = "Установить",
                            onPrimary = onInstall,
                        )
                    }
                    AppUpdatePhase.NEEDS_PERMISSION -> {
                        Text(
                            "Разрешите установку из этого источника в настройках, затем вернитесь и нажмите «Установить».",
                            color = p.inkSoft,
                            fontFamily = Manrope,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        UpdateActions(
                            dismissible = dismissible,
                            onDismiss = onDismiss,
                            primaryText = "Разрешить установку",
                            onPrimary = onInstall,
                        )
                    }
                    AppUpdatePhase.FAILED -> {
                        Text(
                            updateErrorMessage(state.failure),
                            color = p.danger,
                            fontFamily = Manrope,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        UpdateActions(
                            dismissible = dismissible,
                            onDismiss = onDismiss,
                            primaryText = "Повторить",
                            onPrimary = onRetry,
                        )
                    }
                    AppUpdatePhase.HIDDEN -> Unit
                }
            }
        }
    }
}

@Composable
private fun UpdateActions(
    dismissible: Boolean,
    onDismiss: () -> Unit,
    primaryText: String,
    onPrimary: () -> Unit,
) {
    if (dismissible) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            SecondaryButton("Позже", onDismiss, Modifier.weight(1f))
            PrimaryButton(primaryText, onPrimary, Modifier.weight(1f))
        }
    } else {
        PrimaryButton(primaryText, onPrimary, Modifier.fillMaxWidth())
    }
}

private fun formatUpdateSize(bytes: Long, language: String): String {
    val value = String.format(Locale.ROOT, "%.1f", bytes / 1048576.0)
    return "$value ${if (language == "en") "MB" else "МБ"}"
}

private fun updateErrorMessage(failure: UpdateFailure?): String = when (failure) {
    UpdateFailure.CHECKSUM -> "Файл обновления повреждён: контрольная сумма не совпадает. Попробуйте скачать ещё раз."
    UpdateFailure.INVALID_PACKAGE -> "Загруженный файл не является корректным APK этого приложения."
    UpdateFailure.WRONG_SIGNATURE -> "Обновление подписано другим ключом и не может быть установлено поверх текущей версии."
    UpdateFailure.STORAGE -> "Не удалось сохранить файл обновления. Проверьте свободное место."
    UpdateFailure.INSTALL_FAILED -> "Не удалось открыть системное окно установки."
    UpdateFailure.NETWORK, UpdateFailure.DOWNLOAD, null ->
        "Не удалось скачать обновление. Проверьте подключение к интернету и повторите попытку."
}
