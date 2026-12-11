package com.yapilacaklar.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.yapilacaklar.app.data.Category
import com.yapilacaklar.app.data.CategoryColors
import com.yapilacaklar.app.data.DefaultCategories
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.LegacyDatabase
import com.yapilacaklar.app.data.Member
import com.yapilacaklar.app.data.Prefs
import com.yapilacaklar.app.data.PurchaseMapping
import com.yapilacaklar.app.data.ShoppingItem
import com.yapilacaklar.app.data.Task
import com.yapilacaklar.app.data.sortTasks
import com.yapilacaklar.app.reminder.ReminderScheduler
import com.yapilacaklar.app.sync.InstallmentReminders
import com.yapilacaklar.app.sync.SyncWorker
import com.yapilacaklar.app.sync.TaskSync
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val context: Context get() = getApplication()
    private var store: FamilyStore? = null
    private val listeners = mutableListOf<ListenerRegistration>()

    var familyCode by mutableStateOf(prefs.familyCode)
        private set
    var memberId by mutableStateOf(prefs.memberId ?: "")
        private set
    var myName by mutableStateOf(prefs.myName)
        private set

    var tasks by mutableStateOf(emptyList<Task>())
        private set
    var categories by mutableStateOf(emptyList<Category>())
        private set
    var shopping by mutableStateOf(emptyList<ShoppingItem>())
        private set
    var members by mutableStateOf(emptyList<Member>())
        private set

    /** Kurulum ekranındaki işlem sürüyor mu? */
    var busy by mutableStateOf(false)
        private set
    /** Kullanıcıya gösterilecek hata mesajı. */
    var error by mutableStateOf<String?>(null)

    init {
        val code = familyCode
        if (code != null && memberId.isNotEmpty()) {
            viewModelScope.launch {
                try {
                    FamilyStore.signIn()
                } catch (e: Exception) {
                    // İnternet yoksa da Firestore'un telefondaki kopyası okunabilir;
                    // oturum bağlantı gelince açılır.
                }
                startListening(code)
            }
            SyncWorker.schedule(context)
        }
    }

    override fun onCleared() {
        listeners.forEach { it.remove() }
    }

    fun memberName(id: String): String =
        if (id.isEmpty()) "Herkes" else members.firstOrNull { it.id == id }?.name ?: "?"

    fun categoryOf(task: Task): Category? = categories.firstOrNull { it.id == task.categoryId }

    // ---------- Kurulum ----------

    fun createFamily(name: String) = setup(name, null)

    fun joinFamily(name: String, code: String) = setup(name, FamilyStore.normalizeCode(code))

    private fun setup(name: String, joinCode: String?) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            error = "Lütfen adınızı yazın"
            return
        }
        if (joinCode != null && joinCode.length != 10) {
            error = "Kod 10 karakter olmalı (ör. ABCDE-FGH23)"
            return
        }
        busy = true
        error = null
        viewModelScope.launch {
            try {
                FamilyStore.signIn()
                val code = joinCode ?: FamilyStore.newCode()
                val s = FamilyStore(code)
                if (joinCode == null) {
                    s.family.set(mapOf("createdAt" to System.currentTimeMillis())).await()
                } else if (!s.family.get().await().exists()) {
                    error = "Bu kodla bir liste bulunamadı. Kodu kontrol edin."
                    return@launch
                }

                // Aynı isimle daha önce katılındıysa (ör. uygulama yeniden kuruldu) o üyelik kullanılır.
                val existing = s.members.get().await().documents
                    .mapNotNull { FamilyStore.memberFrom(it) }
                    .firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                val id = existing?.id ?: s.members.document().id
                s.members.document(id).set(mapOf("name" to cleanName)).await()

                prefs.myName = cleanName
                prefs.memberId = id
                prefs.firstSyncDone = false
                prefs.knownTaskIds = emptySet()

                importLegacy(s, id)
                if (s.categories.get().await().isEmpty) {
                    val batch = s.batch()
                    DefaultCategories.forEachIndexed { i, n ->
                        batch.set(s.categories.document(), FamilyStore.categoryMap(n, CategoryColors[i % CategoryColors.size]))
                    }
                    batch.commit().await()
                }

                prefs.familyCode = code
                myName = cleanName
                memberId = id
                familyCode = code
                startListening(code)
                SyncWorker.schedule(context)
            } catch (e: FirebaseFirestoreException) {
                error = when (e.code) {
                    FirebaseFirestoreException.Code.UNAVAILABLE -> "İnternet bağlantısı gerekli. Bağlantınızı kontrol edip tekrar deneyin."
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Erişim reddedildi. Firebase kurallarını kontrol edin."
                    else -> "Bir hata oluştu: ${e.message}"
                }
            } catch (e: Exception) {
                error = "Bağlanılamadı: ${e.message ?: "internet bağlantısını kontrol edin"}"
            } finally {
                busy = false
            }
        }
    }

    /** İlk sürümde telefona kaydedilmiş işleri ve alışveriş listesini ortak listeye bir kez aktarır. */
    private suspend fun importLegacy(s: FamilyStore, me: String) {
        if (prefs.legacyMigrated) return
        val legacy = LegacyDatabase.read(context)
        if (legacy == null) {
            prefs.legacyMigrated = true
            return
        }
        val familyCats = s.categories.get().await().documents
            .mapNotNull { FamilyStore.categoryFrom(it) }
            .associate { it.name.lowercase() to it.id }
            .toMutableMap()
        val batch = s.batch()
        val idMap = mutableMapOf<Long, String>()
        for (c in legacy.categories) {
            val key = c.name.lowercase()
            val found = familyCats[key]
            if (found != null) {
                idMap[c.id] = found
            } else {
                val ref = s.categories.document()
                batch.set(ref, FamilyStore.categoryMap(c.name, c.color))
                idMap[c.id] = ref.id
                familyCats[key] = ref.id
            }
        }
        for (t in legacy.tasks) {
            batch.set(
                s.tasks.document(),
                FamilyStore.taskMap(
                    Task(
                        title = t.title, note = t.note, dueAt = t.dueAt,
                        categoryId = t.categoryId?.let { idMap[it] },
                        done = t.done, remind = t.remind,
                        assignee = me, createdBy = me, createdAt = t.createdAt,
                    )
                ),
            )
        }
        for (i in legacy.items) {
            batch.set(
                s.shopping.document(),
                FamilyStore.itemMap(ShoppingItem(name = i.name, quantity = i.quantity, bought = i.bought, addedBy = me, createdAt = i.createdAt)),
            )
        }
        batch.commit().await()
        prefs.legacyMigrated = true
    }

    private fun startListening(code: String) {
        listeners.forEach { it.remove() }
        listeners.clear()
        val s = FamilyStore(code)
        store = s
        listeners += s.tasks.addSnapshotListener { snap, e ->
            if (e != null) {
                error = "Liste okunamadı: ${e.message}"
                return@addSnapshotListener
            }
            if (snap == null) return@addSnapshotListener
            tasks = sortTasks(snap.documents.mapNotNull { FamilyStore.taskFrom(it) })
            TaskSync.apply(context, tasks, members, fromServer = !snap.metadata.isFromCache)
        }
        listeners += s.categories.addSnapshotListener { snap, _ ->
            if (snap != null) {
                categories = snap.documents.mapNotNull { FamilyStore.categoryFrom(it) }
                    .sortedBy { it.name.lowercase() }
            }
        }
        listeners += s.shopping.addSnapshotListener { snap, _ ->
            if (snap != null) {
                shopping = snap.documents.mapNotNull { FamilyStore.itemFrom(it) }
                    .sortedWith(compareBy<ShoppingItem> { it.bought }.thenByDescending { it.createdAt })
            }
        }
        // Borç vadesi bildirimleri, İnşaat sekmesi açılmasa da kurulsun diye burada dinlenir.
        listeners += s.buildInstallments.addSnapshotListener { snap, _ ->
            if (snap != null) {
                InstallmentReminders.apply(context, snap.documents.mapNotNull { PurchaseMapping.installmentFrom(it) })
            }
        }
        listeners += s.members.addSnapshotListener { snap, _ ->
            if (snap != null) {
                members = snap.documents.mapNotNull { FamilyStore.memberFrom(it) }.sortedBy { it.name.lowercase() }
            }
        }
    }

    /** Uygulama öne geldiğinde (ör. takvim izni verildikten sonra) eşitlemeyi yeniden uygular. */
    fun resync() {
        if (familyCode != null) TaskSync.apply(context, tasks, members, fromServer = false)
    }

    fun rename(name: String) {
        val clean = name.trim()
        val s = store ?: return
        if (clean.isEmpty() || memberId.isEmpty()) return
        s.members.document(memberId).set(mapOf("name" to clean))
        prefs.myName = clean
        myName = clean
    }

    fun leaveFamily() {
        listeners.forEach { it.remove() }
        listeners.clear()
        tasks.forEach { ReminderScheduler.cancel(context, it.id) }
        InstallmentReminders.apply(context, emptyList())
        SyncWorker.cancel(context)
        prefs.clearFamily()
        store = null
        tasks = emptyList()
        categories = emptyList()
        shopping = emptyList()
        members = emptyList()
        memberId = ""
        familyCode = null
    }

    // ---------- Yapılacaklar ----------

    fun saveTask(task: Task) {
        val s = store ?: return
        if (task.id.isEmpty()) {
            s.tasks.document().set(FamilyStore.taskMap(task.copy(createdBy = memberId, createdAt = System.currentTimeMillis())))
        } else {
            s.tasks.document(task.id).set(FamilyStore.taskMap(task))
        }
    }

    fun toggleDone(task: Task) {
        store?.tasks?.document(task.id)?.update("done", !task.done)
    }

    fun deleteTask(task: Task) {
        store?.tasks?.document(task.id)?.delete()
    }

    fun deleteDoneTasks() {
        val s = store ?: return
        val batch = s.batch()
        tasks.filter { it.done }.forEach { batch.delete(s.tasks.document(it.id)) }
        batch.commit()
    }

    // ---------- Kategoriler ----------

    fun addCategory(name: String, color: Long) {
        store?.categories?.document()?.set(FamilyStore.categoryMap(name.trim(), color))
    }

    fun updateCategory(category: Category) {
        store?.categories?.document(category.id)?.set(FamilyStore.categoryMap(category.name.trim(), category.color))
    }

    fun deleteCategory(category: Category) {
        val s = store ?: return
        val batch = s.batch()
        tasks.filter { it.categoryId == category.id }.forEach {
            batch.update(s.tasks.document(it.id), "categoryId", null)
        }
        batch.delete(s.categories.document(category.id))
        batch.commit()
    }

    // ---------- Alışveriş ----------

    fun addShoppingItem(name: String, quantity: String) {
        store?.shopping?.document()?.set(
            FamilyStore.itemMap(ShoppingItem(name = name.trim(), quantity = quantity.trim(), addedBy = memberId))
        )
    }

    fun toggleBought(item: ShoppingItem) {
        store?.shopping?.document(item.id)?.update("bought", !item.bought)
    }

    fun deleteShoppingItem(item: ShoppingItem) {
        store?.shopping?.document(item.id)?.delete()
    }

    fun deleteBoughtItems() {
        val s = store ?: return
        val batch = s.batch()
        shopping.filter { it.bought }.forEach { batch.delete(s.shopping.document(it.id)) }
        batch.commit()
    }

    fun deleteAllShoppingItems() {
        val s = store ?: return
        val batch = s.batch()
        shopping.forEach { batch.delete(s.shopping.document(it.id)) }
        batch.commit()
    }
}

private val dateTimeFormat = SimpleDateFormat("d MMMM yyyy EEEE, HH:mm", Locale.forLanguageTag("tr-TR"))

fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

/** Alışveriş listesini başka bir uygulamayla (WhatsApp, SMS vb.) paylaşır. */
fun shareShoppingList(context: Context, items: List<ShoppingItem>) {
    val text = buildString {
        appendLine("Alışveriş listesi:")
        items.filter { !it.bought }.forEach { item ->
            append("• ").append(item.name)
            if (item.quantity.isNotBlank()) append(" (").append(item.quantity).append(")")
            appendLine()
        }
    }
    shareText(context, text)
}

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
