package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.data.local.ReaderPreferences
import com.example.model.NightModePreference
import com.example.model.ReaderThemeMode
import com.example.model.ReadingDisplayMode
import com.example.ui.components.bouncyClickable
import com.example.ui.icons.AppIcons
import com.example.ui.icons.AppOutlinedIcons

private enum class SettingsPickerDialog {
    NIGHT_MODE,
    READER_THEME,
    DISPLAY_MODE,
    SPEECH_RATE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    isSignedIn: Boolean,
    userEmail: String?,
    prefs: ReaderPreferences,
    onSetNightMode: (NightModePreference) -> Unit,
    onSetReaderTheme: (ReaderThemeMode) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetDisplayMode: (ReadingDisplayMode) -> Unit,
    onClearLocalCache: () -> Unit,
    onDeleteAllUserData: () -> Unit,
    onSignInSuccess: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var activePicker by remember { mutableStateOf<SettingsPickerDialog?>(null) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val pageBg = Color.Transparent

    val startGoogleSignIn: () -> Unit = {
        if (!isSigningIn) {
            authError = null
            isSigningIn = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isSigningIn = false
                    onSignInSuccess()
                },
                onAuthError = { msg ->
                    isSigningIn = false
                    authError = msg
                },
                scope = scope,
                onAuthCancelled = { isSigningIn = false }
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = pageBg,
                scrolledContainerColor = pageBg
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Pinned Personal Account Card (Phone Settings Header Style)
            val profileCardShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .bouncyClickable(
                        shape = profileCardShape,
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        pressedScale = 0.99f,
                        enabled = !isSigningIn,
                        onClick = {
                            if (!isSignedIn) startGoogleSignIn()
                        }
                    )
                    .testTag("settings_profile_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        val initial = userEmail?.firstOrNull()?.uppercaseChar()?.toString()
                        if (isSignedIn && !initial.isNullOrBlank()) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = "个人账号",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSignedIn) (userEmail ?: "Google 账号") else "未登录账号",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (isSignedIn) "已开启云端同步" else "登录 Google 同步书架与笔记",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    if (isSignedIn) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .bouncyClickable(
                                    shape = RoundedCornerShape(10.dp),
                                    backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                                    pressedScale = 0.95f,
                                    onClick = onSignOut
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("settings_sign_out_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_sign_out),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .bouncyClickable(
                                    shape = RoundedCornerShape(10.dp),
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                    borderWidth = 1.dp,
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    pressedScale = 0.95f,
                                    enabled = !isSigningIn,
                                    onClick = startGoogleSignIn
                                )
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("settings_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                Text(
                                    text = "登录",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
            if (authError != null) {
                Text(
                    text = authError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            // 2. Reading & Display Grouped List
            SettingsSectionGroup(title = "阅读与显示") {
                SettingsListRow(
                    icon = Icons.Outlined.Settings,
                    title = "外观模式",
                    value = prefs.nightMode.labelZh,
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    onClick = { activePicker = SettingsPickerDialog.NIGHT_MODE },
                    modifier = Modifier.testTag("settings_row_night_mode")
                )
                SettingsListDivider()
                SettingsListRow(
                    icon = AppOutlinedIcons.AutoStories,
                    title = "阅读纸张",
                    value = prefs.readerTheme.labelZh,
                    shape = RectangleShape,
                    onClick = { activePicker = SettingsPickerDialog.READER_THEME },
                    modifier = Modifier.testTag("settings_row_reader_theme")
                )
                SettingsListDivider()
                SettingsListRow(
                    icon = AppOutlinedIcons.Tune,
                    title = "阅读方式",
                    value = prefs.displayMode.labelZh,
                    shape = RectangleShape,
                    onClick = { activePicker = SettingsPickerDialog.DISPLAY_MODE },
                    modifier = Modifier.testTag("settings_row_display_mode")
                )
                SettingsListDivider()
                SettingsListRow(
                    icon = AppOutlinedIcons.RecordVoiceOver,
                    title = "默认语速",
                    value = String.format("%.2fx", prefs.speechRate),
                    shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                    onClick = { activePicker = SettingsPickerDialog.SPEECH_RATE },
                    modifier = Modifier.testTag("settings_row_speech_rate")
                )
            }

            // 3. Storage & Data Grouped List
            SettingsSectionGroup(title = "存储与数据") {
                SettingsListRow(
                    icon = Icons.Outlined.Delete,
                    title = "清理本地缓存",
                    subtitle = "释放临时解析文件",
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    onClick = { confirmClearCache = true },
                    modifier = Modifier.testTag("clear_local_cache_button")
                )
                SettingsListDivider()
                SettingsListRow(
                    icon = AppIcons.DeleteOutline,
                    title = "清空全部数据",
                    subtitle = "删除书籍、进度、书签和笔记",
                    iconTint = MaterialTheme.colorScheme.error,
                    iconContainerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    titleColor = MaterialTheme.colorScheme.error,
                    shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                    onClick = { confirmDeleteAll = true },
                    modifier = Modifier.testTag("delete_all_data_button")
                )
            }

            // 4. About Grouped List
            SettingsSectionGroup(title = "关于") {
                SettingsListRow(
                    icon = Icons.Outlined.Info,
                    title = "当前版本",
                    value = "v1.0",
                    showChevron = false,
                    shape = RoundedCornerShape(16.dp),
                    onClick = null
                )
            }
        }
    }

    // Picker Dialogs
    when (activePicker) {
        SettingsPickerDialog.NIGHT_MODE -> {
            SettingsOptionPickerDialog(
                title = "外观模式",
                options = NightModePreference.entries.map { it to it.labelZh },
                selected = prefs.nightMode,
                onSelect = {
                    onSetNightMode(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null }
            )
        }
        SettingsPickerDialog.READER_THEME -> {
            SettingsOptionPickerDialog(
                title = "阅读纸张",
                options = ReaderThemeMode.entries.map { it to it.labelZh },
                selected = prefs.readerTheme,
                onSelect = {
                    onSetReaderTheme(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null }
            )
        }
        SettingsPickerDialog.DISPLAY_MODE -> {
            SettingsOptionPickerDialog(
                title = "阅读方式",
                options = ReadingDisplayMode.entries.map { it to it.labelZh },
                selected = prefs.displayMode,
                onSelect = {
                    onSetDisplayMode(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null }
            )
        }
        SettingsPickerDialog.SPEECH_RATE -> {
            SpeechRateDialog(
                speechRate = prefs.speechRate,
                onSetSpeechRate = onSetSpeechRate,
                onDismiss = { activePicker = null }
            )
        }
        null -> Unit
    }

    if (confirmClearCache) {
        AlertDialog(
            onDismissRequest = { confirmClearCache = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("清理本地缓存") },
            text = { Text("确定要清理本地临时缓存吗？") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearLocalCache()
                        confirmClearCache = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCache = false }) { Text("取消") }
            }
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("清空全部数据") },
            text = { Text("确定要删除全部书籍、进度、书签和笔记吗？此操作无法撤销。") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllUserData()
                        confirmDeleteAll = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SettingsSectionGroup(
    title: String,
    content: @Composable () -> Unit
) {
    val groupShape = RoundedCornerShape(16.dp)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 1.5.dp, shape = groupShape, clip = false)
                .clip(groupShape)
                .background(MaterialTheme.colorScheme.surface, groupShape)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsListDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 60.dp, end = 16.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    )
}

@Composable
private fun SettingsListRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    showChevron: Boolean = true,
    shape: Shape = RectangleShape,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .then(
            if (onClick != null) {
                Modifier.bouncyClickable(
                    shape = shape,
                    pressedScale = 0.994f,
                    onClick = onClick
                )
            } else {
                Modifier
            }
        )
        .padding(horizontal = 16.dp, vertical = 12.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconContainerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun <T> SettingsOptionPickerDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 10.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { (item, label) ->
                        val isSelected = item == selected
                        val rowShape = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .bouncyClickable(
                                    shape = rowShape,
                                    backgroundColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                    borderWidth = if (isSelected) 1.dp else 0.dp,
                                    borderColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    } else {
                                        Color.Transparent
                                    },
                                    pressedScale = 0.985f,
                                    onClick = { onSelect(item) }
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("picker_option_$label"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "已选中",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("关闭")
                }
            }
        }
    }
}

@Composable
private fun SpeechRateDialog(
    speechRate: Float,
    onSetSpeechRate: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 10.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "默认语速",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = String.format("%.2fx", speechRate),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(12.dp))
                Slider(
                    value = speechRate,
                    onValueChange = onSetSpeechRate,
                    valueRange = 0.5f..2.5f
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { preset ->
                        val selected = kotlin.math.abs(speechRate - preset) < 0.05f
                        val pillShape = RoundedCornerShape(10.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .bouncyClickable(
                                    shape = pillShape,
                                    backgroundColor = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    },
                                    borderWidth = if (selected) 1.dp else 0.dp,
                                    borderColor = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                    } else {
                                        Color.Transparent
                                    },
                                    pressedScale = 0.95f,
                                    onClick = { onSetSpeechRate(preset) }
                                )
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = "${preset}x",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("完成")
                }
            }
        }
    }
}
