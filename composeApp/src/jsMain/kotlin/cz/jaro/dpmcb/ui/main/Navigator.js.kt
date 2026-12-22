package cz.jaro.dpmcb.ui.main

import androidx.navigation.NavController
import androidx.navigation.NavDestination
import cz.jaro.dpmcb.data.Logger
import cz.jaro.dpmcb.data.work
import cz.jaro.dpmcb.ui.common.generateRouteWithArgs
import kotlinx.browser.window
import org.w3c.dom.url.URL

context(logger: Logger)
actual fun Navigator(
    navController: NavController,
    reset: suspend () -> Unit,
): Navigator {
    window.onpopstate = {
        navController.navigate(window.location.hash.removePrefix("#").ifBlank { Route.INITIAL_ROUTE }.work("BBBBBBBBBB"))
    }
    return object : Navigator {
        override fun navigate(route: Route, replaceCurrentRoute: Boolean) {
            navController.navigate(route)
            val destination = navController.currentDestination
            val path = route.generateRouteWithArgs(destination ?: return)
            val url = URL(window.location.protocol + window.location.host + "/$path")
            val pathWithoutSearch = url.pathname.removePrefix("/") + url.search
            if (replaceCurrentRoute)
                window.history.replaceState(null, "", "#$pathWithoutSearch")
            else
                window.history.pushState(null, "", "#$pathWithoutSearch")
        }

        override fun navigateUp() {
            window.history.back()
        }

        override fun navigateBackWithResult(value: String) {
            window.history.back()
            window.history.replaceState(value, ""/*, window.location.hash*/)
        }

        override fun getResult(): String? {
            @Suppress("UNCHECKED_CAST")
            return window.history.state as? String?
        }

        override fun clearResult() {
            window.history.replaceState(null, ""/*, window.location.hash*/)
        }

        override fun getNavDestination(): NavDestination? {
            return navController.currentDestination
        }

        override suspend fun reset() {
            reset()
        }
    }
}

actual fun setAppTitle(title: String) {
    window.document.title = title
}