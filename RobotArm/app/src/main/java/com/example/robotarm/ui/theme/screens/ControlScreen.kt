package com.example.robotarm.ui.theme.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.example.robotarm.model.FingerConfig
import com.example.robotarm.model.ServoConfig
import com.example.robotarm.model.sampleFingers
import com.example.robotarm.viewmodel.ControlViewModel

@Composable
fun ControlScreen(
    modifier: Modifier = Modifier,
    viewModel: ControlViewModel = viewModel()
) {
    val context = LocalContext.current
    val isSending by viewModel.isSending.collectAsState()
    val draftState by viewModel.draftState.collectAsState()
    val notice by viewModel.notice.collectAsState()
    val pendingServoSignals by ControlDraftTransfer.pendingServoSignals.collectAsState()
    val previewSupport = rememberPreviewSupportState()

    LaunchedEffect(pendingServoSignals) {
        pendingServoSignals?.let { pendingSignals ->
            viewModel.loadServoSignals(pendingSignals)
            ControlDraftTransfer.clear()
        }
    }

    // ГЛАВНЫЙ СТОЛБЕЦ ЭКРАНА
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = "Ручное управление",
            style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
            color = Color(0xFF2D3663),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // ВЕРХНЯЯ ПОЛОВИНА: СПИСОК ПОЛЗУНКОВ
        LazyColumn(
            modifier = Modifier.weight(0.5f), // Сделал 50/50 для удобства
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(sampleFingers) { finger ->
                FingerCard(
                    finger = finger,
                    draftState = draftState,
                    onValueChange = { servoId, newValue ->
                        viewModel.updateServoPosition(servoId, newValue.toInt())
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (!previewSupport.isAvailable) {
            PreviewUnavailableCard(
                text = previewSupport.unavailableMessage ?: "3D-предпросмотр сейчас недоступен.",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.4f)
            )
        } else {
            RobotHand3DPreview(
                draftState = draftState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.4f),
                showUI = true,
                enableIdleAnimation = false,
                detailLevel = HandPreviewDetail.Minimal
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { viewModel.resetToIdle() },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = !isSending,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6B728E))
        ) {
            Text("Сброс", fontSize = 18.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        notice?.let { currentNotice ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (currentNotice.isError) Color(0xFFFFE3E3) else Color(0xFFE3F4E8)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = currentNotice.message,
                    color = if (currentNotice.isError) Color(0xFF9A1F1F) else Color(0xFF1B5E20),
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // КНОПКА ПРИМЕНИТЬ (Теперь она правильно внизу!)
        Button(
            onClick = { viewModel.applyChanges(context) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663)),
            enabled = !isSending
        ) {
            if (isSending) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
            } else {
                Text("Применить", fontSize = 18.sp)
            }
        }
    } // Конец функции ControlScreen
}

// --- ВСПОМОГАТЕЛЬНЫЕ ФУНКЦИИ ТЕПЕРЬ СНАРУЖИ, ГДЕ ИМ И МЕСТО ---

@Composable
fun FingerCard(
    finger: FingerConfig,
    draftState: Map<Int, Int>,
    onValueChange: (Int, Float) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFDDE6F8)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = finger.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.Black
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.background(Color.White).padding(16.dp)) {
                    finger.servos.forEach { servo ->
                        ServoControl(servo, draftState, onValueChange)
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewUnavailableCard(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0x34495EFF), shape = RoundedCornerShape(12.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color(0xFF2D3663),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ServoControl(
    servo: ServoConfig,
    draftState: Map<Int, Int>,
    onValueChange: (Int, Float) -> Unit
) {
    val servoIdInt = try {
        servo.id.replace("s", "", ignoreCase = true).toInt()
    } catch (e: Exception) { 0 }

    val currentValue = draftState[servoIdInt]?.toFloat() ?: servo.value

    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = servo.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        Slider(
            value = currentValue,
            onValueChange = { newValue ->
                onValueChange(servoIdInt, newValue)
            },
            valueRange = servo.min..servo.max,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFF3F51B5),
                activeTrackColor = Color(0xFF3F51B5),
                inactiveTrackColor = Color.LightGray
            ),
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = servo.min.toInt().toString(), fontSize = 12.sp, color = Color.Gray)
            Text(text = currentValue.toInt().toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(text = servo.max.toInt().toString(), fontSize = 12.sp, color = Color.Gray)
        }
    }
}
