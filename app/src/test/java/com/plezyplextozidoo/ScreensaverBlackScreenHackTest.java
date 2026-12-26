package com.plezyplextozidoo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ScreensaverBlackScreenHackTest {

    @Test
    public void prefKey_isStableForImportExport() {
        assertEquals("screensaver_black_screen_hack", ScreensaverBlackScreenHack.PREF_KEY);
    }
}