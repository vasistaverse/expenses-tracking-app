package app.expenseaudit.importer

import android.content.Context
import android.net.Uri
import app.expenseaudit.core.Csv
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Reads a CSV file you picked with the system file picker. The app never sees other files. */
class CsvImporter(private val context: Context) {
    fun readTable(uri: Uri): List<List<String>> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = input.readBytes()
            require(out.size <= MAX_BYTES) { "That file is larger than 10 MB" }
            out
        } ?: error("Couldn't open that file")
        if (bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            error("That looks like an Excel file. Open it in a spreadsheet app and save it as CSV first.")
        }
        val table = Csv.parse(decode(bytes))
        require(table.isNotEmpty()) { "That file has no rows" }
        return table
    }

    /** UTF-8 first, then Windows-1252, which some bank exports still use. */
    private fun decode(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1252"))
    }

    private companion object { const val MAX_BYTES = 10 * 1024 * 1024 }
}
