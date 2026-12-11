package com.yapilacaklar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PurchaseTest {
    private fun day(y: Int, m: Int, d: Int) = Calendar.getInstance().apply {
        clear(); set(y, m - 1, d)
    }.timeInMillis

    @Test
    fun taksitBolme_kurusSonaEklenir() {
        val plan = splitInstallments(1000.0, 3, day(2027, 1, 31))
        assertEquals(3, plan.size)
        assertEquals(333.33, plan[0].first, 1e-9)
        assertEquals(333.33, plan[1].first, 1e-9)
        assertEquals(333.34, plan[2].first, 1e-9)
        assertEquals(1000.0, plan.sumOf { it.first }, 1e-9)
        // 31 Ocak -> 28 Şubat -> 31 Mart (ay sonu taşması olmamalı)
        val cal = Calendar.getInstance()
        cal.timeInMillis = plan[1].second!!
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        cal.timeInMillis = plan[2].second!!
        assertEquals(Calendar.MARCH, cal.get(Calendar.MONTH))
    }

    @Test
    fun taksitBolme_tekVadeVeVadesiz() {
        val tek = splitInstallments(5000.0, 1, null)
        assertEquals(1, tek.size)
        assertEquals(5000.0, tek[0].first, 1e-9)
        assertEquals(null, tek[0].second)
    }

    @Test
    fun odemeDurumu() {
        val p = Purchase(id = "p1", itemId = "i1", supplier = "Firma", quantity = 1.0, unit = "adet", total = 100_000.0)
        val pays = listOf(
            Payment(id = "a", purchaseId = "p1", method = PayMethod.CASH, amount = 40_000.0),
            Payment(id = "b", purchaseId = "p1", method = PayMethod.DEBT, amount = 50_000.0, debtType = DebtType.INSTALLMENT),
            Payment(id = "x", purchaseId = "baska", method = PayMethod.CASH, amount = 999.0),
        )
        val inst = listOf(
            Installment(id = "1", paymentId = "b", purchaseId = "p1", no = 1, count = 2, amount = 25_000.0, dueDate = 0L, paid = true),
            Installment(id = "2", paymentId = "b", purchaseId = "p1", no = 2, count = 2, amount = 25_000.0, dueDate = 0L),
        )
        val st = purchaseStatus(p, pays, inst)
        assertEquals(65_000.0, st.paid, 1e-9)          // 40.000 nakit + 25.000 ödenmiş taksit
        assertEquals(25_000.0, st.debtRemaining, 1e-9)
        assertEquals(10_000.0, st.unplanned, 1e-9)     // 100.000 - 40.000 - 50.000
        assertFalse(st.fullyPaid)
    }

    @Test
    fun gecikme() {
        val now = day(2027, 3, 10) + 12 * 3600_000L
        val bugun = Installment(paymentId = "b", purchaseId = "p", no = 1, count = 1, amount = 1.0, dueDate = day(2027, 3, 10))
        val dun = bugun.copy(dueDate = day(2027, 3, 9))
        assertFalse(bugun.isOverdue(now))   // vade günü henüz gecikme sayılmaz
        assertTrue(dun.isOverdue(now))
        assertFalse(dun.copy(paid = true).isOverdue(now))
    }
}
