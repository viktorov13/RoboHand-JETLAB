package com.example.robotarm.ui.theme.screens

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.robotarm.data.EndpointConfig
import com.example.robotarm.data.MainNetworkClient
import com.example.robotarm.data.ProfileResponse
import com.example.robotarm.data.SessionManager
import com.example.robotarm.data.UpdateProfileRequest
import com.example.robotarm.ui.theme.components.GearBackground
import com.example.robotarm.ui.theme.components.ServerHostSection
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToForgotPassword: () -> Unit
) {
    val context = LocalContext.current

    var serverHost by remember { mutableStateOf(EndpointConfig.getHost(context)) }
    var name by remember { mutableStateOf(SessionManager.getUserName(context)) }
    var surname by remember { mutableStateOf(SessionManager.getUserSurname(context)) }
    var email by remember { mutableStateOf(SessionManager.getUserEmail(context).orEmpty()) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var currentPasswordVisible by remember { mutableStateOf(false) }
    var newPasswordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var networkMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(0xFF2D3663),
        unfocusedBorderColor = Color(0xFF8E95B0),
        focusedContainerColor = Color(0xFFF2F5F8),
        unfocusedContainerColor = Color(0xFFF2F5F8)
    )

    LaunchedEffect(Unit) {
        MainNetworkClient.getApi(context).getProfile().enqueue(object : Callback<ProfileResponse> {
            override fun onResponse(call: Call<ProfileResponse>, response: Response<ProfileResponse>) {
                isLoading = false
                if (!response.isSuccessful) {
                    errorMessage = "Не удалось загрузить профиль"
                    return
                }

                response.body()?.let { profile ->
                    name = profile.name
                    surname = profile.surname
                    email = profile.email
                    SessionManager.updateProfile(context, profile.email, profile.name, profile.surname)
                }
            }

            override fun onFailure(call: Call<ProfileResponse>, t: Throwable) {
                isLoading = false
                errorMessage = "Нет связи с сервером"
            }
        })
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF2F5F8))) {
        GearBackground(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(600.dp)
                .offset(x = 200.dp, y = 200.dp)
                .padding(bottom = 40.dp)
        )

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF2D3663))
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color(0xFF2D3663))
                }
                Text(
                    text = "Настройки",
                    style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
                    color = Color(0xFF2D3663),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFDDE6F8))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Адрес подключения",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2D3663),
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Введите только IP или домен. Порты 8081 и 8082 приложение подставит автоматически.",
                        color = Color(0xFF2D3663).copy(alpha = 0.75f),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    ServerHostSection(
                        host = serverHost,
                        onHostChange = {
                            serverHost = it
                            networkMessage = null
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            serverHost = EndpointConfig.saveHost(context, serverHost)
                            networkMessage = "Новый адрес сохранён"
                            Toast.makeText(context, "Адрес подключения сохранён", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6B728E))
                    ) {
                        Text("Сохранить адрес")
                    }
                    networkMessage?.let { message ->
                        Text(
                            text = message,
                            color = Color(0xFF2E7D32),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Профиль",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2D3663),
                        fontSize = 16.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorMessage = null
                            successMessage = null
                        },
                        label = { Text("Имя") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = textFieldColors
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = surname,
                        onValueChange = {
                            surname = it
                            errorMessage = null
                            successMessage = null
                        },
                        label = { Text("Фамилия") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = textFieldColors
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                            successMessage = null
                        },
                        label = { Text("Email") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = textFieldColors
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Смена пароля",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2D3663),
                        fontSize = 16.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Оставьте поля ниже пустыми, если не хотите менять пароль.",
                        fontSize = 12.sp,
                        color = Color(0xFF6B728E)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsPasswordField(
                        value = currentPassword,
                        onValueChange = {
                            currentPassword = it
                            errorMessage = null
                            successMessage = null
                        },
                        label = "Текущий пароль",
                        isVisible = currentPasswordVisible,
                        onToggleVisibility = { currentPasswordVisible = !currentPasswordVisible },
                        colors = textFieldColors
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsPasswordField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            errorMessage = null
                            successMessage = null
                        },
                        label = "Новый пароль",
                        isVisible = newPasswordVisible,
                        onToggleVisibility = { newPasswordVisible = !newPasswordVisible },
                        colors = textFieldColors
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsPasswordField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorMessage = null
                            successMessage = null
                        },
                        label = "Повторите новый пароль",
                        isVisible = confirmPasswordVisible,
                        onToggleVisibility = { confirmPasswordVisible = !confirmPasswordVisible },
                        colors = textFieldColors
                    )

                    TextButton(onClick = onNavigateToForgotPassword) {
                        Text("Забыли текущий пароль? Сбросить по коду", color = Color(0xFF2D3663))
                    }
                }
            }

            errorMessage?.let { message ->
                Text(
                    text = message,
                    color = Color(0xFFC62828),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            successMessage?.let { message ->
                Text(
                    text = message,
                    color = Color(0xFF2E7D32),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val wantsPasswordChange =
                        currentPassword.isNotBlank() || newPassword.isNotBlank() || confirmPassword.isNotBlank()

                    if (name.isBlank() || surname.isBlank() || email.isBlank()) {
                        errorMessage = "Имя, фамилия и email обязательны"
                        return@Button
                    }

                    if (wantsPasswordChange) {
                        if (currentPassword.isBlank()) {
                            errorMessage = "Введите текущий пароль"
                            return@Button
                        }
                        if (newPassword.length < 8) {
                            errorMessage = "Новый пароль должен быть не короче 8 символов"
                            return@Button
                        }
                        if (newPassword != confirmPassword) {
                            errorMessage = "Новые пароли не совпадают"
                            return@Button
                        }
                    }

                    isSaving = true
                    errorMessage = null
                    successMessage = null

                    MainNetworkClient.getApi(context).updateProfile(
                        UpdateProfileRequest(
                            email = email,
                            name = name,
                            surname = surname,
                            current_password = currentPassword.ifBlank { null },
                            new_password = newPassword.ifBlank { null }
                        )
                    ).enqueue(object : Callback<ProfileResponse> {
                        override fun onResponse(call: Call<ProfileResponse>, response: Response<ProfileResponse>) {
                            isSaving = false
                            if (!response.isSuccessful) {
                                errorMessage = when (response.code()) {
                                    401 -> "Неверный текущий пароль"
                                    409 -> "Этот email уже занят"
                                    else -> "Не удалось сохранить изменения"
                                }
                                return
                            }

                            response.body()?.let { profile ->
                                SessionManager.updateProfile(context, profile.email, profile.name, profile.surname)
                            }
                            currentPassword = ""
                            newPassword = ""
                            confirmPassword = ""
                            successMessage = "Изменения сохранены"
                            Toast.makeText(context, "Профиль обновлён", Toast.LENGTH_SHORT).show()
                        }

                        override fun onFailure(call: Call<ProfileResponse>, t: Throwable) {
                            isSaving = false
                            errorMessage = "Нет связи с сервером"
                        }
                    })
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663)),
                enabled = !isSaving
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Text("Сохранить изменения")
                }
            }
        }
    }
}

@Composable
private fun SettingsPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    colors: TextFieldColors
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        colors = colors,
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            val icon = if (isVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility
            IconButton(onClick = onToggleVisibility) {
                Icon(icon, contentDescription = null, tint = Color.Black)
            }
        }
    )
}
