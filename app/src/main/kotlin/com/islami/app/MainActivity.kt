package com.islami.app

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.islami.app.alarm.NativeAlarmScheduler
import com.islami.app.data.NavRoute
import com.islami.app.data.SpiritSubTab
import com.islami.app.ui.components.IslamicIntroSplash
import com.islami.app.ui.screens.CopyrightScreen
import com.islami.app.ui.screens.GuidanceScreen
import com.islami.app.ui.screens.IslamicCalculatorScreen
import com.islami.app.ui.screens.ProphetStoriesScreen
import com.islami.app.ui.screens.RemindersSettingsScreen
import com.islami.app.ui.screens.SettingsScreen
import com.islami.app.ui.screens.SpiritualityScreen
import com.islami.app.ui.screens.TodayScreen
import com.islami.app.ui.theme.IslamiTheme
import com.islami.app.viewmodel.IslamiViewModel

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val context = LocalContext.current
            val vm: IslamiViewModel = viewModel()
            val appState by vm.appState.collectAsStateWithLifecycle()
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()

            var showSplash by remember { mutableStateOf(true) }
            var lastBackMs by remember { mutableLongStateOf(0L) }
            var pendingAudioKind by remember { mutableStateOf("salawat") }

            val isAr = appState.isAr

            val notificationPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ ->
                NativeAlarmScheduler.ensureAlarmsArmed(context)
            }

            val audioPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                uri ?: return@rememberLauncherForActivityResult
                vm.importCustomAudio(pendingAudioKind, uri) { ok ->
                    if (ok) {
                        Toast.makeText(
                            context,
                            if (isAr) "تم حفظ الصوت المخصص بنجاح" else "Custom audio saved",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            val destRoute = navBackStackEntry?.destination?.route ?: "today"
            val activeNavRoute = remember(destRoute) {
                when {
                    destRoute.startsWith("spirituality") -> NavRoute.SPIRITUALITY
                    destRoute == "calculator" -> NavRoute.CALCULATOR
                    destRoute == "prophets" -> NavRoute.PROPHETS
                    destRoute == "guidance" -> NavRoute.GUIDANCE
                    destRoute == "reminders" -> NavRoute.REMINDERS
                    destRoute == "settings" -> NavRoute.SETTINGS
                    destRoute == "copyright" -> NavRoute.COPYRIGHT
                    else -> NavRoute.TODAY
                }
            }
            val currentSpiritSubTab = remember(navBackStackEntry) {
                val arg = navBackStackEntry?.arguments?.getString("subTab")
                SpiritSubTab.entries.firstOrNull { it.name == arg } ?: SpiritSubTab.PRAYERS
            }
            val canPopNav = navController.previousBackStackEntry != null

            fun navigateTo(route: NavRoute, subTab: SpiritSubTab? = null) {
                val target = when (route) {
                    NavRoute.TODAY -> "today"
                    NavRoute.CALCULATOR -> "calculator"
                    NavRoute.PROPHETS -> "prophets"
                    NavRoute.SPIRITUALITY -> "spirituality/${(subTab ?: currentSpiritSubTab).name}"
                    NavRoute.GUIDANCE -> "guidance"
                    NavRoute.REMINDERS -> "reminders"
                    NavRoute.SETTINGS -> "settings"
                    NavRoute.COPYRIGHT -> "copyright"
                }
                val currentResolved = if (destRoute.startsWith("spirituality")) {
                    "spirituality/${currentSpiritSubTab.name}"
                } else {
                    destRoute
                }
                if (currentResolved == target) return
                navController.navigate(target) {
                    launchSingleTop = true
                }
            }

            BackHandler(enabled = true) {
                if (showSplash) {
                    showSplash = false
                    return@BackHandler
                }
                if (navController.popBackStack()) {
                    return@BackHandler
                }
                val now = System.currentTimeMillis()
                if (now - lastBackMs < 2000L) {
                    moveTaskToBack(true)
                } else {
                    lastBackMs = now
                    Toast.makeText(
                        context,
                        if (isAr) "اضغط رجوع مرة أخرى للخروج" else "Press back again to exit",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides if (isAr) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                IslamiTheme(darkTheme = appState.darkTheme) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Text(
                                            text = if (activeNavRoute == NavRoute.TODAY) {
                                                if (isAr) "إِسْلَامِي" else "Islami"
                                            } else activeNavRoute.label(isAr),
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    navigationIcon = {
                                        if (canPopNav) {
                                            IconButton(onClick = { navController.popBackStack() }) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = if (isAr) "رجوع" else "Back"
                                                )
                                            }
                                        }
                                    },
                                    actions = {
                                        IconButton(onClick = { navigateTo(NavRoute.SETTINGS) }) {
                                            Icon(Icons.Default.Settings, contentDescription = if (isAr) "الإعدادات" else "Settings")
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        titleContentColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            },
                            bottomBar = {
                                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                    val primaryTabs = listOf(
                                        NavRoute.TODAY to Icons.Default.Home,
                                        NavRoute.CALCULATOR to Icons.Default.Calculate,
                                        NavRoute.PROPHETS to Icons.Default.AutoStories,
                                        NavRoute.SPIRITUALITY to Icons.Default.NightsStay
                                    )
                                    primaryTabs.forEach { (route, icon) ->
                                        NavigationBarItem(
                                            selected = activeNavRoute == route,
                                            onClick = { navigateTo(route) },
                                            icon = { Icon(icon, contentDescription = route.label(isAr)) },
                                            label = { Text(route.label(isAr)) }
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            NavHost(
                                navController = navController,
                                startDestination = "today",
                                modifier = Modifier.fillMaxSize().padding(innerPadding)
                            ) {
                                composable("today") {
                                    TodayScreen(
                                        state = appState,
                                        onNavigate = { route, sub -> navigateTo(route, sub) },
                                        onTogglePrayerLog = vm::togglePrayerLog
                                    )
                                }
                                composable("calculator") {
                                    IslamicCalculatorScreen(state = appState)
                                }
                                composable("prophets") {
                                    ProphetStoriesScreen(
                                        state = appState,
                                        onToggleReadProphet = vm::toggleReadProphet
                                    )
                                }
                                composable(
                                    route = "spirituality/{subTab}",
                                    arguments = listOf(navArgument("subTab") { type = NavType.StringType })
                                ) { backEntry ->
                                    val subArg = backEntry.arguments?.getString("subTab")
                                    val subTab = SpiritSubTab.entries.firstOrNull { it.name == subArg } ?: SpiritSubTab.PRAYERS
                                    SpiritualityScreen(
                                        state = appState,
                                        activeTab = subTab,
                                        onSelectTab = { nextSub -> navigateTo(NavRoute.SPIRITUALITY, nextSub) },
                                        onUpdateReminders = vm::updateReminders,
                                        onUpdateLocation = vm::updateLocation,
                                        onTogglePrayerLog = vm::togglePrayerLog,
                                        onIncrementTasbih = vm::incrementTasbih,
                                        onResetTasbih = vm::resetTasbih,
                                        onSelectTasbihPreset = vm::selectTasbihPreset,
                                        onSetTasbihTarget = vm::setTasbihTarget,
                                        onIncrementAdhkar = vm::incrementAdhkar,
                                        onSelectReciter = vm::selectReciter,
                                        onUpdateLastRead = vm::updateLastRead,
                                        onToggleBookmark = vm::toggleBookmark,
                                        onSelectHadithCollection = vm::selectHadithCollection,
                                        onPickCustomAudio = { kind ->
                                            pendingAudioKind = kind
                                            audioPickerLauncher.launch("audio/*")
                                        },
                                        onDeleteCustomAudio = vm::deleteCustomAudio
                                    )
                                }
                                composable("guidance") {
                                    GuidanceScreen()
                                }
                                composable("reminders") {
                                    RemindersSettingsScreen(
                                        state = appState,
                                        onUpdateReminders = vm::updateReminders
                                    )
                                }
                                composable("settings") {
                                    SettingsScreen(
                                        state = appState,
                                        onToggleTheme = vm::toggleTheme,
                                        onToggleLanguage = vm::toggleLanguage,
                                        onResetData = {
                                            vm.resetAllData {
                                                Toast.makeText(
                                                    context,
                                                    if (isAr) "تمت إعادة ضبط البيانات" else "Data reset",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        onNavigate = { route -> navigateTo(route) }
                                    )
                                }
                                composable("copyright") {
                                    CopyrightScreen()
                                }
                            }
                        }

                        IslamicIntroSplash(visible = showSplash, onDismiss = { showSplash = false })
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            NativeAlarmScheduler.ensureAlarmsArmed(this)
        } catch (_: Exception) {}
    }
}
