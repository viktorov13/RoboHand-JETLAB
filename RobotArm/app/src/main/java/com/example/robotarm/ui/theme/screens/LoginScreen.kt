package com.example.robotarm.ui.theme.screens

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.robotarm.data.AuthResponse
import com.example.robotarm.data.EndpointConfig
import com.example.robotarm.data.LoginRequest
import com.example.robotarm.data.MainNetworkClient
import com.example.robotarm.data.ProfileResponse
import com.example.robotarm.data.SessionManager
import com.example.robotarm.data.extractApiMessage
import com.example.robotarm.data.extractNetworkMessage
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToForgot: () -> Unit
) {
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isEmailError by remember { mutableStateOf(false) }
    var isPasswordError by remember { mutableStateOf(false) }

    val myTextFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(0xFF2D3663),
        unfocusedBorderColor = Color(0xFF8E95B0),
        errorBorderColor = Color.Red,
        focusedContainerColor = Color(0xFFF2F5F8),
        unfocusedContainerColor = Color(0xFFF2F5F8),
        errorContainerColor = Color(0xFFFFF2F2),
        focusedLabelColor = Color(0xFF2D3663),
        unfocusedLabelColor = Color(0xFF8E95B0),
        errorLabelColor = Color.Red
    )

    val cyrillicRegex = Regex("[а-яА-ЯёЁ]")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF2F5F8))
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Войти\nв аккаунт",
            style = com.example.robotarm.ui.theme.ScreenTitleTextStyle.copy(lineHeight = 30.sp),
            color = Color(0xFF2D3663),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(36.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { newValue ->
                    email = newValue.replace(cyrillicRegex, "")
                    isEmailError = email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()
                },
                label = { Text("Ваш Email") },
                isError = isEmailError,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = myTextFieldColors,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    capitalization = KeyboardCapitalization.None
                )
            )

            if (isEmailError) {
                Text(
                    text = "Неверный формат Email",
                    color = Color.Red,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .padding(top = 4.dp, start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { newValue ->
                    password = newValue.replace(cyrillicRegex, "")
                    isPasswordError = password.isNotEmpty() && password.length < 8
                },
                label = { Text("Пароль") },
                isError = isPasswordError,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = null,
                            tint = Color.Black
                        )
                    }
                },
                colors = myTextFieldColors,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )

            if (isPasswordError) {
                Text(
                    text = "Минимум 8 символов",
                    color = Color.Red,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .padding(top = 4.dp, start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Забыли пароль?",
                color = Color.Black,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .align(Alignment.Start)
                    .clickable { onNavigateToForgot() }
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    isLoading = true

                    MainNetworkClient.enqueueWithHostRecovery(
                        context = context,
                        callFactory = { MainNetworkClient.getApi(context).login(LoginRequest(email, password)) },
                        onResponse = { _, response ->
                            isLoading = false

                            if (!response.isSuccessful) {
                                Toast.makeText(
                                    context,
                                    response.extractApiMessage("Неверный логин или пароль"),
                                    Toast.LENGTH_LONG
                                ).show()
                                return@enqueueWithHostRecovery
                            }

                            val token = response.body()?.token.orEmpty()
                            val userUUID = response.body()?.uuid.orEmpty()
                            if (token.isBlank() || userUUID.isBlank()) {
                                Toast.makeText(context, "Сервер вернул пустую сессию", Toast.LENGTH_LONG).show()
                                return@enqueueWithHostRecovery
                            }

                            val fallbackName = email.substringBefore("@").ifBlank { "Пользователь" }
                            SessionManager.saveAuthToken(context, userUUID, email, fallbackName, "", token)

                            MainNetworkClient.getApi(context).getProfile().enqueue(object : Callback<ProfileResponse> {
                                override fun onResponse(
                                    call: Call<ProfileResponse>,
                                    response: Response<ProfileResponse>
                                ) {
                                    if (response.isSuccessful) {
                                        response.body()?.let { profile ->
                                            SessionManager.updateProfile(
                                                context,
                                                email = profile.email,
                                                name = profile.name,
                                                surname = profile.surname
                                            )
                                        }
                                    }
                                    onLoginSuccess()
                                }

                                override fun onFailure(call: Call<ProfileResponse>, t: Throwable) {
                                    onLoginSuccess()
                                }
                            })
                        },
                        onFailure = { t ->
                            isLoading = false
                            Toast.makeText(
                                context,
                                "Нет связи с сервером ${EndpointConfig.getServerEndpoint(context)}: ${t.extractNetworkMessage("ошибка сети")}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2D3663),
                    disabledContainerColor = Color(0xFF8692A6)
                ),
                enabled = !isLoading && email.isNotBlank() && !isEmailError && password.length >= 8 && !isPasswordError
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.height(24.dp))
                } else {
                    Text("Войти", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Нет аккаунта? Зарегистрироваться",
                color = Color.Black,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable { onNavigateToRegister() }
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}
