package com.yapilacaklar.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

/**
 * Ortak liste Firebase Firestore'da tutulur:
 *
 * families/{kod}                 – aile kaydı
 * families/{kod}/members/{id}    – üyeler (isimleri)
 * families/{kod}/categories/{id}
 * families/{kod}/tasks/{id}
 * families/{kod}/shopping/{id}
 * families/{kod}/buildItems/{id}   – inşaat kalemleri
 * families/{kod}/buildQuotes/{id}  – kalemlere verilen fiyat teklifleri
 * families/{kod}/buildPurchases/{id}, buildPayments/{id}, buildInstallments/{id}
 *                                  – satın almalar, ödemeler, borç vadeleri
 * families/{kod}/metalTxns/{id}, metalPrices/{key}, priceAlarms/{id}
 *                                  – altın/gümüş alış-satışları, banka fiyatları, fiyat alarmları
 * families/{kod}/recipes/{id}, mealPlan/{gün_öğün} – tarifler ve yemek planı
 * families/{kod}/photos/{id}       – işlere / inşaat kayıtlarına eklenen fotoğraflar
 * families/{kod}/settings/{ad}     – ortak ayarlar (ör. Google Sheets yedeği)
 * families/{kod}/gameResults/{gün_oyun_üye} – bulmaca sonuçları (eşle karşılaştırma)
 *
 * Firestore telefonda bir kopya tutar; internet yokken de okunur/yazılır,
 * bağlantı gelince eşitlenir.
 */
class FamilyStore(val code: String) {
    private val db = FirebaseFirestore.getInstance()
    val family = db.collection("families").document(code)
    val members = family.collection("members")
    val categories = family.collection("categories")
    val tasks = family.collection("tasks")
    val shopping = family.collection("shopping")
    val buildItems = family.collection("buildItems")
    val buildQuotes = family.collection("buildQuotes")
    val buildPurchases = family.collection("buildPurchases")
    val buildPayments = family.collection("buildPayments")
    val buildInstallments = family.collection("buildInstallments")
    val metalTxns = family.collection("metalTxns")
    val metalPrices = family.collection("metalPrices")
    val priceAlarms = family.collection("priceAlarms")
    val recipes = family.collection("recipes")
    val mealPlan = family.collection("mealPlan")
    val photos = family.collection("photos")
    val settings = family.collection("settings")
    val gameResults = family.collection("gameResults")
    val connect4 = family.collection("connect4")

    fun batch() = db.batch()
    fun <T> transaction(f: com.google.firebase.firestore.Transaction.Function<T>) = db.runTransaction(f)

    companion object {
        private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        /** 10 karakterlik, karıştırılması zor harflerden oluşan rastgele kod. */
        fun newCode(): String {
            val rnd = SecureRandom()
            return (1..10).map { ALPHABET[rnd.nextInt(ALPHABET.length)] }.joinToString("")
        }

        fun normalizeCode(input: String): String =
            input.uppercase().filter { it.isLetterOrDigit() }

        fun formatCode(code: String): String =
            if (code.length == 10) code.substring(0, 5) + "-" + code.substring(5) else code

        suspend fun signIn(): String {
            val auth = FirebaseAuth.getInstance()
            auth.currentUser?.let { return it.uid }
            return auth.signInAnonymously().await().user!!.uid
        }

        fun taskFrom(doc: DocumentSnapshot): Task? {
            val title = doc.getString("title") ?: return null
            return Task(
                id = doc.id,
                title = title,
                note = doc.getString("note") ?: "",
                dueAt = doc.getLong("dueAt"),
                categoryId = doc.getString("categoryId"),
                done = doc.getBoolean("done") ?: false,
                remind = doc.getBoolean("remind") ?: true,
                assignee = doc.getString("assignee") ?: "",
                addToCalendar = doc.getBoolean("addToCalendar") ?: false,
                createdBy = doc.getString("createdBy") ?: "",
                createdAt = doc.getLong("createdAt") ?: 0L,
            )
        }

        fun taskMap(t: Task): Map<String, Any?> = mapOf(
            "title" to t.title,
            "note" to t.note,
            "dueAt" to t.dueAt,
            "categoryId" to t.categoryId,
            "done" to t.done,
            "remind" to t.remind,
            "assignee" to t.assignee,
            "addToCalendar" to t.addToCalendar,
            "createdBy" to t.createdBy,
            "createdAt" to t.createdAt,
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        fun categoryFrom(doc: DocumentSnapshot): Category? {
            val name = doc.getString("name") ?: return null
            return Category(doc.id, name, doc.getLong("color") ?: CategoryColors.first())
        }

        fun categoryMap(name: String, color: Long): Map<String, Any> = mapOf("name" to name, "color" to color)

        fun memberFrom(doc: DocumentSnapshot): Member? {
            val name = doc.getString("name") ?: return null
            return Member(doc.id, name)
        }

        fun itemFrom(doc: DocumentSnapshot): ShoppingItem? {
            val name = doc.getString("name") ?: return null
            return ShoppingItem(
                id = doc.id,
                name = name,
                quantity = doc.getString("quantity") ?: "",
                bought = doc.getBoolean("bought") ?: false,
                addedBy = doc.getString("addedBy") ?: "",
                createdAt = doc.getLong("createdAt") ?: 0L,
            )
        }

        fun itemMap(i: ShoppingItem): Map<String, Any> = mapOf(
            "name" to i.name,
            "quantity" to i.quantity,
            "bought" to i.bought,
            "addedBy" to i.addedBy,
            "createdAt" to i.createdAt,
        )
    }
}

fun sortTasks(tasks: List<Task>): List<Task> =
    tasks.sortedWith(
        compareBy<Task> { it.done }
            .thenBy { it.dueAt == null }
            .thenBy { it.dueAt ?: 0L }
            .thenByDescending { it.createdAt }
    )
