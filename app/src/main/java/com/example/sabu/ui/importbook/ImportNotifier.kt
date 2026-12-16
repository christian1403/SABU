package com.example.sabu.ui.importbook

fun interface ImportNotifier {
    fun onImportFinished(summary: ImportSummary)

    companion object {
        val None = ImportNotifier { }
    }
}

data class ImportNotificationText(val title: String, val body: String)

fun importNotificationText(summary: ImportSummary): ImportNotificationText? {
    val added = summary.added
    val notAdded = summary.notAddedCount
    val failed = summary.failed
    return when {
        added.isEmpty() && failed.isEmpty() -> null
        added.isEmpty() -> {
            val single = failed.singleOrNull()
            ImportNotificationText(
                title = "Impor gagal",
                body = if (single != null && notAdded == 1) "“${single.first.name}”: ${single.second}"
                else "Tidak ada buku yang ditambahkan. Buka SABU untuk melihat detailnya.",
            )
        }
        added.size == 1 && notAdded == 0 ->
            ImportNotificationText("Buku masuk ke Pustaka", "“${added.single().title}” siap dibaca.")
        notAdded == 0 ->
            ImportNotificationText("Impor selesai", "${added.size} buku ditambahkan ke Pustaka.")
        else ->
            ImportNotificationText("Impor selesai", "${added.size} buku ditambahkan, $notAdded dilewati.")
    }
}
