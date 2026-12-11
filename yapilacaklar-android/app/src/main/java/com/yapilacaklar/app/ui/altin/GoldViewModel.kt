package com.yapilacaklar.app.ui.altin

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.ListenerRegistration
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.Holding
import com.yapilacaklar.app.data.MetalMapping
import com.yapilacaklar.app.data.MetalPrice
import com.yapilacaklar.app.data.MetalTxn
import com.yapilacaklar.app.data.PriceAlarm
import com.yapilacaklar.app.data.computeHoldings
import com.yapilacaklar.app.sync.MetalPrices
import kotlinx.coroutines.launch

/** Altın sekmesinin verileri: alış/satışlar, fiyatlar ve alarmlar (ortak listede). */
class GoldViewModel(app: Application) : AndroidViewModel(app) {
    private var store: FamilyStore? = null
    private var memberId: String = ""
    private val listeners = mutableListOf<ListenerRegistration>()

    var txns by mutableStateOf(emptyList<MetalTxn>())
        private set
    var bankPrices by mutableStateOf(emptyMap<String, MetalPrice>())
        private set
    var jewelerPrices by mutableStateOf(MetalPrices.cached(app))
        private set
    var alarms by mutableStateOf(emptyList<PriceAlarm>())
        private set
    var loadingPrices by mutableStateOf(false)
        private set
    var priceError by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)

    val prices: Map<String, MetalPrice> get() = jewelerPrices + bankPrices
    val holdings: List<Holding> get() = computeHoldings(txns, prices)

    fun attach(code: String?, memberId: String) {
        this.memberId = memberId
        if (code == store?.code) return
        detach()
        if (code == null) return
        val s = FamilyStore(code)
        store = s
        listeners += s.metalTxns.addSnapshotListener { snap, e ->
            if (e != null) {
                error = "Altın kayıtları okunamadı. Firebase kurallarını güncellediğinizden emin olun. (${e.message})"
                return@addSnapshotListener
            }
            if (snap != null) {
                error = null
                txns = snap.documents.mapNotNull { MetalMapping.txnFrom(it) }
                    .sortedWith(compareByDescending<MetalTxn> { it.date }.thenByDescending { it.createdAt })
            }
        }
        listeners += s.metalPrices.addSnapshotListener { snap, _ ->
            if (snap != null) {
                bankPrices = snap.documents.associate { it.id to MetalMapping.priceFrom(it) }
                checkAlarms()
            }
        }
        listeners += s.priceAlarms.addSnapshotListener { snap, _ ->
            if (snap != null) {
                alarms = snap.documents.mapNotNull { MetalMapping.alarmFrom(it) }
                    .sortedWith(compareByDescending<PriceAlarm> { it.active }.thenByDescending { it.createdAt })
            }
        }
        refreshPrices()
    }

    private fun detach() {
        listeners.forEach { it.remove() }
        listeners.clear()
        store = null
        txns = emptyList()
        bankPrices = emptyMap()
        alarms = emptyList()
    }

    override fun onCleared() = detach()

    /** Kuyumcu fiyatlarını yeniden okur. */
    fun refreshPrices() {
        if (loadingPrices) return
        loadingPrices = true
        viewModelScope.launch {
            try {
                jewelerPrices = MetalPrices.fetchJeweler(getApplication())
                priceError = null
                checkAlarms()
            } catch (e: Exception) {
                priceError = "Kuyumcu fiyatları alınamadı (internet bağlantısını kontrol edin)."
            } finally {
                loadingPrices = false
            }
        }
    }

    private fun checkAlarms() {
        val s = store ?: return
        if (alarms.none { it.active }) return
        val snapshot = prices
        val list = alarms
        viewModelScope.launch {
            try {
                MetalPrices.evaluate(getApplication(), s, list, snapshot)
            } catch (e: Exception) {
                // sessizce geç
            }
        }
    }

    fun saveTxn(t: MetalTxn) {
        val s = store ?: return
        val doc = if (t.id.isEmpty()) s.metalTxns.document() else s.metalTxns.document(t.id)
        val toSave = if (t.id.isEmpty()) t.copy(createdBy = memberId, createdAt = System.currentTimeMillis()) else t
        doc.set(MetalMapping.txnMap(toSave))
    }

    fun deleteTxn(id: String) {
        store?.metalTxns?.document(id)?.delete()
    }

    fun saveBankPrice(key: String, buy: Double?, sell: Double?) {
        val s = store ?: return
        s.metalPrices.document(key).set(
            MetalMapping.priceMap(MetalPrice(key, buy, sell, System.currentTimeMillis(), memberId))
        )
    }

    fun saveAlarm(a: PriceAlarm) {
        val s = store ?: return
        val doc = if (a.id.isEmpty()) s.priceAlarms.document() else s.priceAlarms.document(a.id)
        val toSave = if (a.id.isEmpty()) a.copy(createdBy = memberId, createdAt = System.currentTimeMillis()) else a
        doc.set(MetalMapping.alarmMap(toSave.copy(active = true, triggeredAt = null, triggeredPrice = null)))
            .addOnSuccessListener { checkAlarms() }
    }

    fun deleteAlarm(id: String) {
        store?.priceAlarms?.document(id)?.delete()
    }
}
