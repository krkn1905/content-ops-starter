package com.yapilacaklar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BuildTest {
    @Test
    fun sayiOkuma() {
        assertEquals(1250.5, parseNumber("1.250,50")!!, 1e-9)
        assertEquals(1250.5, parseNumber("1250,5")!!, 1e-9)
        assertEquals(2.5, parseNumber("2.5")!!, 1e-9)
        assertEquals(12500.0, parseNumber("12.500")!!, 1e-9)
        assertEquals(1250000.0, parseNumber("1.250.000")!!, 1e-9)
        assertEquals(1250000.0, parseNumber("1.250.000,00 TL")!!, 1e-9)
        assertEquals(300.0, parseNumber(" 300 ₺")!!, 1e-9)
        assertNull(parseNumber(""))
        assertNull(parseNumber("abc"))
        assertNull(parseNumber("-5"))
    }

    @Test
    fun kdvHesabi() {
        // 10 ton, 1.000 TL + %20 KDV hariç -> 12.000 TL ödenir
        val haric = Quote(itemId = "x", supplier = "A", unitPrice = 1000.0, vatRate = 20, vatIncluded = false)
        assertEquals(12000.0, haric.total(10.0), 1e-6)
        assertEquals(10000.0, haric.totalExVat(10.0), 1e-6)
        // KDV dahil 1.200 TL -> toplam 12.000, KDV hariç 10.000
        val dahil = Quote(itemId = "x", supplier = "B", unitPrice = 1200.0, vatRate = 20, vatIncluded = true)
        assertEquals(12000.0, dahil.total(10.0), 1e-6)
        assertEquals(10000.0, dahil.totalExVat(10.0), 1e-6)
        // KDV %0
        val sifir = Quote(itemId = "x", supplier = "C", unitPrice = 500.0, vatRate = 0, vatIncluded = false)
        assertEquals(1000.0, sifir.total(2.0), 1e-6)
    }

    @Test
    fun bicimler() {
        val m = formatMoney(1250.5)
        // Türkçe: 1.250,50 ₺ (boşluk karakteri sürüme göre değişebilir)
        assertEquals("1.250,50 ₺", m)
        assertEquals("2,5", formatNumber(2.5))
        assertEquals("3", formatNumber(3.0))
        assertEquals("1250,5", editableNumber(1250.5))
        assertEquals(1250.5, parseNumber(editableNumber(1250.5))!!, 1e-9)
    }
}
