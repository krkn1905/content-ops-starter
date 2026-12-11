package com.yapilacaklar.app.ui.insaat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.ListenerRegistration
import com.yapilacaklar.app.data.BuildItem
import com.yapilacaklar.app.data.BuildMapping
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.Quote

/** İnşaat sekmesinin verileri: kalemler ve teklifler (ortak listede). */
class BuildViewModel : ViewModel() {
    private var store: FamilyStore? = null
    private var memberId: String = ""
    private val listeners = mutableListOf<ListenerRegistration>()

    var items by mutableStateOf(emptyList<BuildItem>())
        private set
    var quotes by mutableStateOf(emptyList<Quote>())
        private set
    var error by mutableStateOf<String?>(null)

    /** Ortak listeye bağlanır; kod değişirse (ör. listeden çıkılıp başka listeye girilirse) yeniden bağlanır. */
    fun attach(code: String?, memberId: String) {
        this.memberId = memberId
        if (code == store?.code) return
        detach()
        if (code == null) return
        val s = FamilyStore(code)
        store = s
        listeners += s.buildItems.addSnapshotListener { snap, e ->
            if (e != null) {
                error = "İnşaat kayıtları okunamadı. Firebase kurallarının güncel olduğundan emin olun. (${e.message})"
                return@addSnapshotListener
            }
            if (snap != null) {
                error = null
                items = snap.documents.mapNotNull { BuildMapping.itemFrom(it) }
                    .sortedWith(compareBy<BuildItem> { it.category.lowercase() }.thenBy { it.name.lowercase() })
            }
        }
        listeners += s.buildQuotes.addSnapshotListener { snap, _ ->
            if (snap != null) quotes = snap.documents.mapNotNull { BuildMapping.quoteFrom(it) }
        }
    }

    private fun detach() {
        listeners.forEach { it.remove() }
        listeners.clear()
        store = null
        items = emptyList()
        quotes = emptyList()
    }

    override fun onCleared() = detach()

    fun quotesOf(itemId: String): List<Quote> {
        val qty = items.firstOrNull { it.id == itemId }?.quantity ?: 1.0
        return quotes.filter { it.itemId == itemId }.sortedBy { it.total(qty) }
    }

    /** Süresi geçmemiş en ucuz teklif (yoksa en ucuz teklif). */
    fun bestQuote(item: BuildItem): Quote? {
        val list = quotesOf(item.id)
        return list.firstOrNull { !it.isExpired() } ?: list.firstOrNull()
    }

    // ---------- Kalemler ----------

    /** Kaydeder ve kalemin kimliğini döndürür. */
    fun saveItem(item: BuildItem): String? {
        val s = store ?: return null
        return if (item.id.isEmpty()) {
            val ref = s.buildItems.document()
            ref.set(BuildMapping.itemMap(item.copy(createdBy = memberId, createdAt = System.currentTimeMillis())))
            ref.id
        } else {
            s.buildItems.document(item.id).set(BuildMapping.itemMap(item))
            item.id
        }
    }

    /** Kalemi ve ona ait teklifleri siler. */
    fun deleteItem(item: BuildItem) {
        val s = store ?: return
        val batch = s.batch()
        quotes.filter { it.itemId == item.id }.forEach { batch.delete(s.buildQuotes.document(it.id)) }
        batch.delete(s.buildItems.document(item.id))
        batch.commit()
    }

    // ---------- Teklifler ----------

    fun saveQuote(quote: Quote) {
        val s = store ?: return
        if (quote.id.isEmpty()) {
            s.buildQuotes.document()
                .set(BuildMapping.quoteMap(quote.copy(createdBy = memberId, createdAt = System.currentTimeMillis())))
        } else {
            s.buildQuotes.document(quote.id).set(BuildMapping.quoteMap(quote))
        }
    }

    fun deleteQuote(quote: Quote) {
        store?.buildQuotes?.document(quote.id)?.delete()
    }
}
