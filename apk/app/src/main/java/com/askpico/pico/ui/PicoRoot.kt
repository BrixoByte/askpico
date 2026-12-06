package com.askpico.pico.ui

import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.askpico.pico.data.MockRepository
import com.askpico.pico.di.AppContainer
import com.askpico.pico.ui.designsystem.FloatingBottomBar
import com.askpico.pico.ui.designsystem.defaultTabs
import com.askpico.pico.ui.screens.AccountScreen
import com.askpico.pico.ui.screens.AuthScreen
import com.askpico.pico.ui.screens.ChatScreen
import com.askpico.pico.ui.screens.ChatSearchPopup
import com.askpico.pico.ui.screens.HelpSheet
import com.askpico.pico.ui.screens.HomeScreen
import com.askpico.pico.ui.screens.MemorySheet
import com.askpico.pico.ui.screens.OnboardingScreen
import com.askpico.pico.ui.screens.ProfileScreen
import com.askpico.pico.ui.screens.SplashScreen
import com.askpico.pico.ui.designsystem.PicoColors

object Route {
    const val SPLASH = "splash"
    const val AUTH = "auth"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val CHAT = "chat"
    const val PROFILE = "profile"
    const val ACCOUNT = "account"
}

private val tabRoutes = listOf(Route.HOME, Route.CHAT, Route.PROFILE)

/**
 * Root gate: Auth until signed in or guest, then Onboarding once, then the three tabs.
 * Chat search is rendered here so the animated blur can cover both the NavHost and floating navbar.
 */
@Composable
fun PicoRoot() {
    val splashViewModel: SplashViewModel = viewModel()
    val splashDestination by splashViewModel.startDestination.collectAsState()
    val session by MockRepository.session.collectAsState()
    val conversations by MockRepository.conversations.collectAsState()
    val nav = rememberNavController()
    var openChatId by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var memorySheetOpen by remember { mutableStateOf(false) }
    var helpSheetOpen by remember { mutableStateOf(false) }
    var initialSplashActive by remember { mutableStateOf(true) }

    val target = when {
        !session.isSignedIn && !session.isGuest -> Route.AUTH
        !session.onboardingDone -> Route.ONBOARDING
        else -> Route.HOME
    }
    val showTabs = target == Route.HOME

    // Conversation sync starts only after an authenticated session exists. Starting it during
    // splash can consume the rotating refresh token before silent restore finishes.
    LaunchedEffect(session.isSignedIn) {
        if (session.isSignedIn) AppContainer.instance.chatRepository.refresh()
    }

    LaunchedEffect(target) {
        val currentRoute = nav.currentDestination?.route
        if (!initialSplashActive && currentRoute != Route.SPLASH && currentRoute != target) {
            nav.navigate(target) { popUpTo(nav.graph.id) { inclusive = true } }
        }
    }

    val current by nav.currentBackStackEntryAsState()
    val route = current?.destination?.route
    val tabIndex = tabRoutes.indexOf(route).coerceAtLeast(0)
    val blurRadius by animateDpAsState(targetValue = if (searchOpen) 28.dp else 0.dp, label = "searchBlur")
    val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Surface(modifier = Modifier.fillMaxSize(), color = PicoColors.current.Background) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .then(if (blurSupported) Modifier.blur(blurRadius) else Modifier),
            ) {
                NavHost(navController = nav, startDestination = Route.SPLASH, modifier = Modifier.fillMaxSize()) {
                    composable(Route.SPLASH) {
                        SplashScreen(
                            startDestination = splashDestination,
                            onFinished = { destination ->
                                initialSplashActive = false
                                nav.navigate(destination) {
                                    popUpTo(Route.SPLASH) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(Route.AUTH) { AuthScreen() }
                    composable(Route.ONBOARDING) { OnboardingScreen() }
                    composable(Route.HOME) {
                        HomeScreen(
                            onProfileClick = {
                                nav.navigate(Route.PROFILE) { launchSingleTop = true }
                            },
                        )
                    }
                    composable(Route.CHAT) {
                        ChatScreen(
                            openId = openChatId,
                            onOpenIdChange = { openChatId = it },
                            onSearchClick = { searchOpen = true },
                            searchOpen = searchOpen,
                        )
                    }
                    composable(Route.PROFILE) {
                        ProfileScreen(
                            onAccountClick = { nav.navigate(Route.ACCOUNT) },
                            onHelpClick = { helpSheetOpen = true },
                            onMemoryClick = { memorySheetOpen = true },
                        )
                    }
                    composable(Route.ACCOUNT) {
                        AccountScreen(
                            onBack = { nav.popBackStack() },
                            onReplaySplash = {
                                nav.navigate(Route.SPLASH) {
                                    popUpTo(nav.graph.id) { inclusive = true }
                                }
                            },
                        )
                    }
                }
                if (showTabs && !searchOpen && route in tabRoutes && !(route == Route.CHAT && openChatId != null)) {
                    FloatingBottomBar(
                        tabs = defaultTabs(chatBadge = conversations.count { it.unread }),
                        selectedIndex = tabIndex,
                        onSelect = { index ->
                            nav.navigate(tabRoutes[index]) {
                                popUpTo(nav.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            if (searchOpen) {
                ChatSearchPopup(
                    conversations = conversations,
                    solidScrim = !blurSupported,
                    onClose = { searchOpen = false },
                    onOpen = {
                        searchOpen = false
                        openChatId = it.id
                    },
                )
            }
            if (memorySheetOpen) MemorySheet(onDismiss = { memorySheetOpen = false })
            if (helpSheetOpen) HelpSheet(onDismiss = { helpSheetOpen = false })
        }
    }
}
