package com.example.robotarm.ui.theme.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.robotarm.data.EndpointConfig
import com.example.robotarm.data.NetworkClient
import com.example.robotarm.data.StatusResponse
import com.example.robotarm.data.extractNetworkMessage
import com.example.robotarm.ui.theme.components.ServerHostSection
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

@Composable
fun ConnectionScreen(
    onConnectSuccess: () -> Unit,
    onSkipConnection: () -> Unit
) {
    val context = LocalContext.current
    var host by remember { mutableStateOf(NetworkClient.getCurrentHost(context)) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val isEmulator = remember { EndpointConfig.isProbablyEmulator() }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (errorMessage == null) Icons.Default.Wifi else Icons.Default.WifiOff,
            contentDescription = null,
            modifier = Modifier.size(100.dp),
            tint = if (errorMessage == null) Color(0xFF2D3663) else Color.Red
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Поиск Робота",
            style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
            color = Color(0xFF2D3663)
        )

        Spacer(modifier = Modifier.height(32.dp))

        ServerHostSection(
            host = host,
            onHostChange = { host = it }
        )

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                color = Color.Red,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                isLoading = true
                errorMessage = null

                host = NetworkClient.setHost(context, host)
                NetworkClient.getApi(context).checkStatus().enqueue(object : Callback<StatusResponse> {
                    override fun onResponse(call: Call<StatusResponse>, response: Response<StatusResponse>) {
                        isLoading = false
                        if (response.isSuccessful && response.body()?.status == "online") {
                            onConnectSuccess()
                        } else {
                            errorMessage = "Контроллер ответил с кодом ${response.code()}"
                        }
                    }

                    override fun onFailure(call: Call<StatusResponse>, t: Throwable) {
                        isLoading = false
                        val endpoint = NetworkClient.getCurrentEndpoint(context)
                        val details = t.localizedMessage?.takeIf { it.isNotBlank() }
                        val emulatorHint = if (isEmulator && !endpoint.startsWith("10.0.2.2")) {
                            "\nДля эмулятора нужен адрес 10.0.2.2"
                        } else {
                            ""
                        }
                        errorMessage = buildString {
                            append("Не удалось подключиться к контроллеру по адресу $endpoint")
                            if (details != null) {
                                append("\n")
                                append(details)
                            } else {
                                append("\n")
                                append(t.extractNetworkMessage("ошибка сети"))
                            }
                            append(emulatorHint)
                        }
                    }
                })
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663)),
            enabled = !isLoading
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
            } else {
                Text("Подключиться")
            }
        }

        Spacer(modifier = Modifier.height(16.dp)) // Отступ между кнопками

        // <-- НОВАЯ КНОПКА "БЕЗ ПОДКЛЮЧЕНИЯ" -->
        OutlinedButton(
            onClick = {
                host = NetworkClient.setHost(context, host)
                onSkipConnection()
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3663)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF2D3663))
        ) {
            Text("Продолжить без подключения к руке")
        }
    }
}
