package com.fopgang.umpooling.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun tagsMapToTheFirstShippedLanguage() {
        assertEquals(AppLanguage.MALAY, AppLanguage.fromTags("ms"))
        assertEquals(AppLanguage.MALAY, AppLanguage.fromTags("ms-MY,en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTags("en-GB"))
    }

    @Test
    fun emptyOrUnshippedTagsFollowThePhone() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags("zh-CN"))
    }
}
