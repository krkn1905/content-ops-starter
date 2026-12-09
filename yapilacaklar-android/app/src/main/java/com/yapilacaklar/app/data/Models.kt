package com.yapilacaklar.app.data

data class Category(
    val id: Long,
    val name: String,
    val color: Long,
)

data class Task(
    val id: Long = 0,
    val title: String,
    val note: String = "",
    /** Hatırlatma zamanı (epoch milisaniye), yoksa null. */
    val dueAt: Long? = null,
    val categoryId: Long? = null,
    val done: Boolean = false,
    val remind: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

data class ShoppingItem(
    val id: Long = 0,
    val name: String,
    val quantity: String = "",
    val bought: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Kategoriler için seçilebilir renkler. */
val CategoryColors: List<Long> = listOf(
    0xFF3949AB, 0xFFE53935, 0xFF43A047, 0xFFFB8C00,
    0xFF8E24AA, 0xFF00897B, 0xFF6D4C41, 0xFF546E7A,
)
