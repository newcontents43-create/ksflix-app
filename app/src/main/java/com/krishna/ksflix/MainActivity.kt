package com.krishna.ksflix

import com.krishna.ksflix.ui.theme.liquidGlass
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.krishna.ksflix.di.AppContainer
import com.krishna.ksflix.ui.components.AnimatedNoticeIcon
import com.krishna.ksflix.ui.components.AnimatedUpdateIcon
import com.krishna.ksflix.ui.components.WeatherBackgroundOverlay
import com.krishna.ksflix.ui.components.WeatherEffect
import com.krishna.ksflix.ui.screens.DetailScreen
import com.krishna.ksflix.ui.screens.HomeScreen
import com.krishna.ksflix.ui.screens.LibraryScreen
import com.krishna.ksflix.ui.screens.SearchScreen
import com.krishna.ksflix.ui.screens.SectionGridScreen
import com.krishna.ksflix.ui.screens.SettingsScreen
import com.krishna.ksflix.ui.theme.KSFlixTheme
import com.krishna.ksflix.ui.theme.UkBlack
import com.krishna.ksflix.ui.theme.UkBorder
import com.krishna.ksflix.ui.theme.UkRed
import com.krishna.ksflix.ui.theme.UkSurface
import com.krishna.ksflix.ui.theme.UkTextPrimary
import com.krishna.ksflix.ui.theme.UkTextSecondary
import com.krishna.ksflix.updater.NoticeInfo
import com.krishna.ksflix.updater.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class BottomNavDest(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val BOTTOM_DESTS = listOf(
    BottomNavDest("home", "Home", Icons.Rounded.Home),
    BottomNavDest("search", "Search", Icons.Rounded.Search),
    BottomNavDest("library", "Library", Icons.Rounded.Bookmark),
    BottomNavDest("settings", "Settings", Icons.Rounded.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Request highest supported refresh rate (90Hz / 120Hz) for ultra-smooth scrolling
        runCatching {
            val disp = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                this.display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val bestMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.refreshRate > 61f) {
                val lp = window.attributes
                lp.preferredDisplayModeId = bestMode.modeId
                window.attributes = lp
            }
        }
        val container = (application as KSFlixApp).container
        setContent {
            KSFlixTheme {
                KSFlixRootApp(container)
            }
        }
    }
}

@Composable
private fun KSFlixRootApp(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route.orEmpty()
    val showBottomBar = BOTTOM_DESTS.any { it.route == currentRoute }

    var showIntro by remember { mutableStateOf(true) }
    var weatherModeId by remember { mutableIntStateOf(container.configManager.weatherMode) }
    val activeWeather = WeatherEffect.fromId(weatherModeId)
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var activeNotice by remember { mutableStateOf<NoticeInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableIntStateOf(0) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        // Check for OTA update & remote announcement immediately on launch
        delay(800L)
        container.appUpdater.checkForUpdate().onSuccess { info ->
            if (info.isUpdateAvailable) {
                pendingUpdate = info
            } else {
                val n = info.notice
                if (n != null && n.message.isNotBlank() && n.id != container.configManager.dismissedNoticeId) {
                    activeNotice = n
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && pendingUpdate == null && !isDownloadingUpdate) {
                scope.launch {
                    container.appUpdater.checkForUpdate().onSuccess { info ->
                        if (info.isUpdateAvailable) {
                            pendingUpdate = info
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize().background(UkBlack)) {
        Scaffold(
            containerColor = UkBlack,
            bottomBar = {
                if (showBottomBar) {
                    WebsiteStyleBottomBar(
                        currentRoute = currentRoute,
                        onSelect = { route ->
                            if (route != currentRoute) {
                                navController.navigate(route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(UkBlack)
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = "home",
                    enterTransition = { fadeIn(animationSpec = tween(190, easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) + scaleIn(initialScale = 0.98f, animationSpec = tween(190, easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) },
                    exitTransition = { fadeOut(animationSpec = tween(170)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.98f, animationSpec = tween(200)) },
                    popExitTransition = { fadeOut(animationSpec = tween(170)) + scaleOut(targetScale = 0.97f, animationSpec = tween(170)) }
                ) {
                    composable("home") {
                        HomeScreen(
                            repo = container.repository,
                            cache = container.catalogCache,
                            onOpenDetail = { sid -> navController.navigate("detail/$sid") },
                            onOpenSearch = {
                                navController.navigate("search") {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenSection = { key -> navController.navigate("section/$key") },
                            weatherEffect = activeWeather,
                            onToggleWeather = {
                                val nextId = (weatherModeId + 1) % WeatherEffect.entries.size
                                weatherModeId = nextId
                                container.configManager.weatherMode = nextId
                                val nextEff = WeatherEffect.fromId(nextId)
                                Toast.makeText(context, "Weather: ${nextEff.label}", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    composable("search") {
                        SearchScreen(
                            repo = container.repository,
                            onOpenDetail = { sid -> navController.navigate("detail/$sid") }
                        )
                    }
                    composable("library") {
                        LibraryScreen(
                            db = container.databaseHelper,
                            downloadManager = container.downloadManager,
                            onOpenDetail = { sid -> navController.navigate("detail/$sid") }
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            config = container.configManager,
                            cache = container.catalogCache,
                            db = container.databaseHelper,
                            updater = container.appUpdater
                        )
                    }
                    composable(
                        route = "section/{sectionKey}",
                        arguments = listOf(navArgument("sectionKey") { type = NavType.StringType }),
                        enterTransition = {
                            slideInHorizontally(initialOffsetX = { it / 6 }, animationSpec = tween(220)) +
                                fadeIn(animationSpec = tween(200))
                        },
                        popExitTransition = {
                            slideOutHorizontally(targetOffsetX = { it / 6 }, animationSpec = tween(200)) +
                                fadeOut(animationSpec = tween(180))
                        }
                    ) { entry ->
                        val key = entry.arguments?.getString("sectionKey").orEmpty()
                        SectionGridScreen(
                            sectionKey = key,
                            cache = container.catalogCache,
                            onBack = { navController.popBackStack() },
                            onOpenDetail = { sid -> navController.navigate("detail/$sid") }
                        )
                    }
                    composable(
                        route = "detail/{subjectId}",
                        arguments = listOf(navArgument("subjectId") { type = NavType.StringType }),
                        enterTransition = {
                            slideInHorizontally(initialOffsetX = { it / 6 }, animationSpec = tween(220)) +
                                fadeIn(animationSpec = tween(200))
                        },
                        popExitTransition = {
                            slideOutHorizontally(targetOffsetX = { it / 6 }, animationSpec = tween(200)) +
                                fadeOut(animationSpec = tween(180))
                        }
                    ) { entry ->
                        val sid = entry.arguments?.getString("subjectId").orEmpty()
                        DetailScreen(
                            subjectId = sid,
                            repo = container.repository,
                            cache = container.catalogCache,
                            downloadManager = container.downloadManager,
                            onBack = { navController.popBackStack() },
                            onOpenDetail = { nextSid -> navController.navigate("detail/$nextSid") }
                        )
                    }
                }
            }
        }

        // Global non-blocking Website Weather Particle & Ambient Glow Overlay
        WeatherBackgroundOverlay(effect = activeWeather)

        // Startup OTA Update Dialog
        pendingUpdate?.let { info ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp)
                        .liquidGlass(radius = 24.dp, elevated = true, accentRed = true)
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedUpdateIcon(modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("New Update Available", color = UkTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black)
                            Text("Version v${info.versionName}", color = UkRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(info.changelog, color = UkTextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    if (isDownloadingUpdate) {
                        Text("Downloading update... $updateProgress%", color = UkTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (updateProgress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            color = UkRed,
                            trackColor = Color(0xFF262626)
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { pendingUpdate = null },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F1F1F)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Later", color = Color.White) }
                            Button(
                                onClick = {
                                    isDownloadingUpdate = true
                                    updateProgress = 0
                                    scope.launch {
                                        container.appUpdater.downloadUpdateApk(info.apkUrl) { pct ->
                                            updateProgress = pct
                                        }.onSuccess { file ->
                                            isDownloadingUpdate = false
                                            pendingUpdate = null
                                            container.appUpdater.installApk(file)
                                        }.onFailure { e ->
                                            isDownloadingUpdate = false
                                            Toast.makeText(context, "Update failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = UkRed),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Update Now", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }

        // Remote Notice Popup (when no update dialog is active)
        if (pendingUpdate == null) {
            activeNotice?.let { notice ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xBB000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 26.dp)
                            .liquidGlass(radius = 24.dp, elevated = true)
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedNoticeIcon(modifier = Modifier.size(26.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(notice.title, color = UkTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(notice.message, color = UkTextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    container.configManager.dismissedNoticeId = notice.id
                                    activeNotice = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F1F1F)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Dismiss", color = Color.White) }
                            if (notice.url.startsWith("http")) {
                                Button(
                                    onClick = {
                                        container.configManager.dismissedNoticeId = notice.id
                                        activeNotice = null
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.url)))
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = UkRed),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text(notice.buttonText.ifBlank { "Open" }, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showIntro,
            exit = fadeOut(animationSpec = tween(280))
        ) {
            NetflixStyleIntroOverlay(onFinished = { showIntro = false })
        }
    }
}

@Composable
private fun WebsiteStyleBottomBar(
    currentRoute: String,
    onSelect: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000), UkBlack)))
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xCC22252E), Color(0xE0111318), Color(0xF0090A0D))))
                .border(1.dp, Brush.verticalGradient(listOf(Color(0x52FFFFFF), Color(0x1CFFFFFF), Color(0x0AFFFFFF))), RoundedCornerShape(26.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BOTTOM_DESTS.forEach { dest ->
                val selected = currentRoute == dest.route
                val bgColor by animateColorAsState(
                    targetValue = if (selected) UkRed else Color.Transparent,
                    animationSpec = tween(220),
                    label = "navBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) Color.White else UkTextSecondary,
                    animationSpec = tween(220),
                    label = "navText"
                )
                val interaction = remember { MutableInteractionSource() }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(bgColor)
                        .border(1.dp, if (selected) Color(0x52FFFFFF) else Color.Transparent, RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onSelect(dest.route) }
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "navIconScale"
                    )
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        tint = contentColor,
                        modifier = Modifier.size(21.dp).scale(iconScale)
                    )
                    AnimatedVisibility(
                        visible = selected,
                        enter = expandHorizontally(animationSpec = tween(200)) + fadeIn(animationSpec = tween(180)),
                        exit = shrinkHorizontally(animationSpec = tween(160)) + fadeOut(animationSpec = tween(140))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = dest.label,
                                color = contentColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetflixStyleIntroOverlay(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.86f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
        scale.animateTo(1.04f, animationSpec = tween(480, easing = FastOutSlowInEasing))
        delay(120L)
        onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UkBlack),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .scale(scale.value)
                .alpha(alpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "KS",
                color = UkRed,
                fontSize = 52.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                lineHeight = 48.sp
            )
            Text(
                text = "flix",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 5.sp,
                lineHeight = 20.sp
            )
        }
    }
}
