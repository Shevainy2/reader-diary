package ru.chitatelsky.dnevnik.ui.screens

import ru.chitatelsky.dnevnik.ui.i18n.AppTranslator

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import ru.chitatelsky.dnevnik.ui.i18n.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.chitatelsky.dnevnik.BuildConfig
import ru.chitatelsky.dnevnik.data.avatar.AvatarStorage
import ru.chitatelsky.dnevnik.data.model.AppLanguage
import ru.chitatelsky.dnevnik.data.model.ThemeMode
import ru.chitatelsky.dnevnik.data.prefs.AppSettings
import ru.chitatelsky.dnevnik.ui.components.DiaryCard
import ru.chitatelsky.dnevnik.ui.components.AppLinks
import ru.chitatelsky.dnevnik.ui.components.DiaryChip
import ru.chitatelsky.dnevnik.ui.components.DiaryTextField
import ru.chitatelsky.dnevnik.ui.components.PrimaryButton
import ru.chitatelsky.dnevnik.ui.components.SecondaryButton
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.Lora
import ru.chitatelsky.dnevnik.ui.theme.Manrope
import ru.chitatelsky.dnevnik.ui.viewmodels.AppViewModel
import ru.chitatelsky.dnevnik.ui.viewmodels.AppUpdateViewModel
import ru.chitatelsky.dnevnik.ui.viewmodels.ProfileUiState
import ru.chitatelsky.dnevnik.ui.viewmodels.ProfileViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    appViewModel: AppViewModel,
    onGoals: () -> Unit,
    onSeries: () -> Unit,
    onSources: () -> Unit,
    onBackup: () -> Unit,
    onBackground: () -> Unit,
    onFavorites: () -> Unit,
    onUpdateHistory: () -> Unit,
    onHelp: () -> Unit,
    updateViewModel: AppUpdateViewModel,
    profileViewModel: ProfileViewModel = hiltViewModel(),
) {
    val p = DiaryTheme.palette
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val stats by profileViewModel.state.collectAsStateWithLifecycle()
    val avatarMessage by appViewModel.avatarMessage.collectAsStateWithLifecycle()
    val checkingUpdates by updateViewModel.manualChecking.collectAsStateWithLifecycle()
    val updateMessage by updateViewModel.manualMessage.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val i18nContext = context
    val showLocalizedMessage: suspend (String) -> Unit = { snackbar.showSnackbar(AppTranslator.translate(i18nContext, it)) }
    val scope = rememberCoroutineScope()
    var showNameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    val avatarFile = remember(settings.avatarFile) { AvatarStorage.fileFor(context, settings.avatarFile) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) appViewModel.setAvatar(uri)
    }
    LaunchedEffect(avatarMessage) {
        avatarMessage?.let {
            showLocalizedMessage(it)
            appViewModel.consumeAvatarMessage()
        }
    }
    LaunchedEffect(updateMessage) {
        updateMessage?.let {
            showLocalizedMessage(it)
            updateViewModel.consumeManualMessage()
        }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.background, p.background, p.backgroundWarm))).statusBarsPadding()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Профиль", style = MaterialTheme.typography.headlineLarge, color = p.ink, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
            }
            item {
                DiaryCard(shape = RoundedCornerShape(26.dp), contentPadding = PaddingValues(16.dp), color = p.card) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(68.dp).clip(CircleShape).clickable { avatarPicker.launch("image/*") },
                            ) {
                                Surface(shape = CircleShape, color = p.greenPale, modifier = Modifier.fillMaxSize()) {
                                    if (avatarFile != null) {
                                        AsyncImage(
                                            model = avatarFile,
                                            contentDescription = AppTranslator.translate(context, "Аватар профиля"),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                settings.displayName.trim().firstOrNull()?.uppercase() ?: "Ч",
                                                color = p.greenDeep, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 29.sp,
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(settings.displayName.ifBlank { "Мой читательский уголок" }, color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 23.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(3.dp))
                                Text("Личная библиотека • без регистрации", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp)
                                Spacer(Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Изменить фото",
                                        color = p.green,
                                        fontFamily = Manrope,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.5.sp,
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { avatarPicker.launch("image/*") }.padding(vertical = 2.dp),
                                    )
                                    if (avatarFile != null) {
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            "Удалить фото",
                                            color = p.inkFaint,
                                            fontFamily = Manrope,
                                            fontSize = 10.5.sp,
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { appViewModel.removeAvatar() }.padding(vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Surface(shape = CircleShape, color = p.cardWarm, modifier = Modifier.size(35.dp).clip(CircleShape).clickable { showNameDialog = true }) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Edit, "Изменить имя", tint = p.green, modifier = Modifier.size(17.dp)) }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            ProfileCount(stats.totalBooks, "книг")
                            ProfileCount(stats.read, "прочитано")
                            ProfileCount(stats.notes, "заметок")
                            ProfileCount(stats.quotes, "цитат")
                        }
                    }
                }
            }
            item {
                DiaryCard(onClick = onGoals, shape = RoundedCornerShape(20.dp), color = p.greenPale.copy(alpha = 0.65f), border = false, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = p.goldSoft, modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.GpsFixed, null, tint = p.greenDeep, modifier = Modifier.size(22.dp)) }
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Читательские цели", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Книги, страницы и личные ориентиры на год", color = p.inkSoft, fontFamily = Manrope, fontSize = 11.sp)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = p.inkSoft)
                    }
                }
            }
            item { ProfileSectionLabel("Библиотека") }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp)) {
                    Column {
                        ProfileMenuRow(Icons.Rounded.Favorite, "Избранные книги", "Книги, отмеченные «В избранное»", onClick = onFavorites)
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(Icons.Rounded.LibraryBooks, "Книжные серии", "Каталог серий, порядок томов и пропуски", onClick = onSeries)
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(Icons.Rounded.GpsFixed, "Читательские цели", "Цели по книгам, страницам и личные заметки", onClick = onGoals)
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(Icons.Rounded.Public, "Источники метаданных", "Author.Today, Searchfloor, Litmir, Litnet, RoyalLib, Flibusta, Fantasy Worlds", onClick = onSources)
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(Icons.Rounded.Backup, "Резервные копии и экспорт", "JSON, CSV и полный ZIP с обложками", onClick = onBackup)
                    }
                }
            }
            item { ProfileSectionLabel("Оформление") }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(14.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, null, tint = p.green, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Тема оформления", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("Светлая, тёмная или как в системе", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = settings.themeMode == mode
                                DiaryChip(
                                    text = when (mode) { ThemeMode.SYSTEM -> "Системная"; ThemeMode.LIGHT -> "Светлая"; ThemeMode.DARK -> "Тёмная" },
                                    selected = selected,
                                    onClick = { appViewModel.setTheme(mode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(color = p.divider)
                        Spacer(Modifier.height(13.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onBackground).padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Wallpaper, null, tint = p.green, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Фон главного экрана", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("Праздничный, повседневный или автоматически по дате", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = p.inkSoft)
                        }
                        Spacer(Modifier.height(13.dp))
                        HorizontalDivider(color = p.divider)
                        Spacer(Modifier.height(13.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Language, null, tint = p.green, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Язык интерфейса", color = p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("Русский, украинский или английский — применяется ко всему интерфейсу", color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            AppLanguage.entries.forEach { language ->
                                DiaryChip(
                                    text = when (language) { AppLanguage.SYSTEM -> "Как в системе"; AppLanguage.RU -> "Русский"; AppLanguage.UK -> "Українська"; AppLanguage.EN -> "English" },
                                    selected = settings.language == language,
                                    onClick = { appViewModel.setLanguage(language) },
                                )
                            }
                        }
                    }
                }
            }
            item { ProfileSectionLabel("Хранилище и данные") }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp)) {
                    Column {
                        ProfileMenuRow(Icons.Rounded.CleaningServices, "Очистить кеш", "Временные файлы и кеш изображений — без удаления книг", onClick = {
                            appViewModel.clearCache()
                            actionMessage = "Кеш очищен. Книги, заметки и обложки сохранены."
                        })
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(Icons.Rounded.DeleteForever, "Удалить библиотеку", "Удалить все книги и личные записи с устройства", danger = true, onClick = { showDeleteDialog = true })
                    }
                }
            }
            item { ProfileSectionLabel("О приложении") }
            item {
                DiaryCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp)) {
                    Column {
                        ProfileMenuRow(
                            Icons.Rounded.MenuBook,
                            "Инструкция по работе",
                            "Как добавить книгу, читать и делать резервные копии",
                            onClick = onHelp,
                        )
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(
                            Icons.Rounded.Refresh,
                            "Проверить обновления",
                            if (checkingUpdates) "Проверяем обновления…" else "Проверить наличие новой версии в GitHub Releases",
                            onClick = { if (!checkingUpdates) updateViewModel.checkManually() },
                        )
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(Icons.Rounded.History, "История обновлений", "Что нового в приложении", onClick = onUpdateHistory)
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(
                            Icons.Rounded.Public,
                            "Страница приложения",
                            "Возможности, скриншоты и установка",
                            onClick = {
                                if (!AppLinks.open(context, AppLinks.WEBSITE)) actionMessage = "Не удалось открыть ссылку"
                            },
                        )
                        HorizontalDivider(color = p.divider)
                        ProfileMenuRow(
                            Icons.Rounded.Hub,
                            "Исходный код на GitHub",
                            "Shevainy2/reader-diary",
                            onClick = {
                                if (!AppLinks.open(context, AppLinks.GITHUB)) actionMessage = "Не удалось открыть ссылку"
                            },
                        )
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Читательский дневник • версия ${BuildConfig.VERSION_NAME}", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.5.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(3.dp))
                    Text("Все данные хранятся локально. Интернет нужен только для поиска метаданных.", color = p.inkFaint, fontFamily = Manrope, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp))
    }
    actionMessage?.let { message ->
        LaunchedEffect(message) { showLocalizedMessage(message); actionMessage = null }
    }
    if (showNameDialog) {
        var name by remember { mutableStateOf(settings.displayName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false }, containerColor = p.card,
            title = { Text("Как вас называть?", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
            text = { DiaryTextField(name, { name = it.take(60) }, "Имя (необязательно)", placeholder = "Например, Анна") },
            confirmButton = { TextButton(onClick = { appViewModel.setDisplayName(name); showNameDialog = false }) { Text("Сохранить", color = p.green, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Отмена", color = p.inkSoft) } },
        )
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false }, containerColor = p.card,
            title = { Text("Удалить всю библиотеку?", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
            text = { Text("Будут безвозвратно удалены все книги, обложки, заметки, цитаты, отзывы, история чтения и цели. Настройки оформления сохранятся. Это действие нельзя отменить — при необходимости сначала создайте резервную копию.", color = p.inkSoft, fontFamily = Manrope, fontSize = 12.5.sp, lineHeight = 19.sp) },
            confirmButton = { TextButton(onClick = {
                showDeleteDialog = false
                appViewModel.clearLibrary { scope.launch { showLocalizedMessage("Библиотека удалена") } }
            }) { Text("Удалить библиотеку", color = p.danger, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Отмена", color = p.inkSoft) } },
        )
    }
}

@Composable
private fun ProfileCount(value: Int, label: String) {
    val p = DiaryTheme.palette
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), color = p.ink, fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 21.sp)
        Text(label, color = p.inkSoft, fontFamily = Manrope, fontSize = 10.sp)
    }
}

@Composable
private fun ProfileSectionLabel(text: String) {
    Text(text.uppercase(), color = DiaryTheme.palette.inkSoft, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
}

@Composable
private fun ProfileMenuRow(icon: ImageVector, title: String, subtitle: String, danger: Boolean = false, onClick: () -> Unit) {
    val p = DiaryTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = if (danger) p.dangerSoft else p.greenPale, modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = if (danger) p.danger else p.green, modifier = Modifier.size(19.dp)) }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = if (danger) p.danger else p.ink, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = p.inkSoft, fontFamily = Manrope, fontSize = 10.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = p.inkFaint, modifier = Modifier.size(20.dp))
    }
}
