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
import com.yapilacaklar.app.data.Installment
import com.yapilacaklar.app.data.LifeMapping
import com.yapilacaklar.app.data.MealEntry
import com.yapilacaklar.app.data.MealSlot
import com.yapilacaklar.app.data.Recipe
import com.yapilacaklar.app.data.SampleRecipes
import com.yapilacaklar.app.data.mealId
import com.yapilacaklar.app.data.splitQuantity
import com.yapilacaklar.app.sync.SheetsBackup
import com.yapilacaklar.app.data.LegacyDatabase
import com.yapilacaklar.app.data.Member
import com.yapilacaklar.app.data.Prefs
import com.yapilacaklar.app.data.PurchaseMapping
import com.yapilacaklar.app.data.ShoppingItem
import com.yapilacaklar.app.data.Task
import com.yapilacaklar.app.data.sortTasks
import com.yapilacaklar.app.reminder.ReminderScheduler
import com.yapilacaklar.app.sync.InstallmentReminders
import com.yapilacaklar.app.sync.Photos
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
    var installments by mutableStateOf(emptyList<Installment>())
        private set
    var recipes by mutableStateOf(emptyList<Recipe>())
        private set
    /** Yemek planı: id ("yyyy-MM-dd_öğün") -> kayıt */
    var meals by mutableStateOf(emptyMap<String, MealEntry>())
        private set
    /** Google Sheets yedeği ayarı (ortak). */
    var sheetsUrl by mutableStateOf("")
        private set
    var lastBackupAt by mutableStateOf(0L)
        private set
    var backupBusy by mutableStateOf(false)
        private set
    var backupMessage by mutableStateOf<String?>(null)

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
                installments = snap.documents.mapNotNull { PurchaseMapping.installmentFrom(it) }
                InstallmentReminders.apply(context, installments)
            }
        }
        listeners += s.recipes.addSnapshotListener { snap, _ ->
            if (snap != null) {
                recipes = snap.documents.mapNotNull { LifeMapping.recipeFrom(it) }.sortedBy { it.name.lowercase() }
            }
        }
        listeners += s.mealPlan.addSnapshotListener { snap, _ ->
            if (snap != null) meals = snap.documents.mapNotNull { LifeMapping.mealFrom(it) }.associateBy { it.id }
        }
        listeners += s.settings.document(SheetsBackup.DOC).addSnapshotListener { snap, _ ->
            if (snap != null) {
                sheetsUrl = snap.getString("url") ?: ""
                lastBackupAt = snap.getLong("lastBackupAt") ?: 0L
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
        installments = emptyList()
        recipes = emptyList()
        meals = emptyMap()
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
        val s = store ?: return
        s.tasks.document(task.id).delete()
        Photos.deleteFor(s, listOf(task.id))
    }

    fun deleteDoneTasks() {
        val s = store ?: return
        val batch = s.batch()
        val done = tasks.filter { it.done }
        done.forEach { batch.delete(s.tasks.document(it.id)) }
        batch.commit()
        Photos.deleteFor(s, done.map { it.id })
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

    fun updateShoppingItem(item: ShoppingItem, name: String, quantity: String) {
        if (name.isBlank()) return
        store?.shopping?.document(item.id)?.update(mapOf("name" to name.trim(), "quantity" to quantity.trim()))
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

    /** Birden çok ürünü ekler; listede alınmamış olarak zaten bulunanları atlar. Eklenen sayısını döner. */
    fun addShoppingItems(items: List<Pair<String, String>>): Int {
        val s = store ?: return 0
        val existing = shopping.filter { !it.bought }.map { it.name.lowercase() }.toMutableSet()
        val batch = s.batch()
        var added = 0
        items.forEach { (name, qty) ->
            val key = name.trim().lowercase()
            if (key.isEmpty() || key in existing) return@forEach
            existing += key
            batch.set(
                s.shopping.document(),
                FamilyStore.itemMap(ShoppingItem(name = name.trim(), quantity = qty.trim(), addedBy = memberId)),
            )
            added++
        }
        if (added > 0) batch.commit()
        return added
    }

    fun deleteAllShoppingItems() {
        val s = store ?: return
        val batch = s.batch()
        shopping.forEach { batch.delete(s.shopping.document(it.id)) }
        batch.commit()
    }

    // ---------- Tarifler ve yemek planı ----------

    fun saveRecipe(r: Recipe) {
        val s = store ?: return
        if (r.id.isEmpty()) {
            s.recipes.document().set(LifeMapping.recipeMap(r.copy(createdBy = memberId, createdAt = System.currentTimeMillis())))
        } else {
            s.recipes.document(r.id).set(LifeMapping.recipeMap(r))
        }
    }

    fun deleteRecipe(r: Recipe) {
        val s = store ?: return
        val batch = s.batch()
        batch.delete(s.recipes.document(r.id))
        meals.values.filter { it.recipeId == r.id }.forEach { batch.delete(s.mealPlan.document(it.id)) }
        batch.commit()
    }

    /** Örnek tarifleri ekler (aynı adla kayıtlı olanlar atlanır). */
    fun addSampleRecipes(): Int {
        val s = store ?: return 0
        val have = recipes.map { it.name.lowercase() }.toSet()
        val batch = s.batch()
        var n = 0
        SampleRecipes.filter { it.name.lowercase() !in have }.forEach {
            batch.set(s.recipes.document(), LifeMapping.recipeMap(it.copy(createdBy = memberId, createdAt = System.currentTimeMillis())))
            n++
        }
        if (n > 0) batch.commit()
        return n
    }

    fun setMeal(day: Long, slot: MealSlot, recipeId: String?, text: String) {
        val s = store ?: return
        val entry = MealEntry(day = day, slot = slot, recipeId = recipeId, text = text.trim(), createdBy = memberId)
        if (recipeId == null && entry.text.isEmpty()) {
            s.mealPlan.document(entry.id).delete()
        } else {
            s.mealPlan.document(entry.id).set(LifeMapping.mealMap(entry))
        }
    }

    fun recipe(id: String?): Recipe? = id?.let { rid -> recipes.firstOrNull { it.id == rid } }

    fun mealTitle(m: MealEntry): String = recipe(m.recipeId)?.name ?: m.text

    /** Verilen günlerdeki planlı yemeklerin malzemelerini alışveriş listesine ekler. */
    fun addMealIngredientsToShopping(days: List<Long>): Int {
        val ids = days.flatMap { d -> MealSlot.entries.map { mealId(d, it) } }.toSet()
        val lines = meals.values.filter { it.id in ids }.mapNotNull { recipe(it.recipeId) }
            .flatMap { it.ingredients }
            .map { splitQuantity(it) }
            .filter { (name, _) -> name.lowercase() !in PantryStaples }
        return addShoppingItems(lines)
    }

    // ---------- Google Sheets yedeği ----------

    fun saveSheetsUrl(url: String) {
        store?.settings?.document(SheetsBackup.DOC)?.set(mapOf("url" to url.trim()), com.google.firebase.firestore.SetOptions.merge())
    }

    fun backupNow() {
        val s = store ?: return
        val code = familyCode ?: return
        if (sheetsUrl.isBlank() || backupBusy) return
        backupBusy = true
        backupMessage = null
        viewModelScope.launch {
            backupMessage = try {
                SheetsBackup.run(s, code, sheetsUrl)
                "Yedek alındı."
            } catch (e: Exception) {
                "Yedek alınamadı: ${e.message}"
            } finally {
                backupBusy = false
            }
        }
    }
}

/** Alışveriş listesine eklenmeyen, evde hep bulunan malzemeler. */
private val PantryStaples = setOf("tuz", "su", "sıcak su", "karabiber")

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
