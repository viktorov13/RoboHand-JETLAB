package com.example.robotarm.ui.theme.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.robotarm.model.SavedPreset
import com.example.robotarm.model.sampleFingers
import com.example.robotarm.model.servoSignalToPercent
import com.example.robotarm.viewmodel.PresetsViewModel
import kotlinx.coroutines.delay

@Composable
fun PresetsScreen(
    isConnected: Boolean,
    onNavigateToControl: () -> Unit = {},
    viewModel: PresetsViewModel = viewModel()
) {
    val context = LocalContext.current
    val savedPresets by viewModel.presets.collectAsState()
    val isApplying by viewModel.isApplying.collectAsState()
    val applyNotice by viewModel.applyNotice.collectAsState()

    var isCreatingNew by remember { mutableStateOf(false) }
    var selectedPresetId by remember { mutableStateOf<String?>(null) }
    var presetToEdit by remember { mutableStateOf<SavedPreset?>(null) }
    val selectedPreset = remember(savedPresets, selectedPresetId) {
        savedPresets.firstOrNull { it.id == selectedPresetId }
    }
    val previewSignals = remember(selectedPreset) {
        selectedPreset?.servoSignals.orEmpty()
    }
    val selectedPresetName = selectedPreset?.name.orEmpty()
    var showInstantNotification by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        viewModel.refresh(context)
    }

    LaunchedEffect(savedPresets, selectedPresetId) {
        if (selectedPresetId != null && selectedPreset == null) {
            selectedPresetId = null
        }
    }

    LaunchedEffect(showInstantNotification) {
        if (showInstantNotification) {
            delay(2000)
            showInstantNotification = false
        }
    }

    if (isCreatingNew || presetToEdit != null) {
        CreatePresetScreen(
            initialPreset = presetToEdit,
            onCancel = {
                isCreatingNew = false
                presetToEdit = null
            },
            onSave = { name, positions ->
                viewModel.savePreset(context, presetToEdit?.id, name, positions)
                isCreatingNew = false
                presetToEdit = null
            }
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Text(
                    text = "Сохраненные позиции",
                    style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
                    color = Color(0xFF2D3663),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (savedPresets.isEmpty()) {
                    Box(modifier = Modifier.weight(0.5f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Вы не добавили ни одной позиции", color = Color.Gray)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(0.5f)
                    ) {
                        items(savedPresets, key = { it.id }) { preset ->
                            PresetCard(
                                preset = preset,
                                isSelected = selectedPresetId == preset.id,
                                onClick = {
                                    selectedPresetId = if (selectedPresetId == preset.id) {
                                        null
                                    } else {
                                        preset.id
                                    }
                                },
                                onEdit = {
                                    if (!preset.isBuiltIn) {
                                        selectedPresetId = null
                                        presetToEdit = preset
                                    }
                                },
                                onDelete = {
                                    viewModel.deletePreset(context, preset.id)
                                    if (selectedPresetId == preset.id) {
                                        selectedPresetId = null
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                RobotPreviewPanel(
                    draftState = emptyMap(),
                    servoSignals = previewSignals.ifEmpty { emptyMap() },
                    poseStyle = HandPreviewPoseStyle.Live,
                    detailLevel = HandPreviewDetail.Minimal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.4f),
                    emptyText = "Выберите сохранённую позицию,\nчтобы увидеть её предпросмотр"
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            selectedPresetId?.let { presetId ->
                                viewModel.applyPreset(context, presetId)
                                showInstantNotification = true
                            }
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663)),
                        contentPadding = PaddingValues(4.dp),
                        enabled = selectedPreset != null && !isApplying && isConnected
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text(
                                "Применить",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Button(
                        onClick = {
                            selectedPreset?.let { preset ->
                                ControlDraftTransfer.setPendingServoSignals(preset.servoSignals)
                                onNavigateToControl()
                            }
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663)),
                        contentPadding = PaddingValues(4.dp),
                        enabled = selectedPreset != null
                    ) {
                        Text(
                            "Редактировать в ручном управлении",
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                applyNotice?.let { notice ->
                    Text(
                        text = notice.message,
                        color = if (notice.isError) Color.Red else Color(0xFF1B7F4A),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                TextButton(
                    onClick = {
                        selectedPresetId = null
                        presetToEdit = null
                        isCreatingNew = true
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    Text(
                        "Добавить новую позицию",
                        color = Color(0xFF2D3663),
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                    )
                }
            }

            if (showInstantNotification && selectedPreset != null && isConnected && !isApplying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 140.dp, start = 16.dp, end = 16.dp)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            showInstantNotification = false
                        }
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF333333)),
                        shape = RoundedCornerShape(8.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                    ) {
                        Text(
                            text = "Команда \"$selectedPresetName\" отправлена",
                            color = Color.White,
                            modifier = Modifier.padding(16.dp),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PresetCard(
    preset: SavedPreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .height(100.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFFDDE6F8) else Color.White
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(if (isSelected) 4.dp else 1.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = preset.name,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp, end = 36.dp, bottom = 12.dp),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2D3663),
                maxLines = 3
            )

            if (preset.isBuiltIn) {
                Text(
                    text = "HTML preset",
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                    fontSize = 12.sp,
                    color = Color(0xFF5B6580)
                )
            } else {
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Меню", tint = Color(0xFF2D3663))
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Изменить") },
                            onClick = {
                                showMenu = false
                                onEdit()
                            },
                            leadingIcon = { Icon(Icons.Default.Edit, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить", color = Color.Red) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color.Red) }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(16.dp)
                    .border(2.dp, Color(0xFF2D3663), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFF2D3663), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun CreatePresetScreen(
    initialPreset: SavedPreset? = null,
    onCancel: () -> Unit,
    onSave: (String, Map<Int, Int>) -> Unit
) {
    var name by remember(initialPreset?.id) { mutableStateOf(initialPreset?.name.orEmpty()) }
    val initialPositions = remember(initialPreset?.id) {
        initialPreset?.servoSignals.orEmpty().mapNotNull { (servoId, signal) ->
            runCatching {
                servoId to servoSignalToPercent(servoId, signal)
            }.getOrNull()
        }.toMap()
    }
    val tempPositions = remember(initialPreset?.id) {
        mutableStateMapOf<Int, Int>().apply {
            putAll(initialPositions)
        }
    }
    val previewDraftState = remember(initialPreset?.id, tempPositions.size, tempPositions.hashCode()) {
        tempPositions.toMap().ifEmpty { initialPositions.ifEmpty { emptyMap() } }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = Color(0xFF2D3663))
            }
            Text(
                text = if (initialPreset == null) "Новая позиция" else "Редактирование",
                style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
                color = Color(0xFF2D3663),
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Название") },
            placeholder = { Text("Например: Захват предмета", color = Color(0xFFB0B0B0)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedPlaceholderColor = Color(0xFFB0B0B0),
                unfocusedPlaceholderColor = Color(0xFFB0B0B0)
            )
        )
        Text(
            "Напишите название, чтобы Вы смогли идентифицировать позицию",
            fontSize = 12.sp,
            color = Color.Gray,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(sampleFingers) { finger ->
                var expanded by remember { mutableStateOf(false) }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(12.dp))
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(finger.name, fontWeight = FontWeight.Bold)
                            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
                        }
                        AnimatedVisibility(visible = expanded) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                finger.servos.forEach { servo ->
                                    val servoId = servo.id
                                        .replace("s", "", ignoreCase = true)
                                        .toIntOrNull()
                                        ?: return@forEach
                                    val sliderVal = tempPositions[servoId]?.toFloat() ?: servo.value

                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(text = servo.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }

                                        Slider(
                                            value = sliderVal,
                                            onValueChange = {
                                                tempPositions[servoId] = it.toInt()
                                            },
                                            valueRange = servo.min..servo.max,
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color(0xFF2D3663),
                                                activeTrackColor = Color(0xFF2D3663)
                                            )
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(text = servo.min.toInt().toString(), fontSize = 12.sp, color = Color.Gray)
                                            Text(text = sliderVal.toInt().toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(text = servo.max.toInt().toString(), fontSize = 12.sp, color = Color.Gray)
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        RobotPreviewPanel(
            draftState = previewDraftState,
            servoSignals = emptyMap(),
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            poseStyle = HandPreviewPoseStyle.Live,
            detailLevel = HandPreviewDetail.Minimal,
            alwaysShowModel = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f).height(50.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3663))
            ) {
                Text("Отмена", color = Color(0xFF2D3663))
            }
            Button(
                onClick = { onSave(name, tempPositions.toMap()) },
                modifier = Modifier.weight(1f).height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663)),
                enabled = name.isNotEmpty()
            ) {
                Text(if (initialPreset == null) "Создать" else "Сохранить")
            }
        }
    }
}
