package com.example.robotarm.ui.theme.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.robotarm.data.EndpointConfig

@Composable
fun ServerHostSection(
    host: String,
    onHostChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = host,
        onValueChange = onHostChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text("IP адрес") },
        placeholder = { Text(EndpointConfig.defaultHost()) },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF2D3663),
            unfocusedBorderColor = Color(0xFF8E95B0),
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White
        )
    )
}
