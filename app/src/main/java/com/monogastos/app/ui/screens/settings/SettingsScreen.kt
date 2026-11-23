package com.monogastos.app.ui.screens.settings

import android.content.ClipData
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.monogastos.app.BuildConfig
import com.monogastos.app.R
import com.monogastos.app.data.repository.ThemeMode
import com.monogastos.app.domain.MonoMood
import com.monogastos.app.ui.components.MonoMascot
import com.monogastos.app.ui.components.SectionTitle
import com.monogastos.app.util.SupportedCurrencies
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    var pendingImport by remember { mutableStateOf<android.net.Uri?>(null) }
    val tokenState by viewModel.token.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val tokenCopied = stringResource(R.string.appcheck_copied)

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { m ->
            snackbar.showSnackbar(
                when (m) {
                    is SettingsViewModel.Message.Res -> resources.getString(m.id)
                    is SettingsViewModel.Message.Text -> m.text
                },
            )
        }
    }

    val today = LocalDate.now()
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(viewModel::exportJson) }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(viewModel::exportCsv) }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingImport = it }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle(stringResource(R.string.currency))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SupportedCurrencies.forEach { code ->
                    FilterChip(selected = settings.currency == code, onClick = { viewModel.setCurrency(code) }, label = { Text(code) })
                }
            }
            Text(
                stringResource(R.string.currency_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            SectionTitle(stringResource(R.string.appearance))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = {
                            Text(
                                stringResource(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> R.string.theme_system
                                        ThemeMode.LIGHT -> R.string.theme_light
                                        ThemeMode.DARK -> R.string.theme_dark
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.dynamic_color)) },
                    supportingContent = { Text(stringResource(R.string.dynamic_color_hint)) },
                    trailingContent = { Switch(checked = settings.dynamicColor, onCheckedChange = viewModel::setDynamicColor) },
                    modifier = Modifier.clickable { viewModel.setDynamicColor(!settings.dynamicColor) },
                )
            }

            SectionTitle(stringResource(R.string.organize))
            ListItem(
                headlineContent = { Text(stringResource(R.string.categories)) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenCategories),
            )

            if (BuildConfig.AI_ENABLED) {
                SectionTitle(stringResource(R.string.scan_setting_section))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.scan_setting)) },
                    supportingContent = { Text(stringResource(R.string.scan_setting_hint)) },
                    trailingContent = { Switch(checked = settings.receiptScanEnabled, onCheckedChange = viewModel::setReceiptScanEnabled) },
                    modifier = Modifier.clickable { viewModel.setReceiptScanEnabled(!settings.receiptScanEnabled) },
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.appcheck_title)) },
                    supportingContent = { Text(stringResource(R.string.appcheck_hint)) },
                )
                when (val t = tokenState) {
                    SettingsViewModel.TokenState.Hidden, SettingsViewModel.TokenState.Loading ->
                        OutlinedButton(
                            onClick = viewModel::showToken,
                            enabled = t == SettingsViewModel.TokenState.Hidden,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) { Text(stringResource(R.string.appcheck_show)) }
                    SettingsViewModel.TokenState.Unavailable ->
                        Text(
                            stringResource(R.string.appcheck_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    is SettingsViewModel.TokenState.Ready -> Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectionContainer {
                            Text(t.info.token, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                scope.launch {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("App Check", t.info.token)))
                                    snackbar.showSnackbar(tokenCopied)
                                }
                            }) { Text(stringResource(R.string.appcheck_copy)) }
                            OutlinedButton(onClick = { uriHandler.openUri(t.info.consoleUrl) }) { Text(stringResource(R.string.appcheck_open_console)) }
                        }
                        Text(
                            stringResource(R.string.appcheck_steps),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SectionTitle(stringResource(R.string.data))
            ListItem(
                headlineContent = { Text(stringResource(R.string.export_backup)) },
                supportingContent = { Text(stringResource(R.string.export_backup_hint)) },
                modifier = Modifier.clickable { exportJson.launch("mono-gastos-backup-$today.json") },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.import_backup)) },
                supportingContent = { Text(stringResource(R.string.import_backup_hint)) },
                modifier = Modifier.clickable { importJson.launch(arrayOf("*/*")) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.export_csv)) },
                supportingContent = { Text(stringResource(R.string.export_csv_hint)) },
                modifier = Modifier.clickable { exportCsv.launch("mono-gastos-movimientos-$today.csv") },
            )

            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MonoMascot(MonoMood.SITTING, size = 96.dp)
                Column {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.version, appVersion(context)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("", modifier = Modifier.padding(bottom = 24.dp))
        }
    }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.import_confirm_title)) },
            text = { Text(stringResource(R.string.import_confirm_message)) },
            confirmButton = { TextButton(onClick = { pendingImport = null; viewModel.importJson(uri) }) { Text(stringResource(R.string.replace)) } },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun appVersion(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
