package com.example.robotarm.ui.theme.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.robotarm.data.ApiMessageResponse
import com.example.robotarm.data.DeleteAccountRequest
import com.example.robotarm.data.MainNetworkClient
import com.example.robotarm.data.ProfileResponse
import com.example.robotarm.data.SessionManager
import com.example.robotarm.data.extractApiMessage
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

@Composable
fun ProfileScreen(
    onNavigateToHistory: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogoutSuccess: () -> Unit // <-- НОВЫЙ КОЛБЭК ДЛЯ ВЫХОДА
) {
    val context = LocalContext.current
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) } // Флаг для загрузки при выходе
    var isDeleting by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var deletePasswordVisible by remember { mutableStateOf(false) }

    var userEmail by remember { mutableStateOf(SessionManager.getUserEmail(context) ?: "email@example.com") }
    var firstName by remember { mutableStateOf(SessionManager.getUserName(context)) }
    var lastName by remember { mutableStateOf(SessionManager.getUserSurname(context)) }

    LaunchedEffect(Unit) {
        MainNetworkClient.getApi(context).getProfile().enqueue(object : Callback<ProfileResponse> {
            override fun onResponse(call: Call<ProfileResponse>, response: Response<ProfileResponse>) {
                if (!response.isSuccessful) {
                    return
                }

                response.body()?.let { profile ->
                    firstName = profile.name
                    lastName = profile.surname
                    userEmail = profile.email
                    SessionManager.updateProfile(context, profile.email, profile.name, profile.surname)
                }
            }

            override fun onFailure(call: Call<ProfileResponse>, t: Throwable) {
                // Оставляем локальный кэш, если сеть сейчас недоступна.
            }
        })
    }

    if (showLogoutDialog) {
        LogoutDialog(
            isLoggingOut = isLoggingOut,
            onDismiss = { if (!isLoggingOut) showLogoutDialog = false },
            onConfirm = {
                isLoggingOut = true

                MainNetworkClient.getApi(context).logout().enqueue(object : Callback<ApiMessageResponse> {
                    override fun onResponse(call: Call<ApiMessageResponse>, response: Response<ApiMessageResponse>) {
                        isLoggingOut = false
                        showLogoutDialog = false

                        if (response.isSuccessful) {
                            SessionManager.clearAuth(context)
                            onLogoutSuccess()
                        } else {
                            val message = if (response.code() in 400..499) {
                                "Сеанс завершен локально"
                            } else {
                                "Сервер не подтвердил выход, выполнен локальный выход"
                            }
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            SessionManager.clearAuth(context)
                            onLogoutSuccess()
                        }
                    }

                    override fun onFailure(call: Call<ApiMessageResponse>, t: Throwable) {
                        isLoggingOut = false
                        showLogoutDialog = false

                        Toast.makeText(context, "Локальный выход (нет сети)", Toast.LENGTH_SHORT).show()
                        SessionManager.clearAuth(context)
                        onLogoutSuccess()
                    }
                })
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    showDeleteDialog = false
                    deletePassword = ""
                }
            },
            title = {
                Text(
                    "Удалить аккаунт",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF8B1E1E),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column {
                    Text(
                        "Это действие необратимо. Введите текущий пароль, чтобы удалить аккаунт.",
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Текущий пароль") },
                        singleLine = true,
                        visualTransformation = if (deletePasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { deletePasswordVisible = !deletePasswordVisible }) {
                                Icon(
                                    if (deletePasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null
                                )
                            }
                        }
                    )
                }
            },
            containerColor = Color.White,
            confirmButton = {
                Button(
                    onClick = {
                        isDeleting = true
                        MainNetworkClient.getApi(context).deleteProfile(
                            DeleteAccountRequest(current_password = deletePassword)
                        ).enqueue(object : Callback<ApiMessageResponse> {
                            override fun onResponse(
                                call: Call<ApiMessageResponse>,
                                response: Response<ApiMessageResponse>
                            ) {
                                isDeleting = false
                                if (response.isSuccessful) {
                                    showDeleteDialog = false
                                    deletePassword = ""
                                    SessionManager.clearAuth(context)
                                    Toast.makeText(context, "Аккаунт удалён", Toast.LENGTH_LONG).show()
                                    onLogoutSuccess()
                                } else {
                                    Toast.makeText(
                                        context,
                                        response.extractApiMessage("Не удалось удалить аккаунт"),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }

                            override fun onFailure(call: Call<ApiMessageResponse>, t: Throwable) {
                                isDeleting = false
                                Toast.makeText(context, "Нет связи с сервером", Toast.LENGTH_LONG).show()
                            }
                        })
                    },
                    enabled = !isDeleting && deletePassword.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB33A3A))
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                    } else {
                        Text("Удалить аккаунт")
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        if (!isDeleting) {
                            showDeleteDialog = false
                            deletePassword = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isDeleting,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3663))
                ) {
                    Text("Отмена")
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Личный кабинет",
            style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
            color = Color(0xFF2D3663),
            modifier = Modifier.padding(vertical = 16.dp)
        )

        // Карточка пользователя
        Card(
            modifier = Modifier.fillMaxWidth().height(120.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF4A5585))
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(70.dp).background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, null, modifier = Modifier.size(40.dp), tint = Color(0xFF4A5585))
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(firstName, color = Color.White, fontWeight = FontWeight.Bold)
                    if (lastName.isNotEmpty()) {
                        Text(lastName, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text(userEmail, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        ProfileMenuItem("История позиций") { onNavigateToHistory() }
        ProfileMenuItem("Связаться с тех поддержкой") { onNavigateToSupport() }
        ProfileMenuItem("Настройки") { onNavigateToSettings() }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = { showLogoutDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663)),
            modifier = Modifier.width(200.dp)
        ) {
            Text("Выйти из профиля")
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = { showDeleteDialog = true },
            modifier = Modifier.width(200.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB33A3A)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFB33A3A))
        ) {
            Text("Удалить аккаунт")
        }
    }
}

@Composable
fun ProfileMenuItem(text: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFFDDE6F8)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = text, color = Color.Black, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, null, modifier = Modifier.size(14.dp), tint = Color.Black)
        }
    }
}

@Composable
fun LogoutDialog(
    isLoggingOut: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Выход из профиля",
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2D3663),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                "Вы уверены, что хотите выйти из профиля?\nВаши данные будут сохранены.",
                textAlign = TextAlign.Center,
                fontSize = 14.sp
            )
        },
        containerColor = Color.White,
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663)),
                enabled = !isLoggingOut // Блокируем кнопку, пока идет запрос
            ) {
                if (isLoggingOut) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                } else {
                    Text("Выйти из профиля")
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3663)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF2D3663)),
                enabled = !isLoggingOut
            ) { Text("Отмена") }
        }
    )
}
