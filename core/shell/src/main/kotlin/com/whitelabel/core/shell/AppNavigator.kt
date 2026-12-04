package com.whitelabel.core.shell

/** Navigation the shell offers features, so features never import each other's routes. */
interface AppNavigator {
    /** Switches to the bottom-bar tab whose root is [route], with its stack as it was left. */
    fun toTab(route: Any)

    /**
     * Switches to the bottom-bar tab whose root is [route] and shows its root, even when [route] is
     * the current tab with screens pushed (a tapped notification lands there). The tab's stack is
     * dropped, so a later [toTab] doesn't bring it back. The tab being left keeps its stack, as with
     * [toTab].
     */
    fun toTabRoot(route: Any)

    /** Whether the tab whose root is [route] is in this app and switched on. */
    fun canOpenTab(route: Any): Boolean

    /** Pushes [route], a destination the calling feature registered. */
    fun navigate(route: Any)

    fun back()

    /** Opens [url] outside the app (browser or custom tab). */
    fun openUrl(url: String)
}
