package com.catjiang.xiaozhangben.data

import com.catjiang.xiaozhangben.ui.UiStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeTest {
    @Test fun soundDefaultsAndSavedChoices() {
        assertEquals(SaveSound.GLASS, SaveSound.from(null))
        assertEquals(SaveSound.GLASS, SaveSound.from("unknown"))
        assertEquals(SaveSound.OFF, SaveSound.from("off"))
        for (sound in SaveSound.entries) assertEquals(sound, SaveSound.from(sound.key))
    }

    @Test fun pickerHasFiveDistinctRestorableChoices() {
        assertEquals(listOf("puppy" to "light", "pocket" to "light", "default" to "light", "default" to "dark",
            "receipt" to "light"),
            AppTheme.entries.map { it.style to it.mode })
        for (theme in AppTheme.entries) {
            assertEquals(theme, AppTheme.from(theme.style, theme.mode))
            assertEquals(theme.style, UiStyle.of(theme.style).key)
        }
        assertEquals(AppTheme.entries.map { it.style }.toSet(), UiStyle.entries.map { it.key }.toSet())
    }

    @Test fun retiredPreferencesResolveToLight() {
        for (style in listOf(null, "flat", "plush", "fresh", "retro", "default", "unknown")) {
            assertEquals(AppTheme.LIGHT, AppTheme.from(style, "system"))
            assertEquals(AppTheme.LIGHT, AppTheme.from(style, "light"))
        }
        assertEquals(AppTheme.LIGHT, AppTheme.from(null, null))
        assertEquals(AppTheme.LIGHT, AppTheme.from("plush", "dark"))
    }

    @Test fun existingThemesRemainSelected() {
        assertEquals(AppTheme.DARK, AppTheme.from(null, "dark"))
        assertEquals(AppTheme.PUPPY, AppTheme.from("puppy", "system"))
        assertEquals(AppTheme.POCKET, AppTheme.from("pocket", "dark"))
        assertEquals(AppTheme.RECEIPT, AppTheme.from("receipt", "dark"))
    }
}
