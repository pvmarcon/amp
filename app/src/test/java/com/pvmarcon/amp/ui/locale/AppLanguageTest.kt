package com.pvmarcon.amp.ui.locale

import com.pvmarcon.amp.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

    @Test
    fun `fromTag defaults to ENGLISH for null, blank, or unknown tags`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("   "))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("es-ES"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("pt"))
    }

    @Test
    fun `fromTag matches en and pt-BR tags`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
        assertEquals(AppLanguage.PORTUGUESE_BR, AppLanguage.fromTag("pt-BR"))
    }

    @Test
    fun `fromTag matches tags case-insensitively`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("EN"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("En"))
        assertEquals(AppLanguage.PORTUGUESE_BR, AppLanguage.fromTag("pt-br"))
        assertEquals(AppLanguage.PORTUGUESE_BR, AppLanguage.fromTag("PT-BR"))
        assertEquals(AppLanguage.PORTUGUESE_BR, AppLanguage.fromTag("Pt-Br"))
    }
}
