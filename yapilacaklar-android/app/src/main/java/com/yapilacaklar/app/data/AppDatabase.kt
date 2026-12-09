package com.yapilacaklar.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Tüm veriler telefonda yerel bir SQLite veritabanında tutulur.
 * İnternet bağlantısı veya hesap gerekmez.
 */
class AppDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "yapilacaklar.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE categories(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                color INTEGER NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE tasks(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                due_at INTEGER,
                category_id INTEGER REFERENCES categories(id) ON DELETE SET NULL,
                done INTEGER NOT NULL DEFAULT 0,
                remind INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE shopping(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                quantity TEXT NOT NULL DEFAULT '',
                bought INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL)"""
        )
        val defaults = listOf("Genel", "İş", "Ev", "Sağlık", "Ödemeler")
        defaults.forEachIndexed { i, name ->
            db.insert("categories", null, ContentValues().apply {
                put("name", name)
                put("color", CategoryColors[i % CategoryColors.size])
            })
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // İlk sürüm; ileride şema değişirse burada taşınır.
    }

    // ---------- Kategoriler ----------

    fun categories(): List<Category> =
        readableDatabase.rawQuery("SELECT id, name, color FROM categories ORDER BY name COLLATE NOCASE", null)
            .use { c -> c.map { Category(it.getLong(0), it.getString(1), it.getLong(2)) } }

    fun addCategory(name: String, color: Long): Long =
        writableDatabase.insert("categories", null, ContentValues().apply {
            put("name", name)
            put("color", color)
        })

    fun updateCategory(category: Category) {
        writableDatabase.update("categories", ContentValues().apply {
            put("name", category.name)
            put("color", category.color)
        }, "id = ?", arrayOf(category.id.toString()))
    }

    fun deleteCategory(id: Long) {
        writableDatabase.delete("categories", "id = ?", arrayOf(id.toString()))
    }

    // ---------- Yapılacaklar ----------

    fun tasks(): List<Task> =
        readableDatabase.rawQuery(
            """SELECT id, title, note, due_at, category_id, done, remind, created_at FROM tasks
               ORDER BY done ASC, CASE WHEN due_at IS NULL THEN 1 ELSE 0 END, due_at ASC, created_at DESC""",
            null
        ).use { c -> c.map { it.toTask() } }

    fun task(id: Long): Task? =
        readableDatabase.rawQuery(
            "SELECT id, title, note, due_at, category_id, done, remind, created_at FROM tasks WHERE id = ?",
            arrayOf(id.toString())
        ).use { c -> if (c.moveToFirst()) c.toTask() else null }

    fun saveTask(task: Task): Long {
        val values = ContentValues().apply {
            put("title", task.title)
            put("note", task.note)
            if (task.dueAt != null) put("due_at", task.dueAt) else putNull("due_at")
            if (task.categoryId != null) put("category_id", task.categoryId) else putNull("category_id")
            put("done", if (task.done) 1 else 0)
            put("remind", if (task.remind) 1 else 0)
            put("created_at", task.createdAt)
        }
        return if (task.id == 0L) {
            writableDatabase.insert("tasks", null, values)
        } else {
            writableDatabase.update("tasks", values, "id = ?", arrayOf(task.id.toString()))
            task.id
        }
    }

    fun deleteTask(id: Long) {
        writableDatabase.delete("tasks", "id = ?", arrayOf(id.toString()))
    }

    fun deleteDoneTasks(): List<Long> {
        val ids = readableDatabase.rawQuery("SELECT id FROM tasks WHERE done = 1", null)
            .use { c -> c.map { it.getLong(0) } }
        writableDatabase.delete("tasks", "done = 1", null)
        return ids
    }

    // ---------- Alışveriş listesi ----------

    fun shoppingItems(): List<ShoppingItem> =
        readableDatabase.rawQuery(
            "SELECT id, name, quantity, bought, created_at FROM shopping ORDER BY bought ASC, created_at DESC",
            null
        ).use { c ->
            c.map { ShoppingItem(it.getLong(0), it.getString(1), it.getString(2), it.getInt(3) == 1, it.getLong(4)) }
        }

    fun saveShoppingItem(item: ShoppingItem): Long {
        val values = ContentValues().apply {
            put("name", item.name)
            put("quantity", item.quantity)
            put("bought", if (item.bought) 1 else 0)
            put("created_at", item.createdAt)
        }
        return if (item.id == 0L) {
            writableDatabase.insert("shopping", null, values)
        } else {
            writableDatabase.update("shopping", values, "id = ?", arrayOf(item.id.toString()))
            item.id
        }
    }

    fun deleteShoppingItem(id: Long) {
        writableDatabase.delete("shopping", "id = ?", arrayOf(id.toString()))
    }

    fun deleteBoughtItems() {
        writableDatabase.delete("shopping", "bought = 1", null)
    }

    fun deleteAllShoppingItems() {
        writableDatabase.delete("shopping", null, null)
    }

    private fun Cursor.toTask() = Task(
        id = getLong(0),
        title = getString(1),
        note = getString(2),
        dueAt = if (isNull(3)) null else getLong(3),
        categoryId = if (isNull(4)) null else getLong(4),
        done = getInt(5) == 1,
        remind = getInt(6) == 1,
        createdAt = getLong(7),
    )

    private inline fun <T> Cursor.map(transform: (Cursor) -> T): List<T> {
        val out = ArrayList<T>(count)
        while (moveToNext()) out.add(transform(this))
        return out
    }

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: AppDatabase(context).also { instance = it }
            }
    }
}
