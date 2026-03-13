package com.example.robotarm.ui.theme.screens

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.robotarm.data.ApiMessageResponse
import com.example.robotarm.data.ForgotRequest
import com.example.robotarm.data.MainNetworkClient
import com.example.robotarm.data.ResetPasswordRequest
import com.example.robotarm.data.extractApiMessage
import com.example.robotarm.data.extractNetworkMessage
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

@Composable
fun ForgotPasswordScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current

    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isCodeSent by remember { mutableStateOf(false) }

    val passwordStrength = remember(newPassword) {
        var score = 0
        if (newPassword.length >= 8) score++
        if (newPassword.length >= 10) score++
        if (newPassword.any { it.isUpperCase() } && newPassword.any { it.isLowerCase() }) score++
        if (newPassword.any { !it.isLetterOrDigit() } || newPassword.any { it.isDigit() }) score++
        score
    }
    val (strengthColor, strengthText) = when (passwordStrength) {
        0 -> Color.Transparent to ""
        1 -> Color.Red to "Слабый"
        2 -> Color(0xFFFF9800) to "Средний"
        3 -> Color(0xFF2196F3) to "Хороший"
        else -> Color(0xFF4CAF50) to "Надежный"
    }

    val isEmailValid = remember(email) { email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches() }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF2F5F8))) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = Color(0xFF2D3663)
                    )
                }
                Text(
                    text = if (!isCodeSent) "Забыли пароль" else "Восстановление",
                    style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
                    color = Color(0xFF2D3663),
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Spacer(modifier = Modifier.height(40.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Ваш Email") },
                enabled = !isCodeSent,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                isError = email.isNotEmpty() && !isEmailValid,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF2D3663)),
                singleLine = true
            )

            if (isCodeSent) {
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 6) code = it },
                    label = { Text("Код из письма") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF2D3663)),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                PasswordField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = "Новый пароль",
                    isVisible = false,
                    onToggleVisibility = {},
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF2D3663))
                )

                if (newPassword.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                        LinearProgressIndicator(
                            progress = { passwordStrength / 4f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = strengthColor,
                            trackColor = Color.LightGray.copy(alpha = 0.3f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strengthText, color = strengthColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${newPassword.length} симв.", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Отмена", color = Color(0xFF2D3663))
                }

                Button(
                    onClick = {
                        if (!isCodeSent) {
                            if (!isEmailValid) {
                                Toast.makeText(context, "Введите корректный email", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            isLoading = true
                            MainNetworkClient.enqueueWithHostRecovery(
                                context = context,
                                callFactory = { MainNetworkClient.getApi(context).forgotPassword(ForgotRequest(email)) },
                                onResponse = { _, response ->
                                    isLoading = false
                                    if (response.isSuccessful) {
                                        isCodeSent = true
                                        Toast.makeText(context, "Код отправлен на почту", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            response.extractApiMessage("Не удалось отправить код"),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                onFailure = { t ->
                                    isLoading = false
                                    Toast.makeText(
                                        context,
                                        "Нет связи с сервером: ${t.extractNetworkMessage("ошибка сети")}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                            return@Button
                        }

                        if (code.length != 6) {
                            Toast.makeText(context, "Введите 6-значный код", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (newPassword.length < 8 || passwordStrength < 2) {
                            Toast.makeText(context, "Пароль слишком слабый", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        isLoading = true
                        MainNetworkClient.enqueueWithHostRecovery(
                            context = context,
                            callFactory = {
                                MainNetworkClient.getApi(context).resetPassword(
                                    ResetPasswordRequest(email, code, newPassword)
                                )
                            },
                            onResponse = { _, response ->
                                isLoading = false
                                if (response.isSuccessful) {
                                    Toast.makeText(context, "Пароль успешно изменен", Toast.LENGTH_LONG).show()
                                    onNavigateBack()
                                } else {
                                    Toast.makeText(
                                        context,
                                        response.extractApiMessage("Неверный код или ошибка данных"),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            onFailure = { t ->
                                isLoading = false
                                Toast.makeText(
                                    context,
                                    "Нет связи с сервером: ${t.extractNetworkMessage("ошибка сети")}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2D3663),
                        disabledContainerColor = Color(0xFF8692A6)
                    ),
                    enabled = !isLoading && (!isCodeSent || newPassword.isNotBlank())
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.height(24.dp))
                    } else {
                        Text(if (!isCodeSent) "Отправить" else "Сбросить")
                    }
                }
            }

            if (isCodeSent) {
                TextButton(
                    onClick = {
                        isLoading = true
                        MainNetworkClient.enqueueWithHostRecovery(
                            context = context,
                            callFactory = { MainNetworkClient.getApi(context).forgotPassword(ForgotRequest(email)) },
                            onResponse = { _, response ->
                                isLoading = false
                                if (response.isSuccessful) {
                                    Toast.makeText(context, "Новый код отправлен", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        response.extractApiMessage("Не удалось отправить код"),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            onFailure = { t ->
                                isLoading = false
                                Toast.makeText(
                                    context,
                                    "Нет связи с сервером: ${t.extractNetworkMessage("ошибка сети")}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    },
                    enabled = !isLoading
                ) {
                    Text("Отправить код повторно", color = Color(0xFF2D3663))
                }
            }
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    colors: TextFieldColors
) {
    var visible by remember { mutableStateOf(isVisible) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = colors,
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = {
                visible = !visible
                onToggleVisibility()
            }) {
                Icon(
                    if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = null,
                    tint = Color.Black
                )
            }
        }
    )
}
