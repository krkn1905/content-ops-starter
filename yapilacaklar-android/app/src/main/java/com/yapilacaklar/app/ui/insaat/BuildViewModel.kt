package com.yapilacaklar.app.ui.insaat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.WriteBatch
import com.yapilacaklar.app.data.BuildItem
import com.yapilacaklar.app.data.BuildMapping
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.DebtType
import com.yapilacaklar.app.data.Installment
import com.yapilacaklar.app.data.PayMethod
import com.yapilacaklar.app.data.Payment
import com.yapilacaklar.app.data.Purchase
import com.yapilacaklar.app.data.PurchaseMapping
import com.yapilacaklar.app.data.PurchaseStatus
import com.yapilacaklar.app.data.Quote
import com.yapilacaklar.app.data.purchaseStatus
import com.yapilacaklar.app.sync.Photos

/** İnşaat sekmesinin verileri: kalemler ve teklifler (ortak listede). */
class BuildViewModel : ViewModel() {
    private var store: FamilyStore? = null
    private var memberId: String = ""
    private val listeners = mutableListOf<ListenerRegistration>()

    var items by mutableStateOf(emptyList<BuildItem>())
        private set
    var quotes by mutableStateOf(emptyList<Quote>())
        private set
    var purchases by mutableStateOf(emptyList<Purchase>())
        private set
    var payments by mutableStateOf(emptyList<Payment>())
        private set
    var installments by mutableStateOf(emptyList<Installment>())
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
        listeners += s.buildPurchases.addSnapshotListener { snap, _ ->
            if (snap != null) {
                purchases = snap.documents.mapNotNull { PurchaseMapping.purchaseFrom(it) }
                    .sortedByDescending { it.date }
            }
        }
        listeners += s.buildPayments.addSnapshotListener { snap, _ ->
            if (snap != null) payments = snap.documents.mapNotNull { PurchaseMapping.paymentFrom(it) }.sortedBy { it.date }
        }
        listeners += s.buildInstallments.addSnapshotListener { snap, _ ->
            if (snap != null) {
                installments = snap.documents.mapNotNull { PurchaseMapping.installmentFrom(it) }
                    .sortedWith(compareBy<Installment> { it.dueDate ?: Long.MAX_VALUE }.thenBy { it.no })
            }
        }
    }

    private fun detach() {
        listeners.forEach { it.remove() }
        listeners.clear()
        store = null
        items = emptyList()
        quotes = emptyList()
        purchases = emptyList()
        payments = emptyList()
        installments = emptyList()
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

    /** Kalemi; ona ait teklifleri, satın almaları, ödemeleri ve taksitleri siler. */
    fun deleteItem(item: BuildItem) {
        val s = store ?: return
        val batch = s.batch()
        quotes.filter { it.itemId == item.id }.forEach { batch.delete(s.buildQuotes.document(it.id)) }
        purchases.filter { it.itemId == item.id }.forEach { p -> addPurchaseDeletes(batch, s, p) }
        batch.delete(s.buildItems.document(item.id))
        batch.commit()
        Photos.deleteFor(s, listOf(item.id) + purchases.filter { it.itemId == item.id }.map { it.id })
    }

    fun itemName(itemId: String): String = items.firstOrNull { it.id == itemId }?.name ?: "?"

    // ---------- Satın alma ----------

    fun purchasesOf(itemId: String) = purchases.filter { it.itemId == itemId }

    fun paymentsOf(purchaseId: String) = payments.filter { it.purchaseId == purchaseId }

    fun installmentsOf(paymentId: String) = installments.filter { it.paymentId == paymentId }.sortedBy { it.no }

    fun statusOf(p: Purchase): PurchaseStatus = purchaseStatus(p, payments, installments)

    fun savePurchase(p: Purchase): String? {
        val s = store ?: return null
        return if (p.id.isEmpty()) {
            val ref = s.buildPurchases.document()
            ref.set(PurchaseMapping.purchaseMap(p.copy(createdBy = memberId, createdAt = System.currentTimeMillis())))
            ref.id
        } else {
            s.buildPurchases.document(p.id).set(PurchaseMapping.purchaseMap(p))
            p.id
        }
    }

    fun setDelivered(p: Purchase, delivered: Boolean) {
        store?.buildPurchases?.document(p.id)?.update("delivered", delivered)
    }

    fun deletePurchase(p: Purchase) {
        val s = store ?: return
        val batch = s.batch()
        addPurchaseDeletes(batch, s, p)
        batch.commit()
        Photos.deleteFor(s, listOf(p.id))
    }

    private fun addPurchaseDeletes(batch: WriteBatch, s: FamilyStore, p: Purchase) {
        payments.filter { it.purchaseId == p.id }.forEach { batch.delete(s.buildPayments.document(it.id)) }
        installments.filter { it.purchaseId == p.id }.forEach { batch.delete(s.buildInstallments.document(it.id)) }
        batch.delete(s.buildPurchases.document(p.id))
    }

    // ---------- Ödemeler ve borçlar ----------

    /**
     * Ödeme ekler. Borç ise [plan] (tutar, vade) listesine göre taksitleri de oluşturur.
     */
    fun addPayment(payment: Payment, plan: List<Pair<Double, Long?>>) {
        val s = store ?: return
        val batch = s.batch()
        val ref = s.buildPayments.document()
        val purchase = purchases.firstOrNull { it.id == payment.purchaseId }
        batch.set(ref, PurchaseMapping.paymentMap(payment.copy(createdBy = memberId, createdAt = System.currentTimeMillis())))
        if (payment.method == PayMethod.DEBT) {
            plan.forEachIndexed { i, (amount, due) ->
                batch.set(
                    s.buildInstallments.document(),
                    PurchaseMapping.installmentMap(
                        Installment(
                            paymentId = ref.id,
                            purchaseId = payment.purchaseId,
                            no = i + 1,
                            count = plan.size,
                            amount = amount,
                            dueDate = due,
                            creditor = payment.creditor,
                            title = purchase?.let { itemName(it.itemId) } ?: "",
                            debtType = payment.debtType ?: DebtType.DEFERRED,
                        )
                    ),
                )
            }
        }
        batch.commit()
    }

    fun deletePayment(payment: Payment) {
        val s = store ?: return
        val batch = s.batch()
        installments.filter { it.paymentId == payment.id }.forEach { batch.delete(s.buildInstallments.document(it.id)) }
        batch.delete(s.buildPayments.document(payment.id))
        batch.commit()
    }

    /** Taksitin tutarını/vadesini/ödendi bilgisini günceller; borcun toplamını taksitlere göre yeniler. */
    fun saveInstallment(inst: Installment) {
        val s = store ?: return
        val batch = s.batch()
        batch.set(s.buildInstallments.document(inst.id), PurchaseMapping.installmentMap(inst))
        val newTotal = installments.filter { it.paymentId == inst.paymentId }
            .sumOf { if (it.id == inst.id) inst.amount else it.amount }
        batch.update(s.buildPayments.document(inst.paymentId), "amount", Math.round(newTotal * 100) / 100.0)
        batch.commit()
    }

    fun setInstallmentPaid(inst: Installment, paid: Boolean) {
        store?.buildInstallments?.document(inst.id)?.update(
            mapOf("paid" to paid, "paidDate" to if (paid) System.currentTimeMillis() else null)
        )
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
