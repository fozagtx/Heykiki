package com.heykiki.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenRequestTest {
    @Test fun openTheApp() = assertEquals("Messages", parseOpenRequest("Open the Messages app"))
    @Test fun pleaseOpen() = assertEquals("Clock", parseOpenRequest("please open Clock"))
    @Test fun launchTrailingDot() = assertEquals("Spotify", parseOpenRequest("launch Spotify."))
    @Test fun multiStepAnd() = assertNull(parseOpenRequest("Open Telegram and search for X and read posts"))
    @Test fun multiStepThen() = assertNull(parseOpenRequest("open messages then text Sam"))
    @Test fun notOpen() = assertNull(parseOpenRequest("what is the capital of Japan"))
}
