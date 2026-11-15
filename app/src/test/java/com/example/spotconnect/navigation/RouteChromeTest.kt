package com.example.spotconnect.navigation

import com.example.spotconnect.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shared layout only asks which section the current destination belongs to, so these tests pin
 * down what each answer means for the bars. They are the cheapest proof that the refactor did not
 * quietly give the sign-in screens a tab bar.
 */
class RouteChromeTest {
    @Test
    fun mainSectionShowsBothBars() {
        val chrome = chromeFor(ScreenSection.MAIN)

        assertTrue(chrome.showsTopBar)
        assertTrue(chrome.showsBottomBar)
        assertEquals(R.string.app_name, chrome.titleRes)
    }

    @Test
    fun authSectionShowsNoBars() {
        val chrome = chromeFor(ScreenSection.AUTH)

        assertFalse(chrome.showsTopBar)
        assertFalse(chrome.showsBottomBar)
    }

    @Test
    fun unresolvedDestinationShowsNoBars() {
        val chrome = chromeFor(null)

        assertFalse(chrome.showsTopBar)
        assertFalse(chrome.showsBottomBar)
    }
}
