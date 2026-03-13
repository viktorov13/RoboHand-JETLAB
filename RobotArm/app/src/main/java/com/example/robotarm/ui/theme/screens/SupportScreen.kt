package com.example.robotarm.ui.theme.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.example.robotarm.data.ApiMessageResponse
import com.example.robotarm.data.MainNetworkClient
import com.example.robotarm.data.SessionManager
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream

@Composable
fun SupportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val userEmail = SessionManager.getUserEmail(context).orEmpty()
    val userUuid = SessionManager.getUserUUID(context).orEmpty()
    val replyAddress = userEmail.ifBlank { "указанный email" }

    val draft = remember { SupportDraftManager.getDraft(context) }

    var subject by remember { mutableStateOf(draft.subject) }
    var message by remember { mutableStateOf(draft.message) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(draft.uri?.toUri()) }
    var selectedFileName by remember { mutableStateOf<String?>(draft.fileName) }

    var isSending by remember { mutableStateOf(false) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // --- НОВЫЙ СТЕЙТ: Показ превью картинки ---
    var showImagePreview by remember { mutableStateOf(false) }

    LaunchedEffect(subject, message, selectedImageUri, selectedFileName) {
        SupportDraftManager.saveDraft(
            context = context,
            subject = subject,
            message = message,
            uri = selectedImageUri?.toString(),
            fileName = selectedFileName
        )
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileDetails = getFileDetails(context, uri)
            if (fileDetails.size > 15 * 1024 * 1024) {
                Toast.makeText(context, "Файл > 15 МБ!", Toast.LENGTH_LONG).show()
            } else {
                val cachedFile = uriToFile(context, uri)
                if (cachedFile != null) {
                    selectedImageUri = Uri.fromFile(cachedFile)
                    selectedFileName = fileDetails.name
                }
            }
        }
    }

    if (showSuccessDialog) {
        AlertDialog(
            onDismissRequest = { showSuccessDialog = false },
            title = { Text("Сообщение отправлено", fontWeight = FontWeight.Bold, color = Color(0xFF2D3663)) },
            text = { Text("Ваше обращение принято. Мы ответим на почту $replyAddress.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSuccessDialog = false
                        onBack()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663))
                ) { Text("ОК") }
            },
            containerColor = Color.White
        )
    }

    // Оборачиваем весь экран в Box, чтобы поверх него нарисовать оверлей
    Box(modifier = Modifier.fillMaxSize()) {

        // --- ОСНОВНОЙ КОНТЕНТ ЭКРАНА ---
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color(0xFF2D3663))
                }
                Text(
                    "Тех поддержка",
                    style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
                    color = Color(0xFF2D3663),
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Тема обращения") },
                placeholder = { Text("Например: ошибка подключения") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF2D3663)),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Описание проблемы") },
                placeholder = { Text("Подробно опишите, что пошло не так...") },
                modifier = Modifier.fillMaxWidth().height(200.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF2D3663)),
                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start)
            )

            // --- ОБНОВЛЕННАЯ КАРТОЧКА ФАЙЛА ---
            if (selectedImageUri != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showImagePreview = true },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFDDE6F8)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = selectedImageUri,
                            contentDescription = "Превью",
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Crop
                        )

                        Text(
                            text = selectedFileName ?: "Файл",
                            modifier = Modifier.padding(horizontal = 12.dp).weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        IconButton(onClick = {
                            selectedImageUri = null
                            selectedFileName = null
                        }) { Icon(Icons.Default.Close, null) }
                    }
                }
            }

            if (errorMessage != null) {
                Text(errorMessage!!, color = Color.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(
                    onClick = { imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3663)),
                    contentPadding = PaddingValues(0.dp)
                ) { Icon(Icons.Default.AttachFile, null, tint = Color(0xFF2D3663)) }

                Button(
                    onClick = {
                        if (userUuid.isBlank() || userEmail.isBlank()) {
                            errorMessage = "Нужно войти в аккаунт перед отправкой обращения"
                            return@Button
                        }

                        isSending = true
                        errorMessage = null

                        val uuidPart = userUuid.toRequestBody("text/plain".toMediaTypeOrNull())
                        val emailPart = userEmail.toRequestBody("text/plain".toMediaTypeOrNull())
                        val subjectPart = subject.toRequestBody("text/plain".toMediaTypeOrNull())
                        val textPart = message.toRequestBody("text/plain".toMediaTypeOrNull())

                        val imagePart = if (selectedImageUri != null) {
                            val file = selectedImageUri?.path?.let(::File)
                            if (file != null) {
                                val requestFile = file.asRequestBody("image/*".toMediaTypeOrNull())
                                MultipartBody.Part.createFormData("image", file.name, requestFile)
                            } else null
                        } else null

                        MainNetworkClient.getApi(context).sendTicket(
                            uuidPart,
                            emailPart,
                            subjectPart,
                            textPart,
                            imagePart
                        ).enqueue(object : Callback<ApiMessageResponse> {
                            override fun onResponse(call: Call<ApiMessageResponse>, response: Response<ApiMessageResponse>) {
                                isSending = false
                                if (response.isSuccessful) {
                                    showSuccessDialog = true
                                    SupportDraftManager.clearDraft(context)
                                    subject = ""
                                    message = ""
                                    selectedImageUri = null
                                    selectedFileName = null
                                } else {
                                    errorMessage = "Ошибка сервера: ${response.code()}"
                                }
                            }

                            override fun onFailure(call: Call<ApiMessageResponse>, t: Throwable) {
                                isSending = false
                                errorMessage = "Ошибка сети: убедитесь что бэкенд запущен"
                            }
                        })
                    },
                    modifier = Modifier.weight(1f).padding(start = 16.dp).height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2D3663),
                        disabledContainerColor = Color(0xFF8E95B0),
                        disabledContentColor = Color.White
                    ),
                    shape = CircleShape,
                    enabled = !isSending && subject.isNotEmpty() && message.isNotEmpty()
                ) {
                    if (isSending) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    else Text("Отправить письмо", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

// --- ОВЕРЛЕЙ ПРЕВЬЮ КАРТИНКИ ---
        if (showImagePreview && selectedImageUri != null) {
            Dialog(
                onDismissRequest = { showImagePreview = false },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false, // Отключаем стандартные отступы диалога
                    decorFitsSystemWindows = false   // Растягиваем фон на весь экран (включая зону под часами и батареей)
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Я сделал альфу 0.6, чтобы нижний интерфейс почти не отвлекал внимание
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showImagePreview = false },
                    contentAlignment = Alignment.Center
                ) {
                    // Сама картинка
                    AsyncImage(
                        model = selectedImageUri,
                        contentDescription = "Full Preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}, // Пустой клик, чтобы не закрывалось при клике по самой фотке
                        contentScale = ContentScale.Fit
                    )

                    // Кнопка "Назад" в левом верхнем углу
                    IconButton(
                        onClick = { showImagePreview = false },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .systemBarsPadding() // МАГИЯ: Автоматически делает отступ от челки/камеры телефона
                            .padding(top = 8.dp, start = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }
}

// --- УТИЛИТЫ И МЕНЕДЖЕР ЧЕРНОВИКОВ ОСТАЮТСЯ БЕЗ ИЗМЕНЕНИЙ ---
// (Оставь их внизу файла из прошлого сообщения)
data class FileDetails(val name: String, val size: Long)

fun getFileDetails(context: Context, uri: Uri): FileDetails {
    var resultName = "unknown"
    var resultSize: Long = 0
    context.contentResolver.query(uri, null, null, null, null)?.use {
        if (it.moveToFirst()) {
            val ni = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val si = it.getColumnIndex(OpenableColumns.SIZE)
            if (ni != -1) resultName = it.getString(ni)
            if (si != -1) resultSize = it.getLong(si)
        }
    }
    return FileDetails(resultName, resultSize)
}

fun uriToFile(context: Context, uri: Uri): File? {
    val tempFile = File.createTempFile("upload_", ".jpg", context.cacheDir)
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
        }
        return tempFile
    } catch (e: Exception) { return null }
}

data class SupportDraft(
    val subject: String,
    val message: String,
    val uri: String?,
    val fileName: String?
)

object SupportDraftManager {
    private const val PREFS_NAME = "support_draft_prefs"

    fun saveDraft(context: Context, subject: String, message: String, uri: String?, fileName: String?) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putString("subject", subject)
            putString("message", message)
            putString("uri", uri)
            putString("fileName", fileName)
            apply()
        }
    }

    fun getDraft(context: Context): SupportDraft {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SupportDraft(
            subject = prefs.getString("subject", "") ?: "",
            message = prefs.getString("message", "") ?: "",
            uri = prefs.getString("uri", null),
            fileName = prefs.getString("fileName", null)
        )
    }

    fun clearDraft(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { clear() }
    }
}
