package com.whitelabel.core.shell

import androidx.activity.ComponentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import assertk.assertThat
import assertk.assertions.containsExactly
import com.whitelabel.core.designsystem.theme.AppTheme
import com.whitelabel.core.shell.test.R
import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test
import kotlin.reflect.KClass

@Serializable data object OneDetailRoute
@Serializable data object TwoDetailRoute

/**
 * `toTabRoot` shows a tab at its root (a tapped notification lands there), unlike `toTab`, which
 * brings the tab back as it was left.
 */
class TabRootTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navigator: AppNavigator
    private lateinit var navController: NavHostController
    private val screenViews = mutableListOf<String>()

    private val one = FeatureEntry(
        id = "one",
        tab = Tab(OneRoute, R.string.test_tab_one, Icons.Default.Home),
        routes = { scope ->
            navigator = scope.navigator
            composable<OneRoute> { Text("Screen one") }
            composable<OneDetailRoute> { Text("One detail") }
        },
    )
    private val two = FeatureEntry(
        id = "two",
        tab = Tab(TwoRoute, R.string.test_tab_two, Icons.Default.Star),
        routes = {
            composable<TwoRoute> { Text("Screen two") }
            composable<TwoDetailRoute> { Text("Two detail") }
        },
    )

    private fun show(vararg entries: FeatureEntry) {
        val definition = appDefinition { entries.forEach { add(it) } }
        rule.setContent {
            navController = rememberNavController()
            AppTheme {
                ShellNavHost(
                    definition = definition,
                    visibleTabs = definition.tabs,
                    deepLinkScheme = "test",
                    navController = navController,
                    onScreenView = { screenViews += it },
                )
            }
        }
    }

    private fun go(action: AppNavigator.() -> Unit) {
        rule.runOnIdle { navigator.action() }
        rule.waitForIdle()
    }

    /** The routes on the back stack, graphs left out, bottom first. */
    private fun stack(): List<KClass<*>> = rule.runOnIdle {
        val routes = listOf(OneRoute::class, OneDetailRoute::class, TwoRoute::class, TwoDetailRoute::class)
        navController.currentBackStack.value
            .filter { it.destination !is NavGraph }
            .map { entry -> routes.first { entry.destination.hasRoute(it) } }
    }

    @Test
    fun singleTab_popsThePushedScreen() {
        show(one)
        go { navigate(OneDetailRoute) }
        rule.onNodeWithText("One detail").assertIsDisplayed()

        go { toTabRoot(OneRoute) }

        rule.onNodeWithText("Screen one").assertIsDisplayed()
        assertThat(stack()).containsExactly(OneRoute::class)
    }

    /** The shell's screen_view reports what the user sees. */
    @Test
    fun screenViews_sameTabWithoutSavedStack_reportOnlyTheRoot() {
        show(one)
        go { navigate(OneDetailRoute) }
        rule.runOnIdle { screenViews.clear() }

        go { toTabRoot(OneRoute) }

        assertThat(rule.runOnIdle { screenViews.toList() }).containsExactly("OneRoute")
    }

    /**
     * Known limitation: from another tab, a target tab with a saved stack is restored before it is
     * popped, so its top screen is reported once on the way.
     */
    @Test
    fun screenViews_fromAnotherTabWithSavedStack_reportTheRestoredScreenOnTheWay() {
        show(one, two)
        go { navigate(OneDetailRoute) }
        go { toTab(TwoRoute) }
        rule.runOnIdle { screenViews.clear() }

        go { toTabRoot(OneRoute) }

        assertThat(rule.runOnIdle { screenViews.toList() }).containsExactly("OneDetailRoute", "OneRoute")
    }

    /** Upkeep's notification tap: back, then the root, from two screens pushed on its only tab. */
    @Test
    fun singleTab_backThenRoot_landsOnTheRoot() {
        show(one)
        go { navigate(OneDetailRoute) }
        go { navigate(OneDetailRoute) }

        go { back(); toTabRoot(OneRoute) }

        rule.onNodeWithText("Screen one").assertIsDisplayed()
        assertThat(stack()).containsExactly(OneRoute::class)
    }

    @Test
    fun singleTab_laterToTabKeepsTheRoot() {
        show(one)
        go { navigate(OneDetailRoute) }
        go { toTabRoot(OneRoute) }

        go { toTab(OneRoute) }

        rule.onNodeWithText("Screen one").assertIsDisplayed()
        assertThat(stack()).containsExactly(OneRoute::class)
    }

    @Test
    fun fromAnotherTab_startTabShowsItsRoot() {
        show(one, two)
        go { navigate(OneDetailRoute) }
        go { toTab(TwoRoute) }

        go { toTabRoot(OneRoute) }

        rule.onNodeWithText("Screen one").assertIsDisplayed()
        assertThat(stack()).containsExactly(OneRoute::class)
    }

    @Test
    fun fromAnotherTab_laterToTabDoesNotRestoreTheClearedStack() {
        show(one, two)
        go { navigate(OneDetailRoute) }
        go { toTab(TwoRoute) }
        go { toTabRoot(OneRoute) }

        go { toTab(TwoRoute) }
        go { toTab(OneRoute) }

        rule.onNodeWithText("Screen one").assertIsDisplayed()
        assertThat(stack()).containsExactly(OneRoute::class)
    }

    @Test
    fun otherTabThanStart_showsItsRootAndStaysCleared() {
        show(one, two)
        go { toTab(TwoRoute) }
        go { navigate(TwoDetailRoute) }
        go { toTab(OneRoute) }

        go { toTabRoot(TwoRoute) }

        rule.onNodeWithText("Screen two").assertIsDisplayed()
        assertThat(stack()).containsExactly(OneRoute::class, TwoRoute::class)

        go { toTab(OneRoute) }
        go { toTab(TwoRoute) }

        rule.onNodeWithText("Screen two").assertIsDisplayed()
        assertThat(stack()).containsExactly(OneRoute::class, TwoRoute::class)
    }

    /** As with toTab, the tab being left keeps its stack. */
    @Test
    fun departingTab_keepsItsStack() {
        show(one, two)
        go { toTab(TwoRoute) }
        go { navigate(TwoDetailRoute) }

        go { toTabRoot(OneRoute) }
        go { toTab(TwoRoute) }

        rule.onNodeWithText("Two detail").assertIsDisplayed()
        assertThat(stack()).containsExactly(OneRoute::class, TwoRoute::class, TwoDetailRoute::class)
    }
}
