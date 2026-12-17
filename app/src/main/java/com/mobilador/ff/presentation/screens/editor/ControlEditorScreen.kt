package com.mobilador.ff.presentation.screens.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mobilador.ff.R
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.presentation.components.MobiladorTopBar

@Composable
fun ControlEditorScreen(
    profileId: String,
    onBack: () -> Unit,
    viewModel: ControlEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val profile = state.profile

    Scaffold(
        topBar = {
            MobiladorTopBar(
                title = profile?.name ?: stringResource(R.string.editor_default_title),
                onBack = onBack,
                actions = {
                    if (state.selectedControlIndex >= 0) {
                        IconButton(onClick = { viewModel.removeControl(state.selectedControlIndex) }) {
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
                        Text(
                            text = stringResource(
                                R.string.control_key_line,
                                control.boundSources().joinToString {
                                    com.mobilador.ff.domain.model.InputSourceCodec.encode(it) ?: "?"
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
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

    // --- Diálogo para adicionar controle ---
    if (state.showAddDialog) {
        AddControlDialog(
            onConfirm = { type, label -> viewModel.addControl(type, label) },
            onDismiss = viewModel::dismissAddDialog,
        )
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
