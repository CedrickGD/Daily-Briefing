package com.cedrickgd.morgenbriefing.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLayoutTest {

    @Test
    fun `a common phone at the default font keeps the icon tiles and the value beside the name`() {
        assertFalse(SettingsLayout.cramped(widthDp = 360, fontScale = 1f))
        assertFalse(SettingsLayout.cramped(widthDp = 411, fontScale = 1.15f))
        assertFalse(SettingsLayout.cramped(widthDp = 600, fontScale = 1.3f))
    }

    @Test
    fun `a narrow phone or a large font makes the rows cramped`() {
        assertTrue(SettingsLayout.cramped(widthDp = 320, fontScale = 1f))
        assertTrue(SettingsLayout.cramped(widthDp = 320, fontScale = 1.3f))
        assertTrue(SettingsLayout.cramped(widthDp = 360, fontScale = 1.3f))
        assertTrue(SettingsLayout.cramped(widthDp = 411, fontScale = 1.3f))
    }

    @Test
    fun `a broken font scale never divides by zero`() {
        assertFalse(SettingsLayout.cramped(widthDp = 360, fontScale = 0f))
    }
}
