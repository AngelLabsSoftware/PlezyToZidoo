package com.plezyplextozidoo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ScreensaverBlackScreenHackTest {

    @Test
    public void prefKey_isStableForImportExport() {
        assertEquals("screensaver_black_screen_hack", ScreensaverBlackScreenHack.PREF_KEY);
    }

    @Test
    public void isZidooPaused_usesStatusAndFrozenPlayhead() {
        assertTrue(Play.isZidooPaused(2, null, 1000, 2000));
        assertTrue(Play.isZidooPaused(null, "paused", 1000, 2000));
        assertFalse(Play.isZidooPaused(1, null, 1000, 2000));
        assertTrue(Play.isZidooPaused(null, null, 5000, 5000));
        assertFalse(Play.isZidooPaused(null, null, 5000, 6000));
    }
}
