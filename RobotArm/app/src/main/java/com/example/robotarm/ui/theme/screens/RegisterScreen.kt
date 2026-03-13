package com.example.robotarm.ui.theme.screens

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.robotarm.data.ApiMessageResponse
import com.example.robotarm.data.AuthResponse
import com.example.robotarm.data.ConfirmRegistrationRequest
import com.example.robotarm.data.MainNetworkClient
import com.example.robotarm.data.RegisterRequest
import com.example.robotarm.data.SessionManager
import com.example.robotarm.data.extractApiMessage
import com.example.robotarm.data.extractNetworkMessage
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var surname by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var verificationCode by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isCodeSent by remember { mutableStateOf(false) }

    var isEmailError by remember { mutableStateOf(false) }
    var isPasswordError by remember { mutableStateOf(false) }
    var isNameError by remember { mutableStateOf(false) }

    val cyrillicRegex = Regex("[а-яА-ЯёЁ]")
    val passwordStrength = remember(password) {
        var score = 0
        if (password.length >= 8) score++
        if (password.length >= 10) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { !it.isLetterOrDigit() } || password.any { it.isDigit() }) score++
        score
    }
    val (strengthColor, strengthText) = when (passwordStrength) {
        0 -> Color.Transparent to ""
        1 -> Color.Red to "Слабый"
        2 -> Color(0xFFFF9800) to "Средний"
        3 -> Color(0xFF2196F3) to "Хороший"
        else -> Color(0xFF4CAF50) to "Надежный"
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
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
            text = "Создать\nаккаунт",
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
            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    if (!isCodeSent && it.length <= 30 && it.all(Char::isLetter)) {
                        name = it
                        isNameError = name.isNotEmpty() && name.length < 2
                    }
                },
                label = { Text("Имя") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = textFieldColors,
                singleLine = true,
                isError = isNameError,
                enabled = !isCodeSent && !isLoading,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )
            if (isNameError) {
                Text(
                    "Минимум 2 буквы",
                    color = Color.Red,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Start).padding(top = 4.dp, start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = surname,
                onValueChange = {
                    if (!isCodeSent && it.length <= 30 && it.all(Char::isLetter)) {
                        surname = it
                    }
                },
                label = { Text("Фамилия") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = textFieldColors,
                singleLine = true,
                enabled = !isCodeSent && !isLoading,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { newValue ->
                    if (!isCodeSent) {
                        email = newValue.replace(cyrillicRegex, "")
                        isEmailError = email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()
                    }
                },
                label = { Text("Ваш Email") },
                isError = isEmailError,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = textFieldColors,
                singleLine = true,
                enabled = !isCodeSent && !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    capitalization = KeyboardCapitalization.None
                )
            )
            if (isEmailError) {
                Text(
                    "Неверный формат Email",
                    color = Color.Red,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Start).padding(top = 4.dp, start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { newValue ->
                    if (!isCodeSent) {
                        password = newValue.replace(cyrillicRegex, "")
                        isPasswordError = password.isNotEmpty() && password.length < 8
                    }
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
                colors = textFieldColors,
                singleLine = true,
                enabled = !isCodeSent && !isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )

            if (!isCodeSent && password.isNotEmpty()) {
                if (isPasswordError) {
                    Text(
                        "Минимум 8 символов",
                        color = Color.Red,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.Start).padding(top = 4.dp, start = 4.dp)
                    )
                }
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
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                    ) {
                        Text(strengthText, color = strengthColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("${password.length} симв.", color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }

            if (isCodeSent) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = verificationCode,
                    onValueChange = { verificationCode = it },
                    label = { Text("Код из письма") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = textFieldColors,
                    singleLine = true,
                    enabled = !isLoading
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Код отправлен на $email. Введите его, чтобы подтвердить почту и завершить регистрацию.",
                    color = Color(0xFF6B728E),
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    if (!isCodeSent) {
                        isLoading = true
                        MainNetworkClient.enqueueWithHostRecovery(
                            context = context,
                            callFactory = {
                                MainNetworkClient.getApi(context).requestRegistrationCode(
                                    RegisterRequest(email, password, name, surname)
                                )
                            },
                            onResponse = { _, response ->
                                isLoading = false
                                if (response.isSuccessful) {
                                    isCodeSent = true
                                    Toast.makeText(context, "Код подтверждения отправлен на почту", Toast.LENGTH_LONG).show()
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

                    if (verificationCode.isBlank()) {
                        Toast.makeText(context, "Введите код из письма", Toast.LENGTH_SHORT).show()
                        return@Button
                    }

                    isLoading = true
                    MainNetworkClient.enqueueWithHostRecovery(
                        context = context,
                        callFactory = {
                            MainNetworkClient.getApi(context).confirmRegistration(
                                ConfirmRegistrationRequest(email = email, code = verificationCode)
                            )
                        },
                        onResponse = { _, response ->
                            isLoading = false
                            if (!response.isSuccessful) {
                                Toast.makeText(
                                    context,
                                    response.extractApiMessage("Не удалось подтвердить код"),
                                    Toast.LENGTH_LONG
                                ).show()
                                return@enqueueWithHostRecovery
                            }

                            val token = response.body()?.token.orEmpty()
                            val userUUID = response.body()?.uuid.orEmpty()
                            if (token.isBlank() || userUUID.isBlank()) {
                                Toast.makeText(context, "Сервер вернул пустую сессию", Toast.LENGTH_SHORT).show()
                                return@enqueueWithHostRecovery
                            }

                            SessionManager.saveAuthToken(context, userUUID, email, name, surname, token)
                            onRegisterSuccess()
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
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2D3663),
                    disabledContainerColor = Color(0xFF8692A6)
                ),
                enabled = !isLoading &&
                    !isEmailError &&
                    email.isNotBlank() &&
                    !isPasswordError &&
                    password.length >= 8 &&
                    !isNameError &&
                    name.length >= 2 &&
                    (!isCodeSent || verificationCode.isNotBlank())
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.height(24.dp))
                } else {
                    Text(
                        if (isCodeSent) "Подтвердить и войти" else "Отправить код",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isCodeSent) {
                TextButton(
                    onClick = {
                        isLoading = true
                        MainNetworkClient.enqueueWithHostRecovery(
                            context = context,
                            callFactory = {
                                MainNetworkClient.getApi(context).requestRegistrationCode(
                                    RegisterRequest(email, password, name, surname)
                                )
                            },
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

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Уже есть аккаунт? Войти",
                color = Color.Black,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable { onNavigateToLogin() }
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}
