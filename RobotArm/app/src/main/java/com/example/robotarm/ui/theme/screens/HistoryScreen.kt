package com.example.robotarm.ui.theme.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.robotarm.data.HistoryRecord
import com.example.robotarm.data.LocalRobotStateStore
import com.example.robotarm.model.SavedPreset
import com.example.robotarm.ui.theme.components.GearBackground
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onNavigateToControl: () -> Unit
) {
    val context = LocalContext.current
    val history by LocalRobotStateStore.history.collectAsState()
    var showDateFilter by remember { mutableStateOf(false) }
    var dateRange by remember { mutableStateOf<Pair<Long?, Long?>>(null to null) }
    var selectedHistoryId by remember { mutableStateOf<String?>(null) }
    var currentPage by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }

    val itemsPerPage = 6

    LaunchedEffect(context) {
        LocalRobotStateStore.ensureLoaded(context)
    }

    val filteredHistory = remember(dateRange, history) {
        history.filter { item ->
            val start = dateRange.first
            val end = dateRange.second
            if (start != null && end != null) {
                item.date in start..end
            } else {
                true
            }
        }
    }
    val pages = remember(filteredHistory) { filteredHistory.chunked(itemsPerPage) }
    val safeCurrentPage = currentPage.coerceIn(0, maxOf(0, pages.lastIndex))
    val currentItems = if (pages.isNotEmpty()) pages[safeCurrentPage] else emptyList()
    val selectedItem = remember(filteredHistory, history, selectedHistoryId) {
        (filteredHistory + history).firstOrNull { it.id == selectedHistoryId }
    }
    val previewSignals = remember(selectedItem) {
        selectedItem?.servoSignals ?: emptyMap()
    }

    if (showDateFilter) {
        ModalBottomSheet(onDismissRequest = { showDateFilter = false }) {
            DateRangePickerContent(
                onClose = { showDateFilter = false },
                onSave = { start, end ->
                    dateRange = start to end
                    currentPage = 0
                    showDateFilter = false
                }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF2F5F8))) {
        GearBackground(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(800.dp)
                .offset(x = 50.dp, y = 250.dp)
                .alpha(0.5f)
        )

        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color(0xFF2D3663))
                }
                Text(
                    "История позиций",
                    style = com.example.robotarm.ui.theme.ScreenTitleTextStyle,
                    color = Color(0xFF2D3663),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDateFilter = true },
                colors = CardDefaults.cardColors(containerColor = Color(0xFFDDE6F8)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dateText = if (dateRange.first != null && dateRange.second != null) {
                        val fmt = SimpleDateFormat("dd MMM", Locale.forLanguageTag("ru"))
                        "${fmt.format(Date(dateRange.first!!))} - ${fmt.format(Date(dateRange.second!!))}"
                    } else {
                        "Выберите период"
                    }
                    Text(dateText, color = Color.Black, fontWeight = FontWeight.Medium)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (dateRange.first != null) {
                            IconButton(
                                onClick = {
                                    dateRange = null to null
                                    currentPage = 0
                                    selectedHistoryId = null
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, null, tint = Color.Gray)
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                        }

                        Icon(Icons.Default.CalendarMonth, null, tint = Color(0xFF2D3663))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (currentItems.isEmpty()) {
                Box(modifier = Modifier.weight(0.45f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Ничего не найдено", color = Color.Gray)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(0.45f)
                ) {
                    items(currentItems) { item ->
                        HistoryCard(
                            item = item,
                            isSelected = selectedHistoryId == item.id,
                            onClick = {
                                selectedHistoryId = if (selectedHistoryId == item.id) null else item.id
                            }
                        )
                    }
                }
            }

            if (pages.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (safeCurrentPage > 0) {
                        IconButton(
                            onClick = {
                                currentPage = safeCurrentPage - 1
                                selectedHistoryId = null
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = Color(0xFF2D3663))
                        }
                    } else {
                        Spacer(modifier = Modifier.size(32.dp))
                    }

                    Text(
                        text = "${safeCurrentPage + 1} / ${pages.size}",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2D3663),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    if (safeCurrentPage < pages.lastIndex) {
                        IconButton(
                            onClick = {
                                currentPage = safeCurrentPage + 1
                                selectedHistoryId = null
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color(0xFF2D3663))
                        }
                    } else {
                        Spacer(modifier = Modifier.size(32.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.35f),
                contentAlignment = Alignment.Center
            ) {
                RobotPreviewPanel(
                    draftState = emptyMap(),
                    servoSignals = previewSignals,
                    poseStyle = HandPreviewPoseStyle.Live,
                    detailLevel = HandPreviewDetail.Minimal,
                    modifier = Modifier.fillMaxSize(),
                    emptyText = "Выберите запись из истории,\nчтобы открыть её предпросмотр"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        selectedItem?.let { item ->
                            ControlDraftTransfer.setPendingServoSignals(item.servoSignals)
                            onNavigateToControl()
                        }
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                    enabled = selectedItem != null,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663))
                ) {
                    Text("В панель", fontSize = 14.sp, textAlign = TextAlign.Center)
                }

                Button(
                    onClick = {
                        selectedItem?.let { item ->
                            LocalRobotStateStore.upsertCustomPreset(
                                context,
                                SavedPreset(
                                    id = UUID.randomUUID().toString(),
                                    name = "${item.name} (из истории)",
                                    servoSignals = item.servoSignals
                                )
                            )
                            notice = "Позиция добавлена в сохранённые"
                        }
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                    enabled = selectedItem != null,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3663))
                ) {
                    Text("Сохранить позу", fontSize = 14.sp, textAlign = TextAlign.Center)
                }
            }

            notice?.let { currentNotice ->
                Text(
                    text = currentNotice,
                    color = Color(0xFF1B7F4A),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
fun HistoryCard(
    item: HistoryRecord,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(item.date))

    Card(
        modifier = Modifier
            .height(80.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFFDCE1FF) else Color.White
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(if (isSelected) 4.dp else 1.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .padding(end = 32.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column {
                    Text(
                        item.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF2D3663),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(dateStr, color = Color.Gray, fontSize = 12.sp)
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(18.dp)
                    .border(2.dp, if (isSelected) Color(0xFF2D3663) else Color.Gray, RoundedCornerShape(999.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color(0xFF2D3663), RoundedCornerShape(999.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangePickerContent(onClose: () -> Unit, onSave: (Long?, Long?) -> Unit) {
    val state = androidx.compose.material3.rememberDateRangePickerState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, null) }
            TextButton(onClick = {
                onSave(state.selectedStartDateMillis, state.selectedEndDateMillis)
            }) {
                Text("Сохранить", fontWeight = FontWeight.Bold)
            }
        }

        DateRangePicker(
            state = state,
            modifier = Modifier.weight(1f),
            showModeToggle = false,
            title = {
                Text(
                    text = "Выберите период",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    color = Color.Gray,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            },
            headline = {
                val fmt = SimpleDateFormat("dd MMM", Locale.forLanguageTag("ru-RU"))
                val start = state.selectedStartDateMillis?.let { fmt.format(Date(it)) } ?: "Начало"
                val end = state.selectedEndDateMillis?.let { fmt.format(Date(it)) } ?: "Конец"

                Text(
                    text = "$start — $end",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 8.dp),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2D3663),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            },
            colors = DatePickerDefaults.colors(
                containerColor = Color.Transparent
            )
        )
    }
}
