package com.whitelabel.core.shell

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import com.whitelabel.core.ads.AdBanner
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import com.whitelabel.core.designsystem.motion.LocalNavIsPop
import com.whitelabel.core.designsystem.motion.LocalSharedTransitionScope
import com.whitelabel.core.designsystem.theme.AppTheme
import com.whitelabel.core.designsystem.theme.BottomBarStyle
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.graphics.Color
import com.whitelabel.core.designsystem.theme.BottomBarItemStyle
import com.whitelabel.core.designsystem.theme.SurfaceStyle
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.core.net.toUri
import kotlinx.serialization.Serializable
import com.whitelabel.core.designsystem.component.EmptyState
import com.whitelabel.core.shell.diagnostics.DiagnosticsRoute
import com.whitelabel.core.shell.diagnostics.diagnosticsScreen

internal const val BOTTOM_BAR_TAG = "ShellBottomBar"

/** Root of the sign-in graph when the app has a gate (`auth()`). */
@Serializable
internal data object AuthGraph

/** Root of the app's tabs when the app has a gate. */
@Serializable
internal data object MainGraph

/**
 * The app's root navigation, with a bottom bar when two or more tabs are visible.
 *
 * Without a gate, every entry's graph is registered and the app starts at the resolved start tab.
 * With a gate, the host holds two graphs: [AuthGraph] (the gate entry's routes) and [MainGraph]
 * (everything else). [signedIn] selects one, and a change replaces the whole back stack.
 *
 * [deepLink] is an incoming link the activity took out of its intent (so Navigation never opens it
 * on its own). It is opened, held until sign-in, or dropped per [deepLinkAction], and reported
 * through [onDeepLinkConsumed] once it is no longer pending.
 *
 * [diagnostics] registers the diagnostics screen ([DiagnosticsRoute]) with the app's tabs, for
 * DEVELOPMENT builds.
 *
 * A placement declared with `underTab` (`ads { placement("home", underTab = HomeRoute) }`) is drawn
 * between that tab's root screen and the bottom bar, only while the root screen is showing.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ShellNavHost(
    definition: AppDefinition,
    visibleTabs: List<Tab>,
    deepLinkScheme: String,
    modifier: Modifier = Modifier,
    signedIn: Boolean = true,
    deepLink: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
    diagnostics: Boolean = false,
    onScreenView: (String) -> Unit = {},
) {
    val gate = definition.gateEntry
    val showMain = gate == null || signedIn
    val startTab = definition.resolveStartTab(visibleTabs)
    if (startTab == null && showMain) {
        EmptyState(
            title = stringResource(R.string.shell_no_features_title),
            message = stringResource(R.string.shell_no_features_message),
            modifier = modifier.fillMaxSize(),
        )
        return
    }
    // A feature switched off by its flag registers no routes, so nothing (a deep link included) can open it.
    val enabled = definition.entries.filter { it.flagKey == null || it.tab == null || it.tab in visibleTabs }
    val uriHandler = LocalUriHandler.current
    val navigator = remember(navController, uriHandler, visibleTabs) {
        object : AppNavigator {
            override fun toTab(route: Any) = navController.navigateToTab(route)
            override fun toTabRoot(route: Any) = navController.navigateToTabRoot(route, visibleTabs)
            override fun canOpenTab(route: Any) = visibleTabs.any { it.route == route }
            override fun navigate(route: Any) = navController.navigate(route)
            override fun back() {
                navController.popBackStack()
            }
            override fun openUrl(url: String) = uriHandler.openUri(url)
        }
    }
    val scope = remember(navigator, deepLinkScheme) { FeatureScope(navigator, deepLinkScheme) }
    val currentOnScreenView by rememberUpdatedState(onScreenView)
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            destination.route?.let { currentOnScreenView(screenName(it)) }
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    val currentOnDeepLinkConsumed by rememberUpdatedState(onDeepLinkConsumed)
    Scaffold(
        modifier = modifier,
        bottomBar = {
            if (showMain) {
                val withBar = visibleTabs.size >= 2
                Column {
                    TabBanner(definition, navController, withBar)
                    if (withBar) BottomBar(visibleTabs, navController)
                }
            }
        },
    ) { innerPadding ->
        val hostModifier = Modifier
            .padding(innerPadding)
            // Consume what the shell padded for, so feature scaffolds don't pad for the system bars again.
            .consumeWindowInsets(innerPadding)
        val motion = AppTheme.style.motion
        val transitions = remember(motion, visibleTabs) {
            ShellTransitions(motion, visibleTabs.mapNotNull { it.route::class.qualifiedName }.toSet())
        }
        // Shared elements between destinations: features use Modifier.sharedElementTransition(key).
        val isPopReader = remember(transitions) { { transitions.isPop } }
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this, LocalNavIsPop provides isPopReader) {
                if (gate == null) {
                    NavHost(
                        navController = navController,
                        startDestination = checkNotNull(startTab).route,
                        modifier = hostModifier,
                        enterTransition = transitions.enter,
                        exitTransition = transitions.exit,
                        popEnterTransition = transitions.popEnter,
                        popExitTransition = transitions.exit,
                    ) {
                        enabled.forEach { entry -> entry.routes(this, scope) }
                        if (diagnostics) diagnosticsScreen(onBack = navigator::back)
                    }
                } else {
                    NavHost(
                        navController = navController,
                        startDestination = if (signedIn) MainGraph else AuthGraph,
                        modifier = hostModifier,
                        enterTransition = transitions.enter,
                        exitTransition = transitions.exit,
                        popEnterTransition = transitions.popEnter,
                        popExitTransition = transitions.exit,
                    ) {
                        navigation<AuthGraph>(startDestination = checkNotNull(gate.gate).startRoute) { gate.routes(this, scope) }
                        if (startTab != null) {
                            navigation<MainGraph>(startDestination = startTab.route) {
                                enabled.filter { it !== gate }.forEach { entry -> entry.routes(this, scope) }
                                if (diagnostics) diagnosticsScreen(onBack = navigator::back)
                            }
                        }
                    }
                }
            }
        }
        LaunchedEffect(signedIn, deepLink) {
            if (gate != null) navController.showGraph(if (signedIn) MainGraph else AuthGraph)
            val link = deepLink ?: return@LaunchedEffect
            val uri = link.toUri()
            val graph = navController.graph
            val action = deepLinkAction(
                inMain = if (gate == null) graph.hasDeepLink(uri) else graph.findNode<MainGraph>()?.hasDeepLink(uri) == true,
                inAuth = gate != null && graph.findNode<AuthGraph>()?.hasDeepLink(uri) == true,
                signedIn = signedIn,
                hasGate = gate != null,
            )
            if (action == DeepLinkAction.HOLD) return@LaunchedEffect
            if (action == DeepLinkAction.OPEN) navController.navigate(uri)
            currentOnDeepLinkConsumed()
        }
    }
}

/** Shows [graph] with nothing behind it, unless the current destination is already inside it. */
private fun NavHostController.showGraph(graph: Any) {
    val inside = currentBackStackEntry?.destination?.hierarchy?.any { it.hasRoute(graph::class) } == true
    if (inside) return
    navigate(graph) {
        popUpTo(this@showGraph.graph.id) { inclusive = true }
    }
}

/**
 * The banner of the placement under the current tab root, if any. Without a bottom bar below it, it
 * keeps clear of the system navigation bar itself.
 */
@Composable
private fun TabBanner(definition: AppDefinition, navController: NavHostController, withBar: Boolean) {
    if (definition.adPlacements.none { it.underTab != null }) return
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination ?: return
    val placement = definition.tabPlacementFor { route -> destination.hasRoute(route::class) } ?: return
    AdBanner(placement, if (withBar) Modifier else Modifier.navigationBarsPadding())
}

@Composable
private fun BottomBar(tabs: List<Tab>, navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // Hairline packs draw a 1 dp rule above the bar instead of relying on its tonal elevation.
    val hairline = AppTheme.style.surfaces == SurfaceStyle.Hairline
    // Opt-in (BottomBarStyle.Surface): the hairline alone separates a bar drawn on the page's
    // own surface. Material's bar has no tonal elevation, so surface stays untinted.
    val onSurface = hairline && AppTheme.style.bottomBar == BottomBarStyle.Surface
    // Opt-in (BottomBarItemStyle.Squared): Material's item has no indicator shape, so its own
    // indicator and ripple are hidden and SquaredNavigationBarItem draws both with the pack's small corners.
    val squared = AppTheme.style.bottomBarItems == BottomBarItemStyle.Squared
    // Opt-in: labels stop growing at the pack's font-scale cap; by default they follow the user's.
    val labelMaxFontScale = AppTheme.style.bottomBarLabelMaxFontScale
    val scheme = MaterialTheme.colorScheme
    val colors = if (squared) {
        NavigationBarItemDefaults.colors(selectedTextColor = scheme.onSurface, indicatorColor = Color.Transparent)
    } else {
        NavigationBarItemDefaults.colors()
    }
    Column {
        if (hairline) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            modifier = Modifier.testTag(BOTTOM_BAR_TAG),
            containerColor = if (onSurface) MaterialTheme.colorScheme.surface else NavigationBarDefaults.containerColor,
        ) {
            tabs.forEach { tab ->
                val label = stringResource(tab.label)
                val selected = destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                if (squared) {
                    SquaredNavigationBarItem(
                        selected = selected,
                        onClick = { navController.navigateToTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { TabLabel(label, labelMaxFontScale) },
                        colors = colors,
                    )
                } else {
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navController.navigateToTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { TabLabel(label, labelMaxFontScale) },
                        colors = colors,
                    )
                }
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Shows the tab whose root is [route] at its root and drops its saved stack.
 *
 * On the current tab, it first pops to the root, so no pushed screen is restored (and reported as a
 * screen view) on the way. Then it switches as [navigateToTab] does, so a tab being left keeps its
 * stack, and pops the target to its root without saving. Restoring is what removes a saved stack:
 * Navigation drops saved state once it restores it. `clearBackStack` can't be used, because it pops
 * the route itself when the route is on the back stack (always so for the start tab). From another
 * tab, a target with a saved stack is restored then popped in one frame: nothing shows it, but its top
 * screen is reported once to the destination listeners (a `screen_view`).
 */
private fun NavHostController.navigateToTabRoot(route: Any, tabs: List<Tab>) {
    // A tab switch pops to the start tab, so the start tab is current unless another tab sits above it.
    val start = graph.findStartDestination()
    val onCurrentTab = isOnBackStack(route) && tabs.none { tab ->
        tab.route != route && !start.hasRoute(tab.route::class) && isOnBackStack(tab.route)
    }
    if (onCurrentTab) popBackStack(route, inclusive = false, saveState = false)
    navigateToTab(route)
    popBackStack(route, inclusive = false, saveState = false)
}

private fun NavHostController.isOnBackStack(route: Any): Boolean = runCatching { getBackStackEntry(route) }.isSuccess
