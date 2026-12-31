package com.lifelog.app

import com.lifelog.app.data.AppSettings
import com.lifelog.app.data.NavStyleOption
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {
    @Test
    fun navigationStyle_defaultsToFloating() {
        assertEquals(NavStyleOption.FLOATING, AppSettings().navStyle)
    }

    @Test
    fun navigationStyle_parsesStoredNamesAndFallsBackSafely() {
        assertEquals(NavStyleOption.FIXED, NavStyleOption.fromName("FIXED"))
        assertEquals(NavStyleOption.FLOATING, NavStyleOption.fromName("FLOATING"))
        assertEquals(NavStyleOption.FLOATING, NavStyleOption.fromName(null))
        assertEquals(NavStyleOption.FLOATING, NavStyleOption.fromName("unknown"))
    }
}
