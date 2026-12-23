package com.materialapps.calc.ui.nav

/** The five top-level screens of Material Calc (spec §1, §12). */
sealed interface Route {
    /** Stable name used for save/restore of the navigation stack. */
    val key: String

    data object Calculator : Route {
        override val key: String = "calculator"
    }

    data object History : Route {
        override val key: String = "history"
    }

    data object Settings : Route {
        override val key: String = "settings"
    }

    data object About : Route {
        override val key: String = "about"
    }

    data object Licenses : Route {
        override val key: String = "licenses"
    }

    companion object {
        val entries: List<Route> = listOf(Calculator, History, Settings, About, Licenses)

        fun fromKey(key: String?): Route? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Pure navigation state: an immutable stack of [Route]s that always has at least the
 * [Route.Calculator] root.
 *
 * [open] pushes a route unless it is already on top, [back] pops one level and returns null
 * when already at the root. [toKeys] / [fromKeys] serialize the stack as plain route names
 * for `rememberSaveable`, keeping this class free of Android and Compose dependencies.
 */
data class NavState(val stack: List<Route> = listOf(Route.Calculator)) {

    init {
        require(stack.isNotEmpty()) { "NavState stack must not be empty" }
    }

    val current: Route
        get() = stack.last()

    val canGoBack: Boolean
        get() = stack.size > 1

    /** Pushes [route]; opening the current route is a no-op. */
    fun open(route: Route): NavState =
        if (route == current) this else NavState(stack + route)

    /** Pops the current route, or returns null when already at the root. */
    fun back(): NavState? =
        if (canGoBack) NavState(stack.dropLast(1)) else null

    /** Serializable route names, root first. */
    fun toKeys(): List<String> = stack.map { it.key }

    companion object {
        /**
         * Restores a stack saved by [toKeys]. Unknown names are skipped; an empty or fully
         * unknown list falls back to the [Route.Calculator] root.
         */
        fun fromKeys(keys: List<String>?): NavState {
            val routes = keys.orEmpty().mapNotNull { Route.fromKey(it) }
            return NavState(routes.ifEmpty { listOf(Route.Calculator) })
        }
    }
}
