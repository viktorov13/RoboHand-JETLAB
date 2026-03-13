package com.example.robotarm.ui.theme.screens

import android.opengl.Matrix
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.robotarm.model.idlePresetSignals
import com.example.robotarm.model.percentToServoSignal
import com.example.robotarm.model.servoSignalRanges
import com.example.robotarm.model.servoSignalToPercent
import io.github.sceneview.Scene
import io.github.sceneview.math.Position
import io.github.sceneview.node.CameraNode
import io.github.sceneview.node.LightNode
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import java.util.UUID
import kotlinx.coroutines.delay

private data class AxisConfig(
    val servoId: Int,
    val axisX: Float,
    val axisY: Float,
    val axisZ: Float,
    val maxAngle: Float = 90f,
    val invert: Boolean = false,
    val isBidirectional: Boolean = false
)

enum class HandPreviewPoseStyle {
    Live,
    Relaxed
}

enum class HandPreviewDetail {
    Full,
    Compact,
    Minimal
}

private const val PatriotHandAsset = "FinalHand_PATRIOT.glb"
private const val PreviewDefaultZoom = 8.0f
private const val PreviewDefaultOffsetY = 0.8f
private const val PreviewDefaultRotationY = -18f
private const val PreviewDefaultTiltX = 0f
private const val PreviewCameraDistance = 3.0f
private const val PreviewCameraHeight = 0.1f

private val previewBackgroundBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xFFF1F5FA),
        Color(0xFFD9E3EE),
        Color(0xFFC8D4E2)
    )
)

private val patriotBoneRig = mapOf(
    "Bone.001" to listOf(AxisConfig(1, 0f, 0f, -1f, maxAngle = 6f)),
    "Bone.019" to listOf(
        AxisConfig(2, 1f, 0f, 0f, maxAngle = 10f, isBidirectional = true),
        AxisConfig(3, 0f, 0f, 1f, invert = true)
    ),
    "Bone.020" to listOf(AxisConfig(4, 0f, 0f, 1f, invert = true)),
    "Bone.021" to listOf(AxisConfig(5, 0f, 0f, 1f, invert = true)),
    "Bone.016" to listOf(
        AxisConfig(6, 1f, 0f, 0f, maxAngle = 10f, isBidirectional = true),
        AxisConfig(7, 0f, 0f, 1f, invert = true)
    ),
    "Bone.017" to listOf(AxisConfig(8, 0f, 0f, 1f, invert = true)),
    "Bone.018" to listOf(AxisConfig(9, 0f, 0f, 1f, invert = true)),
    "Bone.009" to listOf(
        AxisConfig(10, 1f, 0f, 0f, maxAngle = 10f, isBidirectional = true),
        AxisConfig(11, 0f, 0f, 1f, invert = true)
    ),
    "Bone.011" to listOf(AxisConfig(12, 0f, 0f, 1f, invert = true)),
    "Bone.012" to listOf(AxisConfig(13, 0f, 0f, 1f, invert = true)),
    "Bone.008" to listOf(
        AxisConfig(14, 1f, 0f, 0f, maxAngle = 10f, isBidirectional = true),
        AxisConfig(15, 0f, 0f, 1f, invert = true)
    ),
    "Bone.010" to listOf(AxisConfig(16, 0f, 0f, 1f, invert = true)),
    "Bone.013" to listOf(AxisConfig(17, 0f, 0f, 1f, invert = true)),
    "Bone.003" to listOf(AxisConfig(18, 0f, 0f, 1f, maxAngle = 30f)),
    "Bone.022" to listOf(AxisConfig(19, 1f, 0f, 0f, invert = true, maxAngle = 30f)),
    "Bone.004" to listOf(AxisConfig(20, 0f, 0f, 1f)),
    "Bone.005" to listOf(AxisConfig(21, 0f, 0f, 1f))
)

private object PreviewRenderCoordinator {
    var activeOwnerId by mutableStateOf<String?>(null)
        private set

    fun acquire(ownerId: String) {
        if (activeOwnerId != ownerId) {
            activeOwnerId = ownerId
        }
    }

    fun release(ownerId: String) {
        if (activeOwnerId == ownerId) {
            activeOwnerId = null
        }
    }
}

@Composable
fun RobotHand3DPreview(
    draftState: Map<Int, Int>,
    signalState: Map<Int, Int>? = null,
    modifier: Modifier = Modifier,
    showUI: Boolean = false,
    enableIdleAnimation: Boolean = false,
    poseStyle: HandPreviewPoseStyle = HandPreviewPoseStyle.Live,
    detailLevel: HandPreviewDetail = HandPreviewDetail.Full
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewOwnerId = rememberSaveable { UUID.randomUUID().toString() }
    var isPreviewVisible by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var isRenderReady by remember(previewOwnerId) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, previewOwnerId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START,
                Lifecycle.Event.ON_RESUME -> {
                    isPreviewVisible = true
                }

                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> {
                    isPreviewVisible = false
                    isRenderReady = false
                    PreviewRenderCoordinator.release(previewOwnerId)
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            PreviewRenderCoordinator.release(previewOwnerId)
        }
    }

    LaunchedEffect(isPreviewVisible, previewOwnerId) {
        if (!isPreviewVisible) {
            isRenderReady = false
            PreviewRenderCoordinator.release(previewOwnerId)
            return@LaunchedEffect
        }

        isRenderReady = false
        delay(160)
        if (isPreviewVisible) {
            PreviewRenderCoordinator.acquire(previewOwnerId)
            isRenderReady = true
        }
    }

    val isRenderActive = isPreviewVisible &&
        isRenderReady &&
        PreviewRenderCoordinator.activeOwnerId == previewOwnerId

    if (!isRenderActive) {
        PreviewPlaceholder(modifier = modifier)
        return
    }

    ActiveRobotHand3DPreview(
        draftState = draftState.ifEmpty { emptyMap() },
        signalState = signalState.orEmpty(),
        modifier = modifier,
        showUI = showUI,
        enableIdleAnimation = enableIdleAnimation,
        poseStyle = poseStyle,
        detailLevel = detailLevel
    )
}

@Composable
private fun ActiveRobotHand3DPreview(
    draftState: Map<Int, Int>,
    signalState: Map<Int, Int>,
    modifier: Modifier,
    showUI: Boolean,
    enableIdleAnimation: Boolean,
    poseStyle: HandPreviewPoseStyle,
    detailLevel: HandPreviewDetail
) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val modelNodeResult = remember(engine, modelLoader) {
        runCatching {
            ModelNode(
                modelInstance = modelLoader.createModelInstance(assetFileLocation = PatriotHandAsset),
                autoAnimate = false,
                scaleToUnits = 1.0f
            ).apply {
                centerOrigin()
                isShadowCaster = detailLevel == HandPreviewDetail.Full
                isShadowReceiver = detailLevel == HandPreviewDetail.Full
            }
        }
    }
    val modelNode = modelNodeResult.getOrNull()
    val modelError = modelNodeResult.exceptionOrNull()

    if (modelNode == null) {
        PreviewPlaceholder(
            modifier = modifier,
            text = modelError?.localizedMessage ?: "Не удалось загрузить 3D-модель руки."
        )
        return
    }

    val cameraNode = remember(engine) {
        CameraNode(engine = engine).apply {
            position = Position(x = 0f, y = PreviewCameraHeight, z = PreviewCameraDistance)
            lookAt(Position(x = 0f, y = 0f, z = 0f))
        }
    }

    val mainLightNode = remember(engine, detailLevel) {
        LightNode(
            engine = engine,
            type = com.google.android.filament.LightManager.Type.DIRECTIONAL,
            apply = {
                intensity(
                    when (detailLevel) {
                        HandPreviewDetail.Full -> 80_000f
                        HandPreviewDetail.Compact -> 68_000f
                        HandPreviewDetail.Minimal -> 58_000f
                    }
                )
            }
        ).apply {
            position = Position(x = 2f, y = 2f, z = 2f)
            lookAt(Position(x = 0f, y = 0f, z = 0f))
        }
    }

    val restTransforms = remember(modelNode) { mutableMapOf<Int, FloatArray>() }
    val previewSignals = remember(draftState, signalState, poseStyle) {
        servoSignalRanges.keys.associateWith { servoId ->
            previewSignal(
                servoId = servoId,
                percentState = draftState,
                signalState = signalState
            )
        }
    }

    var interactiveZoomScale by rememberSaveable { mutableFloatStateOf(PreviewDefaultZoom) }
    var interactiveModelOffsetY by rememberSaveable { mutableFloatStateOf(PreviewDefaultOffsetY) }
    var interactiveRotationY by rememberSaveable { mutableFloatStateOf(PreviewDefaultRotationY) }
    var interactiveTiltX by rememberSaveable { mutableFloatStateOf(PreviewDefaultTiltX) }

    val zoomScale = if (showUI) interactiveZoomScale else PreviewDefaultZoom
    val modelOffsetY = if (showUI) interactiveModelOffsetY else PreviewDefaultOffsetY
    val previewRotationY = if (showUI) interactiveRotationY else PreviewDefaultRotationY
    val previewTiltX = if (showUI) interactiveTiltX else PreviewDefaultTiltX

    val idleDrift = if (enableIdleAnimation && detailLevel == HandPreviewDetail.Full) {
        val idleTransition = rememberInfiniteTransition(label = "patriotHandIdle")
        idleTransition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "patriotHandIdleDrift"
        ).value
    } else {
        0f
    }

    LaunchedEffect(
        modelNode,
        zoomScale,
        modelOffsetY,
        previewRotationY,
        previewTiltX,
        idleDrift
    ) {
        runCatching {
            cameraNode.position = Position(x = 0f, y = PreviewCameraHeight, z = PreviewCameraDistance)
            cameraNode.lookAt(Position(x = 0f, y = 0f, z = 0f))
            modelNode.scale = Position(zoomScale, zoomScale, zoomScale)
            modelNode.position = Position(x = 0f, y = -(modelOffsetY + (idleDrift * 0.04f)), z = 0f)
            modelNode.rotation = Position(
                x = previewTiltX + (idleDrift * 0.7f),
                y = previewRotationY + (idleDrift * 1.2f),
                z = 0f
            )
        }
    }

    LaunchedEffect(modelNode, previewSignals, poseStyle) {
        runCatching {
            applyPatriotHandPose(
                engine = engine,
                modelNode = modelNode,
                servoSignals = previewSignals,
                poseStyle = poseStyle,
                restTransforms = restTransforms
            )
        }
    }

    val interactionModifier = if (showUI) {
        Modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                interactiveRotationY = (interactiveRotationY + (pan.x * 0.22f)).normalizedDegrees()
                interactiveTiltX = (interactiveTiltX - (pan.y * 0.14f)).coerceIn(-36f, 36f)
                interactiveZoomScale = (interactiveZoomScale * zoom).coerceIn(4.5f, 12f)
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .background(
                brush = previewBackgroundBrush,
                shape = RoundedCornerShape(12.dp)
            )
            .then(interactionModifier),
        contentAlignment = Alignment.Center
    ) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            modelLoader = modelLoader,
            cameraNode = cameraNode,
            mainLightNode = mainLightNode,
            childNodes = listOf(modelNode),
            isOpaque = false
        )

        if (showUI) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-65).dp)
                    .size(width = 180.dp, height = 40.dp)
                    .graphicsLayer {
                        rotationZ = -90f
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    },
                contentAlignment = Alignment.Center
            ) {
                Slider(
                    value = modelOffsetY,
                    onValueChange = { interactiveModelOffsetY = it },
                    valueRange = -2.2f..2.2f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White.copy(alpha = 0.6f),
                        inactiveTrackColor = Color.DarkGray
                    )
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        interactiveZoomScale = (interactiveZoomScale + 0.5f).coerceAtMost(12f)
                    },
                    containerColor = Color(0xFFDDE6F8)
                ) {
                    Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }

                SmallFloatingActionButton(
                    onClick = {
                        interactiveZoomScale = (interactiveZoomScale - 0.5f).coerceAtLeast(4.5f)
                    },
                    containerColor = Color(0xFFDDE6F8)
                ) {
                    Text("-", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }

                SmallFloatingActionButton(
                    onClick = {
                        interactiveZoomScale = PreviewDefaultZoom
                        interactiveModelOffsetY = PreviewDefaultOffsetY
                        interactiveRotationY = PreviewDefaultRotationY
                        interactiveTiltX = PreviewDefaultTiltX
                    },
                    containerColor = Color(0xFFDDE6F8)
                ) {
                    Text("R", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun applyPatriotHandPose(
    engine: com.google.android.filament.Engine,
    modelNode: ModelNode,
    servoSignals: Map<Int, Int>,
    poseStyle: HandPreviewPoseStyle,
    restTransforms: MutableMap<Int, FloatArray>
) {
    val asset = modelNode.model
    val transformManager = engine.transformManager

    patriotBoneRig.forEach { (boneName, axes) ->
        val entity = asset.getFirstEntityByName(boneName)
        if (entity == 0) {
            return@forEach
        }

        val instance = transformManager.getInstance(entity)
        if (instance == 0) {
            return@forEach
        }

        val restMatrix = restTransforms.getOrPut(entity) {
            FloatArray(16).also { matrix ->
                transformManager.getTransform(instance, matrix)
            }
        }

        val rotationMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

        axes.forEach { config ->
            val percentValue = previewPercent(
                servoId = config.servoId,
                servoSignals = servoSignals,
                poseStyle = poseStyle
            )

            var angle = if (config.isBidirectional) {
                ((percentValue - 50f) / 50f) * config.maxAngle
            } else {
                (percentValue / 100f) * config.maxAngle
            }

            if (config.invert) {
                angle = -angle
            }

            Matrix.rotateM(
                rotationMatrix,
                0,
                angle,
                config.axisX,
                config.axisY,
                config.axisZ
            )
        }

        val finalMatrix = FloatArray(16)
        Matrix.multiplyMM(finalMatrix, 0, restMatrix, 0, rotationMatrix, 0)
        transformManager.setTransform(instance, finalMatrix)
    }
}

private fun previewPercent(
    servoId: Int,
    servoSignals: Map<Int, Int>,
    poseStyle: HandPreviewPoseStyle
): Float {
    val signal = servoSignals[servoId]
        ?: idlePresetSignals[servoId]
        ?: return 0f
    val livePercent = runCatching {
        servoSignalToPercent(servoId, signal).toFloat()
    }.getOrDefault(0f)

    if (poseStyle == HandPreviewPoseStyle.Live) {
        return livePercent
    }

    val idleSignal = idlePresetSignals[servoId] ?: signal
    val idlePercent = runCatching {
        servoSignalToPercent(servoId, idleSignal).toFloat()
    }.getOrDefault(livePercent)

    return lerp(idlePercent, livePercent, 0.86f)
}

private fun previewSignal(
    servoId: Int,
    percentState: Map<Int, Int>,
    signalState: Map<Int, Int>
): Int {
    val range = servoSignalRanges[servoId] ?: return 0
    val rawSignal = signalState[servoId]
    if (rawSignal != null) {
        return rawSignal.coerceIn(range.min, range.max)
    }

    val percent = percentState[servoId]
    return if (percent != null) {
        percentToServoSignal(servoId, percent)
    } else {
        idlePresetSignals[servoId] ?: ((range.min + range.max) / 2)
    }
}

private fun lerp(start: Float, end: Float, fraction: Float): Float {
    return start + ((end - start) * fraction)
}

private fun Float.normalizedDegrees(): Float {
    val value = this % 360f
    return when {
        value > 180f -> value - 360f
        value < -180f -> value + 360f
        else -> value
    }
}

@Composable
private fun PreviewPlaceholder(
    modifier: Modifier,
    text: String? = null
) {
    Box(
        modifier = modifier.background(
            brush = previewBackgroundBrush,
            shape = RoundedCornerShape(12.dp)
        ),
        contentAlignment = Alignment.Center
    ) {
        text?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = Color(0xFF2D3663),
                fontSize = 14.sp
            )
        }
    }
}
