package com.yapilacaklar.app.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.yapilacaklar.app.data.AppDatabase
import com.yapilacaklar.app.data.Category
import com.yapilacaklar.app.data.ShoppingItem
import com.yapilacaklar.app.data.Task
import com.yapilacaklar.app.reminder.ReminderScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val context: Context get() = getApplication()

    var tasks by mutableStateOf(emptyList<Task>())
        private set
    var categories by mutableStateOf(emptyList<Category>())
        private set
    var shopping by mutableStateOf(emptyList<ShoppingItem>())
        private set

    init {
        refresh()
    }

    private fun refresh() {
        tasks = db.tasks()
        categories = db.categories()
        shopping = db.shoppingItems()
    }

    fun categoryOf(task: Task): Category? = categories.firstOrNull { it.id == task.categoryId }

    // ---------- Yapılacaklar ----------

    fun saveTask(task: Task): Task {
        val id = db.saveTask(task)
        val saved = task.copy(id = id)
        ReminderScheduler.schedule(context, saved)
        refresh()
        return saved
    }

    fun toggleDone(task: Task) = saveTask(task.copy(done = !task.done))

    fun deleteTask(task: Task) {
        ReminderScheduler.cancel(context, task.id)
        db.deleteTask(task.id)
        refresh()
    }

    fun deleteDoneTasks() {
        db.deleteDoneTasks().forEach { ReminderScheduler.cancel(context, it) }
        refresh()
    }

    // ---------- Kategoriler ----------

    fun addCategory(name: String, color: Long) {
        db.addCategory(name.trim(), color)
        refresh()
    }

    fun updateCategory(category: Category) {
        db.updateCategory(category.copy(name = category.name.trim()))
        refresh()
    }

    fun deleteCategory(category: Category) {
        db.deleteCategory(category.id)
        refresh()
    }

    // ---------- Alışveriş ----------

    fun addShoppingItem(name: String, quantity: String) {
        db.saveShoppingItem(ShoppingItem(name = name.trim(), quantity = quantity.trim()))
        refresh()
    }

    fun toggleBought(item: ShoppingItem) {
        db.saveShoppingItem(item.copy(bought = !item.bought))
        refresh()
    }

    fun deleteShoppingItem(item: ShoppingItem) {
        db.deleteShoppingItem(item.id)
        refresh()
    }

    fun deleteBoughtItems() {
        db.deleteBoughtItems()
        refresh()
    }

    fun deleteAllShoppingItems() {
        db.deleteAllShoppingItems()
        refresh()
    }
}

private val dateTimeFormat = SimpleDateFormat("d MMMM yyyy EEEE, HH:mm", Locale.forLanguageTag("tr-TR"))

fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

/** Telefonun takvim uygulamasını, bilgileri doldurulmuş yeni etkinlik ekranıyla açar. */
fun addToPhoneCalendar(context: Context, task: Task) {
    val begin = task.dueAt ?: System.currentTimeMillis()
    val intent = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 60 * 60 * 1000L)
        .putExtra(CalendarContract.Events.TITLE, task.title)
        .putExtra(CalendarContract.Events.DESCRIPTION, task.note)
        .putExtra(CalendarContract.Events.HAS_ALARM, 1)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Telefonda takvim uygulaması bulunamadı", Toast.LENGTH_LONG).show()
    }
}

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
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Listeyi paylaş"))
}
