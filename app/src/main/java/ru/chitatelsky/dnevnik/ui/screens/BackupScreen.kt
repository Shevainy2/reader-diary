package ru.chitatelsky.dnevnik.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.chitatelsky.dnevnik.data.backup.RestoreMode
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTopBar
import ru.chitatelsky.dnevnik.ui.components.SecondaryButton
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.SoftIconButton
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.BackupViewModel
import java.time.LocalDate

private data class PendingRestore(val type: String, val uri: Uri)

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cloudFolderUri by viewModel.cloudFolderUri.collectAsStateWithLifecycle()
    var replaceMode by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<PendingRestore?>(null) }
    var pendingCloudReplace by remember { mutableStateOf(false) }
    val today = LocalDate.now().toString()
    val jsonCreate = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(viewModel::exportJson) }
    val csvCreate = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let(viewModel::exportCsv) }
    val zipCreate = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> uri?.let(viewModel::exportZip) }
    val jsonOpen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            if (replaceMode) pendingRestore = PendingRestore("json", it) else viewModel.importJson(it, RestoreMode.MERGE)
        }
    }
    val zipOpen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            if (replaceMode) pendingRestore = PendingRestore("zip", it) else viewModel.importZip(it, RestoreMode.MERGE)
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.selectCloudFolder(uri)
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        DiaryTopBar("Резервные копии", onBack = onBack, subtitle = "Экспорт и восстановление библиотеки")
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            state.message?.let { message ->
                item {
                    DiaryCard(
                        color = if (state.error) p.dangerSoft else p.greenPale.copy(alpha = 0.75f),
                        border = false, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(if (state.error) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle, null, tint = if (state.error) p.danger else p.greenDeep, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(message, color = if (state.error) p.danger else p.greenDeep, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                            SoftIconButton(Icons.Rounded.Close, "Скрыть сообщение", viewModel::consumeMessage, modifier = Modifier.size(28.dp), tint = if (state.error) p.danger else p.greenDeep)
                        }
                    }
                }
            }
            if (state.busy) {
                item {
                    DiaryCard(shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(14.dp), color = p.card) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = p.green, strokeWidth = 2.dp)
                            Spacer(Modifier.width(11.dp))
                            Text("Обрабатываем файл… Не закрывайте приложение.", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.5.sp)
                        }
                    }
                }
            }
            item {
                Text("ЭКСПОРТ", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            }
            item {
                BackupActionCard(
                    icon = Icons.Rounded.Code, title = "Библиотека в JSON",
                    description = "Все метаданные, статусы, прогресс, оценки, отзывы, заметки, цитаты, серии, цели, источники и история. Имя и аватар профиля включены. Обложки книг в JSON не входят — для полного переноса используйте ZIP.",
                    button = "Сохранить JSON", enabled = !state.busy,
                    onClick = { jsonCreate.launch("reader-diary-$today.json") },
                )
            }
            item {
                BackupActionCard(
                    icon = Icons.Rounded.Description, title = "Список книг в CSV",
                    description = "Удобная таблица для Excel: название, авторы, серия, жанры, ISBN, статус, страницы, оценка и даты. Разделитель — точка с запятой, кодировка UTF-8 с BOM.",
                    button = "Сохранить CSV", enabled = !state.busy,
                    onClick = { csvCreate.launch("reader-diary-$today.csv") },
                )
            }
            item {
                BackupActionCard(
                    icon = Icons.Rounded.FolderZip, title = "Полная копия в ZIP",
                    description = "Всё содержимое JSON (включая имя и аватар профиля) плюс локальные файлы обложек. Рекомендуемый способ резервного копирования и переноса на другое устройство.",
                    button = "Сохранить ZIP", enabled = !state.busy,
                    onClick = { zipCreate.launch("reader-diary-$today.zip") },
                )
            }
            item {
                Text("ИМПОРТ И ВОССТАНОВЛЕНИЕ", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
            }
            item {
                DiaryCard(shape = RoundedCornerShape(21.dp), contentPadding = PaddingValues(14.dp), color = p.card) {
                    Column {
                        Text("Режим восстановления", style = MaterialTheme.typography.titleMedium, color = p.ink)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DiaryChip("Добавить новые", selected = !replaceMode, onClick = { replaceMode = false }, modifier = Modifier.weight(1f))
                            DiaryChip("Заменить библиотеку", selected = replaceMode, onClick = { replaceMode = true }, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (replaceMode) "Текущая библиотека будет удалена после отдельного подтверждения и заменена содержимым копии. Перед заменой файл полностью проверяется."
                            else "Книги из копии добавляются к текущей библиотеке. Дубликаты (по названию или ISBN) пропускаются; существующие записи не изменяются.",
                            color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            SecondaryButton("Импорт JSON", {
                                jsonOpen.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                            }, Modifier.weight(1f), enabled = !state.busy, icon = Icons.Rounded.CloudDownload)
                            SecondaryButton("Импорт ZIP", {
                                zipOpen.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                            }, Modifier.weight(1f), enabled = !state.busy, icon = Icons.Rounded.Restore)
                        }
                    }
                }
            }
            item {
                Text("ОБЛАЧНАЯ СИНХРОНИЗАЦИЯ", color = p.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
            }
            item {
                DiaryCard(shape = RoundedCornerShape(21.dp), contentPadding = PaddingValues(14.dp), color = p.card) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.size(38.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.CloudUpload, null, tint = p.green, modifier = Modifier.size(20.dp)) }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Синхронизация через облако", style = MaterialTheme.typography.titleMedium, color = p.ink)
                                Text("Google Диск, OneDrive, Яндекс Диск или другое облако в системном выборе папки", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 15.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (cloudFolderUri == null) "Папка не выбрана. Копия будет содержать книги, имя профиля и аватар."
                            else "Папка подключена. Файл синхронизации: reader-diary-sync.zip — он хранит книги, имя профиля и аватар.",
                            color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton(
                            text = if (cloudFolderUri == null) "Выбрать папку в облаке" else "Сменить папку",
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.busy,
                            icon = Icons.Rounded.FolderOpen,
                        )
                        if (cloudFolderUri != null) {
                            Spacer(Modifier.height(8.dp))
                            PrimaryButton(
                                text = "Сохранить копию в облако",
                                onClick = viewModel::saveCloud,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.busy,
                                icon = Icons.Rounded.CloudUpload,
                                loading = state.busy,
                            )
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton(
                                text = "Восстановить из облака",
                                onClick = {
                                    if (replaceMode) pendingCloudReplace = true else viewModel.restoreCloud(RestoreMode.MERGE)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.busy,
                                icon = Icons.Rounded.CloudDownload,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (replaceMode) "Восстановление заменит текущую библиотеку после подтверждения."
                                else "Новые книги добавятся к текущей библиотеке; дубликаты будут пропущены.",
                                color = p.inkFaint, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }
            item {
                DiaryCard(shape = RoundedCornerShape(18.dp), color = p.cardWarm, border = false, contentPadding = PaddingValues(13.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Info, null, tint = p.green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Файлы создаются через системный выбор документов Android (SAF). Приложению не нужны разрешения на доступ ко всему хранилищу. Имя и аватар профиля восстанавливаются из JSON и ZIP; обложки книг возвращает только ZIP.", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
    }
    pendingRestore?.let { pending ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null }, containerColor = p.card,
            title = { Text("Заменить библиотеку?", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
            text = { Text("Сначала проверим структуру резервной копии. Если данные корректны, все текущие книги и личные записи будут удалены и заменены содержимым файла. Это действие нельзя отменить.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.5.sp, lineHeight = 19.sp) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    if (pending.type == "zip") viewModel.importZip(pending.uri, RestoreMode.REPLACE)
                    else viewModel.importJson(pending.uri, RestoreMode.REPLACE)
                }) { Text("Заменить библиотеку", color = p.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Отмена", color = p.inkSoft) } },
        )
    }
    if (pendingCloudReplace) {
        AlertDialog(
            onDismissRequest = { pendingCloudReplace = false }, containerColor = p.card,
            title = { Text("Заменить библиотеку из облака?", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
            text = { Text("Сначала проверим структуру облачной копии. Если данные корректны, все текущие книги и личные записи будут удалены и заменены содержимым копии. Это действие нельзя отменить.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.5.sp, lineHeight = 19.sp) },
            confirmButton = {
                TextButton(onClick = {
                    pendingCloudReplace = false
                    viewModel.restoreCloud(RestoreMode.REPLACE)
                }) { Text("Заменить библиотеку", color = p.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { pendingCloudReplace = false }) { Text("Отмена", color = p.inkSoft) } },
        )
    }
    if (state.busy) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Surface(shape = RoundedCornerShape(24.dp), color = p.card, tonalElevation = 6.dp) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(Modifier.size(38.dp), color = p.green, strokeWidth = 3.dp)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Обрабатываем файл… Не закрывайте приложение.",
                        color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Большая копия с обложками может восстанавливаться до минуты.",
                        color = p.inkSoft, fontFamily = Manrope,
                        fontSize = 11.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupActionCard(
    icon: ImageVector, title: String, description: String, button: String, enabled: Boolean, onClick: () -> Unit,
) {
    val p = DiaryTheme.palette
    DiaryCard(shape = RoundedCornerShape(21.dp), contentPadding = PaddingValues(14.dp), color = p.card) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.size(38.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = p.green, modifier = Modifier.size(20.dp)) }
                }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = p.ink, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(description, color = p.inkSoft, fontFamily = Manrope, fontSize = 11.5.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(10.dp))
            SecondaryButton(button, onClick, Modifier.fillMaxWidth(), enabled = enabled, icon = Icons.Rounded.CloudUpload)
        }
    }
}
