package app.lootchime.data.model

/** Where store links open. Stored as a short string in settings. */
sealed interface LinkTarget {
    /** Show the "Open with" sheet every time. */
    data object Ask : LinkTarget

    /** A Custom Tab on top of LootChime, served by the default browser. */
    data object InApp : LinkTarget

    /** A specific installed browser app. */
    data class App(val packageName: String) : LinkTarget

    fun encode(): String = when (this) {
        Ask -> "ask"
        InApp -> "inapp"
        is App -> "app:$packageName"
    }

    companion object {
        fun decode(value: String?): LinkTarget = when {
            value == "inapp" -> InApp
            value != null && value.startsWith("app:") -> App(value.removePrefix("app:"))
            else -> Ask
        }
    }
}
