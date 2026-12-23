package com.materialapps.calc.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowSizeTest {

    @Test
    fun classifiesStyleBreakpoints() {
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(0))
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(320))
        assertEquals(WindowSize.COMPACT, WindowSize.fromWidthDp(599))
        assertEquals(WindowSize.MEDIUM, WindowSize.fromWidthDp(600))
        assertEquals(WindowSize.MEDIUM, WindowSize.fromWidthDp(839))
        assertEquals(WindowSize.EXPANDED, WindowSize.fromWidthDp(840))
        assertEquals(WindowSize.EXPANDED, WindowSize.fromWidthDp(1199))
        assertEquals(WindowSize.LARGE, WindowSize.fromWidthDp(1200))
        assertEquals(WindowSize.LARGE, WindowSize.fromWidthDp(1599))
        assertEquals(WindowSize.EXTRA_LARGE, WindowSize.fromWidthDp(1600))
        assertEquals(WindowSize.EXTRA_LARGE, WindowSize.fromWidthDp(2400))
    }

    @Test
    fun expandedHistoryPaneStartsAtExpandedClass() {
        assertFalse(WindowSize.COMPACT.isExpanded)
        assertFalse(WindowSize.MEDIUM.isExpanded)
        assertTrue(WindowSize.EXPANDED.isExpanded)
        assertTrue(WindowSize.LARGE.isExpanded)
        assertTrue(WindowSize.EXTRA_LARGE.isExpanded)
    }

    @Test
    fun calculatorStaysSingleColumnInCompactPortrait() {
        assertEquals(CalculatorLayout.SINGLE_PANE, calculatorLayoutFor(320, 568))
        assertEquals(CalculatorLayout.SINGLE_PANE, calculatorLayoutFor(420, 900))
        assertEquals(CalculatorLayout.SINGLE_PANE, calculatorLayoutFor(599, 900))
        // Square compact pane keeps the single column.
        assertEquals(CalculatorLayout.SINGLE_PANE, calculatorLayoutFor(500, 500))
    }

    @Test
    fun calculatorUsesTwoColumnsForMediumAndWiderPanes() {
        assertEquals(CalculatorLayout.TWO_COLUMN, calculatorLayoutFor(600, 960))
        assertEquals(CalculatorLayout.TWO_COLUMN, calculatorLayoutFor(700, 1200))
        assertEquals(CalculatorLayout.TWO_COLUMN, calculatorLayoutFor(839, 500))
        assertEquals(CalculatorLayout.TWO_COLUMN, calculatorLayoutFor(840, 600))
        assertEquals(CalculatorLayout.TWO_COLUMN, calculatorLayoutFor(1280, 800))
    }

    @Test
    fun calculatorUsesTwoColumnsInCompactLandscape() {
        assertEquals(CalculatorLayout.TWO_COLUMN, calculatorLayoutFor(568, 320))
        assertEquals(CalculatorLayout.TWO_COLUMN, calculatorLayoutFor(599, 360))
    }
}
