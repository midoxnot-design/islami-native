package com.islami.app.ui.navigation

import com.islami.app.data.NavRoute
import com.islami.app.data.SpiritSubTab

data class NavStackEntry(
    val route: NavRoute,
    val spiritSubTab: SpiritSubTab = SpiritSubTab.PRAYERS
)

class BackStackNavigator(initial: NavStackEntry = NavStackEntry(NavRoute.TODAY)) {
    private val history = ArrayDeque<NavStackEntry>()
    var current: NavStackEntry = initial
        private set

    fun push(next: NavStackEntry): Boolean {
        if (next == current) return false
        history.addLast(current)
        if (history.size > 50) history.removeFirst()
        current = next
        return true
    }

    /**
     * Steps back one entry instead of exiting.
     * Returns true if navigation was handled inside the app, false only when already at root.
     */
    fun pop(): Boolean {
        if (history.isNotEmpty()) {
            current = history.removeLast()
            return true
        }
        if (current.route != NavRoute.TODAY) {
            current = NavStackEntry(NavRoute.TODAY)
            return true
        }
        return false
    }

    fun canPop(): Boolean = history.isNotEmpty() || current.route != NavRoute.TODAY
}
