package com.example.robotarm.ui.theme.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun RobotPreviewPanel(
    draftState: Map<Int, Int>,
    servoSignals: Map<Int, Int>? = null,
    modifier: Modifier = Modifier,
    emptyText: String = "Выберите позицию для предпросмотра",
    poseStyle: HandPreviewPoseStyle = HandPreviewPoseStyle.Live,
    detailLevel: HandPreviewDetail = HandPreviewDetail.Minimal,
    enableIdleAnimation: Boolean = false,
    alwaysShowModel: Boolean = false
) {
    val previewSupport = rememberPreviewSupportState()
    val safeDraftState = draftState.ifEmpty { emptyMap() }
    val safeServoSignals = servoSignals.orEmpty()
    val hasPoseData = safeDraftState.isNotEmpty() || safeServoSignals.isNotEmpty()

    when {
        !alwaysShowModel && !hasPoseData -> PreviewMessageCard(
            text = emptyText,
            modifier = modifier
        )

        !previewSupport.isAvailable -> PreviewMessageCard(
            text = previewSupport.unavailableMessage ?: "3D-предпросмотр сейчас недоступен.",
            modifier = modifier
        )

        else -> RobotHand3DPreview(
            draftState = safeDraftState,
            signalState = safeServoSignals,
            modifier = modifier,
            showUI = false,
            enableIdleAnimation = enableIdleAnimation,
            poseStyle = poseStyle,
            detailLevel = detailLevel
        )
    }
}

@Composable
private fun PreviewMessageCard(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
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
