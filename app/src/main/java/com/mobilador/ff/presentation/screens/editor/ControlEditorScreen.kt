@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mobilador.ff.presentation.screens.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.mobilador.ff.R
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.InputSource
import com.mobilador.ff.domain.model.MouseButtonType
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.model.WheelDirection
import com.mobilador.ff.domain.profile.IssueCode
import com.mobilador.ff.presentation.components.MobiladorTopBar

@Composable
fun ControlEditorScreen(
    profileId: String,
    onBack: () -> Unit,
    viewModel: ControlEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val profile = state.profile

    // --- "Desfazer" depois de remover um controle (ver confirmRemove/undoRemoval no ViewModel) ---
    val snackbarHostState = remember { SnackbarHostState() }
    val undoMessage = stringResource(R.string.control_removed_message)
    val undoActionLabel = stringResource(R.string.action_undo)
    LaunchedEffect(state.pendingRemoval) {
        if (state.pendingRemoval != null) {
            val result = snackbarHostState.showSnackbar(
                message = undoMessage,
                actionLabel = undoActionLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoRemoval() else viewModel.dismissUndo()
        }
    }

    Scaffold(
        topBar = {
            MobiladorTopBar(
                title = profile?.name ?: stringResource(R.string.editor_default_title),
                onBack = onBack,
                actions = {
                    if (state.selectedControlIndex >= 0) {
                        IconButton(onClick = viewModel::requestRemoveSelected) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_remove_control))
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::showAddDialog) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add_control))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            // --- Área visual de mapeamento (proporção 16:9) ---
            if (profile != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .aspectRatio(16f / 9f)
                        .background(Color(0xFF1A1B1F)),
                ) {
                    MappingCanvas(
                        controls = profile.controls,
                        selectedIndex = state.selectedControlIndex,
                        gridDivisions = state.gridDivisions,
                        onTapControl = viewModel::selectControl,
                        onDragControl = viewModel::moveControl,
                    )
                }

                // --- Tecla global: suspender mira (pertence ao perfil, não a um controle) ---
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = stringResource(R.string.aim_suspend_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(4.dp))
                    BindChip(
                        label = slotLabel(BindSlot.CURSOR_TOGGLE),
                        value = profile.cursorToggleKey,
                        onClick = { viewModel.startBinding(BindSlot.CURSOR_TOGGLE) },
                        onClear = { viewModel.clearBinding(BindSlot.CURSOR_TOGGLE) },
                    )
                    if (state.profileIssues.any { it.code == IssueCode.TOGGLE_CONFLICT }) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.warning_toggle_conflict),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // --- Info do controle selecionado ---
                if (state.selectedControlIndex in profile.controls.indices) {
                    val control = profile.controls[state.selectedControlIndex]
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = stringResource(R.string.control_label_line, control.label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(
                                R.string.control_type_position_line,
                                control.type.name,
                                control.position.x,
                                control.position.y,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        val slots = slotsFor(control.type)
                        if (slots.isEmpty()) {
                            Text(
                                text = stringResource(R.string.bind_slots_none),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                slots.forEach { slot ->
                                    val value = control.sourceFor(slot)
                                    BindChip(
                                        label = slotLabel(slot),
                                        value = value,
                                        onClick = { viewModel.startBinding(slot) },
                                        onClear = { viewModel.clearBinding(slot) },
                                    )
                                }
                            }
                        }
                        if (state.profileIssues.any { it.code == IssueCode.DUPLICATE_BINDING && it.controlId == control.id }) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.warning_duplicate_binding),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // --- Info geral ---
                Text(
                    text = stringResource(
                        R.string.controls_grid_summary,
                        profile.controls.size,
                        state.gridDivisions,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            Spacer(Modifier.height(80.dp))
        }
    }

    // --- Confirmação antes de remover um controle ---
    if (state.confirmRemoveIndex in (profile?.controls?.indices ?: IntRange.EMPTY)) {
        val target = profile!!.controls[state.confirmRemoveIndex]
        AlertDialog(
            onDismissRequest = viewModel::dismissRemoveConfirm,
            title = { Text(stringResource(R.string.dialog_remove_control_title)) },
            text = { Text(stringResource(R.string.dialog_remove_control_message, target.label)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRemove) {
                    Text(stringResource(R.string.action_remove_control))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRemoveConfirm) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    // --- Diálogo para adicionar controle ---
    if (state.showAddDialog) {
        AddControlDialog(
            onConfirm = { type, label -> viewModel.addControl(type, label) },
            onDismiss = viewModel::dismissAddDialog,
        )
    }

    // --- Diálogo de captura de tecla/botão do mouse ---
    state.bindingSlot?.let { slot ->
        BindCaptureDialog(
            slotLabel = slotLabel(slot),
            onCapture = viewModel::applyBinding,
            onDismiss = viewModel::cancelBinding,
            // "Suspender mira" só aceita tecla física: o banco (ProfileEntity) só
            // persiste essa tecla como Int (keyCode), não InputSource genérico.
            keysOnly = slot == BindSlot.CURSOR_TOGGLE,
        )
    }
}

/** Quais "slots" de entrada cada tipo de controle aceita (ver ControlMapping). */
private fun slotsFor(type: ControlType): List<BindSlot> = when (type) {
    ControlType.TAP -> listOf(BindSlot.PRIMARY)
    ControlType.COMBO -> listOf(BindSlot.PRIMARY, BindSlot.MODIFIER)
    ControlType.JOYSTICK -> listOf(BindSlot.UP, BindSlot.DOWN, BindSlot.LEFT, BindSlot.RIGHT)
    ControlType.AIM -> emptyList()
}

private fun com.mobilador.ff.domain.model.ControlMapping.sourceFor(slot: BindSlot): InputSource? = when (slot) {
    BindSlot.PRIMARY -> primary
    BindSlot.MODIFIER -> modifier
    BindSlot.UP -> up
    BindSlot.DOWN -> down
    BindSlot.LEFT -> left
    BindSlot.RIGHT -> right
    BindSlot.CURSOR_TOGGLE -> null // não pertence a um controle; ver cursorToggleKey no perfil
}

@Composable
private fun slotLabel(slot: BindSlot): String = when (slot) {
    BindSlot.PRIMARY -> stringResource(R.string.bind_slot_primary)
    BindSlot.MODIFIER -> stringResource(R.string.bind_slot_modifier)
    BindSlot.UP -> stringResource(R.string.bind_slot_up)
    BindSlot.DOWN -> stringResource(R.string.bind_slot_down)
    BindSlot.LEFT -> stringResource(R.string.bind_slot_left)
    BindSlot.RIGHT -> stringResource(R.string.bind_slot_right)
    BindSlot.CURSOR_TOGGLE -> stringResource(R.string.bind_slot_cursor_toggle)
}

@Composable
private fun formatInputSource(source: InputSource): String = when (source) {
    is InputSource.Key -> android.view.KeyEvent.keyCodeToString(source.keyCode).removePrefix("KEYCODE_")
    is InputSource.Mouse -> when (source.button) {
        MouseButtonType.LEFT -> stringResource(R.string.bind_mouse_left)
        MouseButtonType.RIGHT -> stringResource(R.string.bind_mouse_right)
        MouseButtonType.MIDDLE -> stringResource(R.string.bind_mouse_middle)
        MouseButtonType.BACK -> stringResource(R.string.bind_mouse_back)
        MouseButtonType.FORWARD -> stringResource(R.string.bind_mouse_forward)
    }
    is InputSource.Wheel -> if (source.direction == WheelDirection.UP) {
        stringResource(R.string.bind_wheel_up)
    } else {
        stringResource(R.string.bind_wheel_down)
    }
}

private fun mouseButtonFor(buttons: PointerButtons): MouseButtonType? = when {
    buttons.isPrimaryPressed -> MouseButtonType.LEFT
    buttons.isSecondaryPressed -> MouseButtonType.RIGHT
    buttons.isTertiaryPressed -> MouseButtonType.MIDDLE
    buttons.isBackPressed -> MouseButtonType.BACK
    buttons.isForwardPressed -> MouseButtonType.FORWARD
    else -> null
}

@Composable
private fun BindChip(
    label: String,
    value: InputSource?,
    onClick: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        val valueText = value?.let { formatInputSource(it) } ?: stringResource(R.string.bind_not_set)
        Text(
            text = "$label: $valueText",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        if (value != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.action_clear_binding),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .size(14.dp)
                    .clickable(onClick = onClear),
            )
        }
    }
}

/**
 * Tela cheia e focável: captura a próxima tecla física do teclado (onKeyEvent)
 * ou clique de botão do mouse (lê PointerButtons do evento de ponteiro cru).
 */
@Composable
private fun BindCaptureDialog(
    slotLabel: String,
    onCapture: (InputSource) -> Unit,
    onDismiss: () -> Unit,
    keysOnly: Boolean = false,
) {
    val focusRequester = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .focusRequester(focusRequester)
                .focusable()
                .onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        onCapture(InputSource.Key(event.nativeKeyEvent.keyCode))
                        true
                    } else {
                        false
                    }
                }
                .then(
                    if (keysOnly) {
                        Modifier
                    } else {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Press) {
                                        mouseButtonFor(event.buttons)?.let { onCapture(InputSource.Mouse(it)) }
                                    }
                                }
                            }
                        }
                    },
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.bind_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.bind_dialog_instruction, slotLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        }
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }
}

@Composable
private fun MappingCanvas(
    controls: List<com.mobilador.ff.domain.model.ControlMapping>,
    selectedIndex: Int,
    gridDivisions: Int,
    onTapControl: (Int) -> Unit,
    onDragControl: (Int, NormalizedPoint) -> Unit,
) {
    var dragIndex by remember { mutableStateOf(-1) }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(controls) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val nx = offset.x / w
                    val ny = offset.y / h
                    // Encontrar controle mais próximo
                    val hitIndex = controls.indexOfFirst { c ->
                        val dx = c.position.x - nx
                        val dy = c.position.y - ny
                        dx * dx + dy * dy < 0.002f // raio ~4.5% da tela
                    }
                    if (hitIndex >= 0) onTapControl(hitIndex)
                }
            }
            .pointerInput(controls) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val nx = offset.x / w
                        val ny = offset.y / h
                        dragIndex = controls.indexOfFirst { c ->
                            val dx = c.position.x - nx
                            val dy = c.position.y - ny
                            dx * dx + dy * dy < 0.002f
                        }
                    },
                    onDrag = { change, _ ->
                        if (dragIndex >= 0) {
                            change.consume()
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val nx = (change.position.x / w).coerceIn(0f, 1f)
                            val ny = (change.position.y / h).coerceIn(0f, 1f)
                            onDragControl(dragIndex, NormalizedPoint(nx, ny))
                        }
                    },
                    onDragEnd = { dragIndex = -1 },
                    onDragCancel = { dragIndex = -1 },
                )
            },
    ) {
        // Grid
        val gridColor = Color.White.copy(alpha = 0.08f)
        for (i in 1 until gridDivisions) {
            val x = size.width * i / gridDivisions
            val y = size.height * i / gridDivisions
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height))
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y))
        }

        // Controles
        controls.forEachIndexed { index, control ->
            val px = control.position.x * size.width
            val py = control.position.y * size.height
            val isSelected = index == selectedIndex
            val color = when (control.type) {
                ControlType.TAP -> Color(0xFF2F7BFF)
                ControlType.JOYSTICK -> Color(0xFF4CAF50)
                ControlType.AIM -> Color(0xFFFF9800)
                ControlType.COMBO -> Color(0xFFE040FB)
            }
            val radius = if (isSelected) 18f else 14f
            drawCircle(
                color = color.copy(alpha = 0.3f),
                radius = radius + 4f,
                center = Offset(px, py),
            )
            drawCircle(
                color = color,
                radius = radius,
                center = Offset(px, py),
            )
            if (isSelected) {
                drawCircle(
                    color = Color.White,
                    radius = radius + 2f,
                    center = Offset(px, py),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                )
            }
        }
    }
}

@Composable
private fun AddControlDialog(
    onConfirm: (ControlType, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(ControlType.TAP) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_add_control_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(30) },
                    label = { Text(stringResource(R.string.label_control_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                // Seletor de tipo de controle: Box + DropdownMenu "estáveis" do
                // Material3, em vez de ExposedDropdownMenuBox/ExposedDropdownMenu
                // (experimentais e sensíveis à versão exata do material3).
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedType.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.label_type)) },
                        trailingIcon = {
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Camada transparente sobre o campo somente leitura, para
                    // capturar o toque e abrir o menu independentemente do
                    // comportamento de foco/clique do OutlinedTextField.
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { expanded = true },
                    )
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ControlType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.name) },
                                onClick = {
                                    selectedType = type
                                    expanded = false
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedType, label) },
                enabled = label.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
