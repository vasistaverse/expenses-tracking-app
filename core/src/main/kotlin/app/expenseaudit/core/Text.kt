package app.expenseaudit.core

/** Lower-case words separated by single spaces, with a space at each end, for word-start matching. */
fun normalizeWords(text: String): String =
    " " + text.lowercase().replace(Regex("[^a-z0-9&]+"), " ").trim().replace(Regex("\\s+"), " ") + " "

/** Words of a description without pure numbers (reference numbers, dates), for comparing two descriptions. */
fun meaningfulTokens(text: String): Set<String> =
    normalizeWords(text).trim().split(' ').filter { it.length >= 3 && !it.all(Char::isDigit) }.toSet()
