package com.monogastos.app.ui.screens.transactions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.monogastos.app.R
import com.monogastos.app.data.entity.CategoryEntity
import com.monogastos.app.domain.MonoMood
import com.monogastos.app.ui.components.MonoMascot
import com.monogastos.app.ui.components.LocalCurrency
import com.monogastos.app.ui.components.categoryIcon
import com.monogastos.app.util.Money
import com.monogastos.app.util.shortDate
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val CATEGORY_COLUMNS = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditScreen(onClose: () -> Unit, viewModel: TransactionEditViewModel = hiltViewModel()) {
    val categories by viewModel.categories.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }

    // Escaneo de tickets: foto (cámara o galería) -> el ViewModel rellena el formulario; nunca guarda solo.
    val scanVisible by viewModel.scanVisible.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    var menuOpen by remember { mutableStateOf(false) }
    var showConsent by remember { mutableStateOf(false) }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val path = photoPath
        photoPath = null
        if (taken && path != null) viewModel.scan(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path)))
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(viewModel::scan) }
    val scanDone = stringResource(R.string.scan_done)
    val scanState = viewModel.scanState
    LaunchedEffect(scanState) {
        when (scanState) {
            ScanState.Done -> snackbar.showSnackbar(scanDone)
            is ScanState.Failed -> snackbar.showSnackbar(resources.getString(scanState.message))
            else -> return@LaunchedEffect
        }
        viewModel.consumeScanResult()
    }

    LaunchedEffect(viewModel.finished) { if (viewModel.finished) onClose() }
    // Un gasto nuevo arranca con el teclado abierto en el monto; al editar uno existente no.
    LaunchedEffect(viewModel.loading) {
        if (!viewModel.loading && !viewModel.isEditing) runCatching { amountFocus.requestFocus() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (viewModel.isEditing) R.string.edit_transaction else R.string.new_transaction)) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
                },
                actions = {
                    if (scanVisible) {
                        Box {
                            IconButton(onClick = { if (viewModel.scanConsent) menuOpen = true else showConsent = true }) {
                                Icon(Icons.Outlined.ReceiptLong, contentDescription = stringResource(R.string.scan_receipt))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.scan_take_photo)) },
                                    leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        val file = viewModel.newPhotoFile()
                                        photoPath = file.absolutePath
                                        takePicture.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.scan_from_gallery)) },
                                    leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                )
                            }
                        }
                    }
                    if (viewModel.isEditing) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete)) }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Button(
                onClick = viewModel::save,
                enabled = !viewModel.loading,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).imePadding(),
            ) { Text(stringResource(R.string.save)) }
        },
    ) { padding ->
        if (viewModel.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Box(Modifier.padding(padding).fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AmountField(
                value = viewModel.amountText,
                onValueChange = { viewModel.amountText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                isError = viewModel.amountError,
                focusRequester = amountFocus,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.category), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CategoryGrid(categories, viewModel.categoryId) { id -> viewModel.categoryId = if (viewModel.categoryId == id) null else id }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.date), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DateChips(viewModel.date, onPick = { viewModel.date = it }, onOther = { showDatePicker = true })
            }

            OutlinedTextField(
                value = viewModel.note,
                onValueChange = { viewModel.note = it },
                label = { Text(stringResource(R.string.note)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.size(4.dp))
        }

        if (scanState is ScanState.Scanning) {
            // Tapa el formulario mientras Gemini lee: así no se edita algo que está por rellenarse.
            Column(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f)).pointerInput(Unit) {},
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MonoMascot(MonoMood.ANALYZING, size = 120.dp)
                Text(stringResource(R.string.scan_reading), style = MaterialTheme.typography.titleMedium)
            }
        }
        }
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text(stringResource(R.string.scan_consent_title)) },
            text = { Text(stringResource(R.string.scan_consent_message)) },
            confirmButton = {
                TextButton(onClick = { showConsent = false; viewModel.acceptScanConsent(); menuOpen = true }) {
                    Text(stringResource(R.string.scan_consent_accept))
                }
            },
            dismissButton = { TextButton(onClick = { showConsent = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = viewModel.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { viewModel.date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showDatePicker = false
                }) { Text(stringResource(R.string.accept)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = pickerState) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_transaction_title)) },
            text = { Text(stringResource(R.string.delete_transaction_message)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.delete() }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Monto grande y centrado, sin borde: es lo primero que se completa. El error solo ocupa lugar si aparece. */
@Composable
private fun AmountField(value: String, onValueChange: (String) -> Unit, isError: Boolean, focusRequester: FocusRequester) {
    val style = MaterialTheme.typography.displaySmall.copy(
        fontWeight = FontWeight.Bold,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
    val hint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    // El ancho se mide a mano: con IntrinsicSize el campo quedaba un carácter corto y desplazaba el texto.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fieldWidth = with(density) { measurer.measure(value.ifEmpty { "0" }, style, maxLines = 1, softWrap = false).size.width.toDp() } + 6.dp
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.amount), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(Money.symbol(LocalCurrency.current), style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = style,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.width(fieldWidth).focusRequester(focusRequester),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text("0", style = style.copy(color = hint))
                        inner()
                    }
                },
            )
        }
        if (isError) Text(stringResource(R.string.invalid_amount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** Categorías en filas de [CATEGORY_COLUMNS]: ícono grande y nombre debajo; la elegida lleva un anillo. */
@Composable
private fun CategoryGrid(categories: List<CategoryEntity>, selectedId: Long?, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.chunked(CATEGORY_COLUMNS).forEach { rowItems ->
            Row(Modifier.fillMaxWidth()) {
                rowItems.forEach { c ->
                    val selected = c.id == selectedId
                    val color = Color(c.colorArgb)
                    Column(
                        Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.RadioButton, onClick = { onSelect(c.id) })
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape)
                                .background(color.copy(alpha = if (selected) 0.28f else 0.14f))
                                .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(categoryIcon(c.iconKey), contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                        }
                        Text(
                            c.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Completa la última fila para que sus ítems no se estiren a todo el ancho.
                repeat(CATEGORY_COLUMNS - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Hoy / Ayer / otra fecha: casi todos los gastos se anotan el mismo día o al siguiente. */
@Composable
private fun DateChips(date: LocalDate, onPick: (LocalDate) -> Unit, onOther: () -> Unit) {
    val today = LocalDate.now()
    val isCustom = date != today && date != today.minusDays(1)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = date == today, onClick = { onPick(today) }, label = { Text(stringResource(R.string.today)) })
        FilterChip(selected = date == today.minusDays(1), onClick = { onPick(today.minusDays(1)) }, label = { Text(stringResource(R.string.yesterday)) })
        FilterChip(
            selected = isCustom,
            onClick = onOther,
            label = { Text(if (isCustom) date.shortDate() else stringResource(R.string.other_date)) },
            leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = stringResource(R.string.pick_date), modifier = Modifier.size(18.dp)) },
        )
    }
}
