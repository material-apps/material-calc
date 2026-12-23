package com.materialapps.calc.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NavStateTest {

    @Test
    fun startsAtCalculatorRoot() {
        val state = NavState()
        assertEquals(Route.Calculator, state.current)
        assertFalse(state.canGoBack)
        assertNull(state.back())
        assertEquals(listOf(Route.Calculator), state.stack)
    }

    @Test
    fun openPushesRouteAndBackPopsIt() {
        val history = NavState().open(Route.History)
        assertEquals(Route.History, history.current)
        assertTrue(history.canGoBack)
        val root = history.back()
        assertEquals(NavState(), root)
        assertEquals(Route.Calculator, root!!.current)
        assertFalse(root.canGoBack)
    }

    @Test
    fun multiplePushesPopInReverseOrder() {
        val deep = NavState()
            .open(Route.History)
            .open(Route.Settings)
            .open(Route.About)
            .open(Route.Licenses)
        assertEquals(Route.Licenses, deep.current)
        val about = deep.back()!!
        assertEquals(Route.About, about.current)
        val settings = about.back()!!
        assertEquals(Route.Settings, settings.current)
        val history = settings.back()!!
        assertEquals(Route.History, history.current)
        val root = history.back()!!
        assertEquals(Route.Calculator, root.current)
        assertNull(root.back())
    }

    @Test
    fun openingCurrentRouteIsNoOp() {
        val root = NavState()
        assertSame(root, root.open(Route.Calculator))
        val history = root.open(Route.History)
        assertSame(history, history.open(Route.History))
        assertEquals(listOf(Route.Calculator, Route.History), history.stack)
    }

    @Test
    fun openingAnEarlierRoutePushesANewEntry() {
        val state = NavState()
            .open(Route.History)
            .open(Route.Settings)
            .open(Route.History)
        assertEquals(
            listOf(Route.Calculator, Route.History, Route.Settings, Route.History),
            state.stack,
        )
        assertEquals(Route.Settings, state.back()!!.current)
    }

    @Test
    fun backFromNonCalculatorRootReturnsCalculator() {
        Route.entries.filter { it != Route.Calculator }.forEach { route ->
            val state = NavState().open(route)
            val back = state.back()
            assertEquals(NavState(), back)
            assertEquals(Route.Calculator, back!!.current)
        }
    }

    @Test
    fun emptyStackIsRejected() {
        var threw = false
        try {
            NavState(emptyList())
        } catch (e: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun keysRoundTripAllRoutes() {
        val state = NavState()
            .open(Route.History)
            .open(Route.Settings)
            .open(Route.About)
            .open(Route.Licenses)
        assertEquals(
            listOf("calculator", "history", "settings", "about", "licenses"),
            state.toKeys(),
        )
        assertEquals(state, NavState.fromKeys(state.toKeys()))
    }

    @Test
    fun fromKeysFallsBackToRootOnMissingOrUnknownKeys() {
        assertEquals(NavState(), NavState.fromKeys(null))
        assertEquals(NavState(), NavState.fromKeys(emptyList()))
        assertEquals(NavState(), NavState.fromKeys(listOf("unknown")))
        assertEquals(
            NavState(listOf(Route.Calculator, Route.About)),
            NavState.fromKeys(listOf("calculator", "bogus", "about")),
        )
    }

    @Test
    fun allRouteKeysAreUniqueAndResolve() {
        val keys = Route.entries.map { it.key }
        assertEquals(5, keys.size)
        assertEquals(keys.size, keys.toSet().size)
        Route.entries.forEach { route ->
            assertEquals(route, Route.fromKey(route.key))
        }
        assertNull(Route.fromKey(null))
        assertNull(Route.fromKey("Calculator"))
    }
}
