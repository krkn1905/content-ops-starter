package com.yapilacaklar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class LifeTest {
    // 10 Aralık 2026 Perşembe 10:00
    private val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 10, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0) =
        Calendar.getInstance().apply { set(y, mo, d, h, mi, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    @Test
    fun tomorrowAtThree() {
        val v = VoiceParser.parse("Yarın saat 3'te Ahmet'i ara", now)
        assertEquals("Ahmet'i ara", v.title)
        assertEquals(at(2026, Calendar.DECEMBER, 11, 15), v.dueAt)
    }

    @Test
    fun weekdayMorningHalf() {
        val v = VoiceParser.parse("pazartesi sabah 9 buçukta doktora git", now)
        assertEquals("Doktora git", v.title)
        assertEquals(at(2026, Calendar.DECEMBER, 14, 9, 30), v.dueAt)
    }

    @Test
    fun explicitDateAndClock() {
        val v = VoiceParser.parse("15 ocak 14:45 vergi ödemesi", now)
        assertEquals("Vergi ödemesi", v.title)
        assertEquals(at(2027, Calendar.JANUARY, 15, 14, 45), v.dueAt)
    }

    @Test
    fun eveningOnly() {
        val v = VoiceParser.parse("bu akşam faturaları öde", now)
        assertEquals("Faturaları öde", v.title)
        assertEquals(at(2026, Calendar.DECEMBER, 10, 19), v.dueAt)
    }

    @Test
    fun noTime() {
        val v = VoiceParser.parse("pazardan domates al", now)
        assertEquals("Pazardan domates al", v.title)
        assertNull(v.dueAt)
    }

    @Test
    fun dayOnly() {
        val v = VoiceParser.parse("cumaya kadar raporu bitir", now)
        assertEquals(at(2026, Calendar.DECEMBER, 11, 9), v.dueAt)
    }

    @Test
    fun shoppingSpeech() {
        val items = splitShoppingSpeech("2 kilo domates, ekmek ve 1 litre süt")
        assertEquals(listOf("Domates" to "2 kilo", "Ekmek" to "", "Süt" to "1 litre"), items)
        assertEquals("pirinç" to "2 su bardağı", splitQuantity("2 su bardağı pirinç"))
        assertEquals("soğan" to "1 adet", splitQuantity("1 adet soğan"))
    }

    @Test
    fun mealIdFormat() {
        assertEquals("2026-12-10_aksam", mealId(now, MealSlot.DINNER))
    }
}
