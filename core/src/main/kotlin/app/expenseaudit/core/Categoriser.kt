package app.expenseaudit.core

/** Picks a category from the description. Higher priority wins, then the longer keyword. */
class Categoriser(rules: List<CategoryRule>) {
    private val ordered = rules
        .filter { it.keyword.isNotBlank() }
        .sortedWith(compareByDescending<CategoryRule> { it.priority }.thenByDescending { it.keyword.length })
        .map { it to keyPattern(it.keyword) }

    fun categorise(description: String): Long? {
        val words = normalizeWords(description)
        return ordered.firstOrNull { (_, key) -> words.contains(key) }?.first?.categoryId
    }

    private fun keyPattern(keyword: String): String {
        val exact = keyword.endsWith(" ")
        val core = normalizeWords(keyword).trim()
        return if (exact) " $core " else " $core"
    }
}
