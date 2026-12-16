package dev.tiago.tankoreader.data.library

/**
 * Human path of a root folder for "Pastas da biblioteca": "Armazenamento interno › Livros › Mangá",
 * "Cartão SD › Quadrinhos › HQ" (mockups 12a–13b). Built from the tree document id of the
 * external storage provider ("primary:Livros/Mangá", "1A2B-3C4D:Quadrinhos/HQ"); any other
 * provider shows only the folder name.
 */
class StoragePathLabel(
    private val internalStorage: String,
    private val sdCard: String,
) {
    fun build(authority: String?, treeDocumentId: String?, displayName: String): String {
        if (authority != EXTERNAL_STORAGE_AUTHORITY || treeDocumentId == null) return displayName
        val volume = treeDocumentId.substringBefore(':', missingDelimiterValue = "")
        val path = treeDocumentId.substringAfter(':', missingDelimiterValue = "")
        val volumeLabel = when {
            volume == "primary" -> internalStorage
            volume == "home" -> return join(listOf(internalStorage, "Documents") + segments(path), displayName)
            volume.matches(SD_VOLUME) -> sdCard
            else -> return displayName
        }
        return join(listOf(volumeLabel) + segments(path), displayName)
    }

    private fun segments(path: String) = path.split('/').filter { it.isNotBlank() }

    private fun join(parts: List<String>, fallback: String) =
        if (parts.isEmpty()) fallback else parts.joinToString(SEPARATOR)

    companion object {
        const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
        const val SEPARATOR = " › "
        private val SD_VOLUME = Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")
    }
}
