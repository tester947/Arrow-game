package com.arrowescape.game.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arrowescape.game.BuildConfig
import com.arrowescape.game.R
import com.arrowescape.game.data.Settings
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.components.SimpleTopBar
import com.arrowescape.game.ui.game.ToggleRow
import com.arrowescape.game.ui.theme.Danger
import kotlinx.coroutines.Dispatchers
import com.arrowescape.game.util.onMain
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Screen 14: music, sound effects, vibration, notifications, language, privacy, backup/restore and delete data. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onPrivacyPolicy: () -> Unit, onDataDeleted: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val settings by container.settings.settings.collectAsStateWithLifecycle(Settings())
    val privacyRequired by container.ads.privacyOptionsRequired.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    var language by remember { mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch {
            container.settings.setNotifications(granted)
            container.reminders.setEnabled(granted)
            if (!granted) snackbar.showSnackbar(resources.getString(R.string.notifications_denied))
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val text = container.backup.export()
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } != null }.getOrDefault(false)
            }
            if (ok) snackbar.showSnackbar(resources.getString(R.string.backup_done))
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            }
            val ok = text != null && container.backup.restore(text)
            snackbar.showSnackbar(resources.getString(if (ok) R.string.restore_done else R.string.restore_failed))
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().testTag("settings_screen")) {
        SimpleTopBar(stringResource(R.string.settings), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ToggleRow(stringResource(R.string.music), settings.musicOn, "music_toggle") { scope.launch { container.settings.setMusic(it) } }
            ToggleRow(stringResource(R.string.sound_effects), settings.sfxOn, "sfx_toggle") { scope.launch { container.settings.setSfx(it) } }
            ToggleRow(stringResource(R.string.vibration), settings.vibrationOn, "vibration_toggle") {
                scope.launch { container.settings.setVibration(it) }
                if (it) container.sounds.vibrate()
            }
            ToggleRow(stringResource(R.string.notifications), settings.notificationsOn, "notifications_toggle") { on ->
                if (on && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    scope.launch {
                        container.settings.setNotifications(on)
                        container.reminders.setEnabled(on)
                    }
                }
            }
            Text(stringResource(R.string.notifications_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            Text(stringResource(R.string.language), fontWeight = FontWeight.Bold)
            listOf("" to R.string.language_system, "en" to R.string.language_en, "hi" to R.string.language_hi).forEach { (tag, label) ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = language == tag, role = Role.RadioButton) {
                        language = tag
                        AppCompatDelegate.setApplicationLocales(
                            if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
                        )
                    }.padding(vertical = 4.dp).testTag("language_${tag.ifEmpty { "system" }}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = language == tag, onClick = null)
                    Text(stringResource(label), Modifier.padding(start = 8.dp))
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            SettingsLink(stringResource(R.string.privacy_policy), "privacy_policy_link", onClick = onPrivacyPolicy)
            if (privacyRequired) {
                SettingsLink(stringResource(R.string.privacy_options), "privacy_options_link") {
                    activity?.let { container.ads.showPrivacyOptions(it) {} }
                }
            }
            SettingsLink(stringResource(R.string.backup_progress), "backup_progress") { exportLauncher.launch("arrow-escape-backup.json") }
            SettingsLink(stringResource(R.string.restore_progress), "restore_progress") { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
            SettingsLink(stringResource(R.string.delete_data), "delete_data", color = Danger) { confirmDelete = true }
            Text(
                stringResource(R.string.version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
        SnackbarHost(snackbar)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            modifier = Modifier.testTag("delete_confirm_dialog"),
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        scope.launch {
                            container.progress.deleteAll()
                            container.settings.clear()
                            container.reminders.setEnabled(false)
                            onMain(onDataDeleted)
                        }
                    },
                    modifier = Modifier.testTag("delete_confirm"),
                ) { Text(stringResource(R.string.delete), color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SettingsLink(label: String, tag: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Text(label, Modifier.fillMaxWidth(), color = if (color == Color.Unspecified) MaterialTheme.colorScheme.primary else color)
    }
}
