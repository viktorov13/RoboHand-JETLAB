package com.example.robotarm

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.navigation
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path

import com.example.robotarm.data.SessionManager
import com.example.robotarm.ui.theme.components.MyBottomBar
import com.example.robotarm.ui.theme.screens.*
import kotlinx.coroutines.delay
import androidx.core.content.edit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

// --- 1. МЕНЕДЖЕР УВЕДОМЛЕНИЙ ---
object TooltipManager {
    private const val PREFS_NAME = "app_tooltips"
    private const val KEY_TIP = "show_connection_tip"

    fun shouldShow(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_TIP, true)
    }

    fun disable(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(
                KEY_TIP,
                false
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val navController = rememberNavController()
            val context = LocalContext.current
            val startRoute = if (SessionManager.isLoggedIn(context)) "presets" else "welcome"

            var isConnected by remember { mutableStateOf(false) }
            var suppressConnectedControlRender by rememberSaveable { mutableStateOf(false) }

            // --- СТЕЙТ ТУЛТИПА ---
            var showTooltip by remember { mutableStateOf(false) }

            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            val isControlContentVisible = currentRoute == "control" && isConnected && !suppressConnectedControlRender

            val showBottomBar = currentRoute in listOf("presets", "profile_main", "history", "support", "settings") ||
                    isControlContentVisible

            LaunchedEffect(currentRoute) {
                if (currentRoute != "control") {
                    suppressConnectedControlRender = false
                }
            }

            // Оборачиваем весь экран в Box, чтобы тултип мог рисоваться поверх всего
            Box(modifier = Modifier.fillMaxSize()) {

                Scaffold(
                    containerColor = Color(0xFFF2F5F8),
                    bottomBar = {
                        if (showBottomBar) {
                            MyBottomBar(navController)
                        }
                    }
                ) { padding ->

                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                        modifier = Modifier.padding(padding)
                    ) {
                        composable("welcome") { WelcomeScreen(onNavigateToLogin = { navController.navigate("login") }) }

                        composable("login") {
                            LoginScreen(
                                onLoginSuccess = { navController.navigate("presets") { popUpTo("welcome") { inclusive = true } } },
                                onNavigateToRegister = { navController.navigate("register") },
                                onNavigateToForgot = { navController.navigate("forgot_password") }
                            )
                        }

                        composable("forgot_password") { ForgotPasswordScreen(onNavigateBack = { navController.popBackStack() }) }

                        composable("register") {
                            RegisterScreen(
                                onRegisterSuccess = { navController.navigate("presets") { popUpTo("welcome") { inclusive = true } } },
                                onNavigateToLogin = { navController.popBackStack() }
                            )
                        }

                        composable("control") {
                            if (isConnected && !suppressConnectedControlRender) {
                                ControlScreen()
                            } else {
                                ConnectionScreen(
                                    onConnectSuccess = {
                                        suppressConnectedControlRender = true
                                        isConnected = true
                                        navController.navigate("presets") {
                                            popUpTo("control") { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    onSkipConnection = {
                                        // 2. Логика показа тултипа при нажатии
                                        if (TooltipManager.shouldShow(context)) {
                                            showTooltip = true
                                        }
                                        navController.navigate("presets") {
                                            popUpTo("control") { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }

                        composable("presets") {
                            PresetsScreen(
                                isConnected = isConnected,
                                onNavigateToControl = {
                                    suppressConnectedControlRender = false
                                    navController.navigate("control") {
                                        popUpTo("presets") { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        navigation(startDestination = "profile_main", route = "profile") {
                            // Внутри NavHost:
                            composable("profile_main") {
                                ProfileScreen(
                                    onNavigateToHistory = { navController.navigate("history") },
                                    onNavigateToSupport = { navController.navigate("support") },
                                    onNavigateToSettings = { navController.navigate("settings") },
                                    onLogoutSuccess = {
                                        isConnected = false
                                        suppressConnectedControlRender = false
                                        // Перекидываем на экран Welcome и убиваем всю историю назад,
                                        // чтобы нельзя было кнопкой "Назад" вернуться в профиль
                                        navController.navigate("welcome") {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable("history") {
                                HistoryScreen(
                                    onBack = { navController.popBackStack() },
                                    onNavigateToControl = {
                                        navController.navigate("control") {
                                            popUpTo("history") { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable("support") { SupportScreen(onBack = { navController.popBackStack() }) }
                            composable("settings") {
                                SettingsScreen(
                                    onBack = { navController.popBackStack() },
                                    onNavigateToForgotPassword = { navController.navigate("forgot_password") }
                                )
                            }
                        }
                    }
                }

// --- 3. ОТРИСОВКА САМОГО ТУЛТИПА ---

                // Таймер живет независимо: если тултип показан, ждем 4 секунды и гасим флаг
                if (showTooltip) {
                    LaunchedEffect(Unit) {
                        delay(4000)
                        showTooltip = false
                    }
                }

                // AnimatedVisibility сама плавно покажет и плавно скроет контент
                AnimatedVisibility(
                    visible = showTooltip && showBottomBar,
                    enter = fadeIn(animationSpec = tween(300)), // Плавное появление за 0.3 сек
                    exit = fadeOut(animationSpec = tween(500)), // Плавное затухание за 0.5 сек
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, bottom = 90.dp)
                ) {
                    ConnectionTooltip(
                        onDismiss = { dontShowAgain ->
                            if (dontShowAgain) TooltipManager.disable(context)
                            // Как только мы ставим false, AnimatedVisibility запускает fadeOut
                            showTooltip = false
                        }
                    )
                }
            }
        }
    }
}

// --- 4. UI КОМПОНЕНТ ТУЛТИПА (ОБНОВЛЕННЫЙ) ---
@Composable
fun ConnectionTooltip(
    modifier: Modifier = Modifier,
    onDismiss: (Boolean) -> Unit
) {
    var dontShowAgain by remember { mutableStateOf(false) }
    // Наш фирменный светло-голубой цвет
    val tooltipColor = Color(0xFFDDE6F8)
    // Темно-синий для контента на светлом фоне
    val contentColor = Color(0xFF2D3663)

    Column(
        modifier = modifier
            // Немного сдвигаем всю конструкцию, чтобы хвостик попал точно над иконкой
            .padding(start = 12.dp)
            .width(260.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss(dontShowAgain) },
        horizontalAlignment = Alignment.Start // Хвостик будет слева
    ) {
        // 1. ОСНОВНОЕ ТЕЛО (Карточка)
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = tooltipColor),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Вернуться к подключению можно тут",
                    color = contentColor, // Текст теперь темный
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { dontShowAgain = !dontShowAgain }
                ) {
                    // Чекбокс адаптированный под светлый фон
                    Checkbox(
                        checked = dontShowAgain,
                        onCheckedChange = { dontShowAgain = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = contentColor, // Темная заливка при выборе
                            checkmarkColor = Color.White, // Белая галочка
                            uncheckedColor = contentColor.copy(alpha = 0.5f) // Полупрозрачная темная рамка
                        ),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Больше не показывать", color = contentColor.copy(alpha = 0.8f), fontSize = 13.sp)
                }
            }
        }

        // 2. ХВОСТИК (Треугольник снизу)
        // Рисуем его с помощью Canvas
        Canvas(
            modifier = Modifier
                .padding(start = 20.dp) // Отступ слева
                .offset(y = (-2).dp)    // Небольшое наложение вверх
                .size(width = 24.dp, height = 14.dp)
        ) {
            // Запоминаем размеры Canvas до входа в блок Path
            val w = size.width
            val h = size.height

            val path = Path().apply {
                moveTo(0f, 0f)         // Левый верхний угол
                lineTo(w / 2, h)       // Нижнее острие (по центру ширины, самый низ)
                lineTo(w, 0f)          // Правый верхний угол
                close()                // Замыкаем контур
            }

            drawPath(path = path, color = tooltipColor)
        }
    }
}
