package com.yapilacaklar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetalsTest {
    private fun buy(q: Double, p: Double, d: Long, place: Place = Place.VAKIF, asset: Asset = Asset.ALTIN) =
        MetalTxn(id = "b$d", kind = TxnKind.BUY, place = place, asset = asset, date = d, quantity = q, unitPrice = p)

    private fun sell(q: Double, p: Double, d: Long, place: Place = Place.VAKIF, asset: Asset = Asset.ALTIN) =
        MetalTxn(id = "s$d", kind = TxnKind.SELL, place = place, asset = asset, date = d, quantity = q, unitPrice = p)

    @Test
    fun averageCostAndRealizedProfit() {
        val txns = listOf(buy(10.0, 5000.0, 1), buy(10.0, 6000.0, 2), sell(5.0, 6500.0, 3))
        val prices = mapOf(PriceKeys.bank(Place.VAKIF, Asset.ALTIN) to MetalPrice("x", 6200.0, 6400.0, 0))
        val h = computeHoldings(txns, prices).single()
        assertEquals(15.0, h.quantity, 1e-9)
        assertEquals(82500.0, h.cost, 1e-6) // ortalama 5500
        assertEquals(5000.0, h.realized, 1e-6) // 5 * (6500 - 5500)
        assertEquals(93000.0, h.value!!, 1e-6) // 15 * 6200 (bankanın alış fiyatı)
        assertEquals(10500.0, h.unrealized!!, 1e-6)
    }

    @Test
    fun banksAndPhysicalAreSeparate() {
        val txns = listOf(
            buy(2.0, 100.0, 1, Place.VAKIF, Asset.ALTIN),
            buy(3.0, 100.0, 1, Place.DUNYA, Asset.ALTIN),
            buy(4.0, 9000.0, 1, Place.FIZIKI, Asset.CEYREK),
        )
        val prices = mapOf(PriceKeys.KUY_CEYREK to MetalPrice(PriceKeys.KUY_CEYREK, 9800.0, 10300.0, 0))
        val hs = computeHoldings(txns, prices)
        assertEquals(3, hs.size)
        assertNull(hs.first { it.place == Place.VAKIF }.value)
        assertEquals(39200.0, hs.first { it.place == Place.FIZIKI }.value!!, 1e-6)
    }

    @Test
    fun bankGoldFallsBackToHasPrice() {
        val prices = mapOf(PriceKeys.KUY_HAS to MetalPrice(PriceKeys.KUY_HAS, 6000.0, 6000.0, 0))
        val h = computeHoldings(listOf(buy(1.0, 5000.0, 1)), prices).single()
        assertEquals(6000.0, h.value!!, 1e-6)
        assertTrue(h.estimated)
    }

    @Test
    fun available() {
        val txns = listOf(buy(10.0, 1.0, 1), sell(4.0, 1.0, 2))
        assertEquals(6.0, availableQuantity(txns, Place.VAKIF, Asset.ALTIN), 1e-9)
        assertEquals(10.0, availableQuantity(txns, Place.VAKIF, Asset.ALTIN, exceptId = "s2"), 1e-9)
    }

    @Test
    fun alarm() {
        val a = PriceAlarm(key = PriceKeys.KUY_24, side = "sell", above = false, level = 6000.0)
        assertNull(a.matches(MetalPrice(PriceKeys.KUY_24, 5900.0, 6100.0, 0)))
        assertEquals(5990.0, a.matches(MetalPrice(PriceKeys.KUY_24, 5900.0, 5990.0, 0))!!, 1e-9)
    }

    @Test
    fun parseJewelerPage() {
        val html = """
            <div class="item-name">Paketli Çeyrek</div>
            <div class="price-boxes">
                <div class="price-box box-buy" id="buy-5">9.820</div>
                <div class="price-box box-sell" id="sell-5">10.310</div>
            </div>
            <div class="item-name">14 Ayar</div>
            <div class="price-boxes">
                <div class="price-box box-buy" id="buy-6">3.440</div>
                <div class="price-box box-sell" id="sell-6">-</div>
            </div>
            <div class="item-name">22 Ayar Bilezik</div>
            <div class="price-boxes">
                <div class="price-box box-buy" id="buy-7">5.600</div>
                <div class="price-box box-sell" id="sell-7">6.010</div>
            </div>
            <div class="item-name">24 Ayar Altın</div>
            <div class="price-boxes">
                <div class="price-box box-buy" id="buy-8">6.110</div>
                <div class="price-box box-sell" id="sell-8">-</div>
            </div>
            <div class="spot-value"><span id="has-value">6.201,99</span> ₺</div>
        """
        val p = JewelerParser.parse(html, 1L)
        assertEquals(9820.0, p[PriceKeys.KUY_CEYREK]!!.buy!!, 1e-9)
        assertEquals(10310.0, p[PriceKeys.KUY_CEYREK]!!.sell!!, 1e-9)
        assertEquals(6010.0, p[PriceKeys.KUY_22]!!.sell!!, 1e-9)
        assertEquals(6110.0, p[PriceKeys.KUY_24]!!.buy!!, 1e-9)
        assertNull(p[PriceKeys.KUY_24]!!.sell)
        assertEquals(6201.99, p[PriceKeys.KUY_HAS]!!.buy!!, 1e-9)
    }
}
