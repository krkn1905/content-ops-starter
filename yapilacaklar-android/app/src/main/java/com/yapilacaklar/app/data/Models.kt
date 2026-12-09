package com.yapilacaklar.app.data

data class Category(
    val id: String,
    val name: String,
    val color: Long,
)

data class Member(
    val id: String,
    val name: String,
)

data class Task(
    val id: String = "",
    val title: String,
    val note: String = "",
    /** Zaman (epoch milisaniye), yoksa null. */
    val dueAt: Long? = null,
    val categoryId: String? = null,
    val done: Boolean = false,
    val remind: Boolean = true,
    /** İşi yapacak kişinin üye kimliği; boş ise herkes. */
    val assignee: String = "",
    /** Yapacak kişinin telefon takvimine eklensin mi? */
    val addToCalendar: Boolean = false,
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    /** Bu iş verilen üyeyi ilgilendiriyor mu (ona verilmiş ya da herkese)? */
    fun isFor(memberId: String): Boolean = assignee.isEmpty() || assignee == memberId
}

data class ShoppingItem(
    val id: String = "",
    val name: String,
    val quantity: String = "",
    val bought: Boolean = false,
    val addedBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** Kategoriler için seçilebilir renkler. */
val CategoryColors: List<Long> = listOf(
    0xFF3949AB, 0xFFE53935, 0xFF43A047, 0xFFFB8C00,
    0xFF8E24AA, 0xFF00897B, 0xFF6D4C41, 0xFF546E7A,
)

val DefaultCategories = listOf("Genel", "İş", "Ev", "Sağlık", "Ödemeler")
