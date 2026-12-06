package app.lootchime.data.model

data class Reminder(
    val id: Int,
    val title: String,
    val note: String,
    val timeMillis: Long,
    val done: Boolean = false,
    val url: String? = null,
)
