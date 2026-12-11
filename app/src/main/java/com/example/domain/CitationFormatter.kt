package com.example.domain

import com.example.domain.model.CitationFormat
import com.example.domain.model.EprintItem

object CitationFormatter {

    fun format(item: EprintItem, format: CitationFormat): String {
        val cleanTitle = item.title.trim().trimEnd('.')
        val year = item.year.ifBlank { "n.d." }
        val authors = item.authors.ifEmpty { listOf("Anonim") }
        val uri = item.uri.ifBlank { "https://rama.unimal.ac.id/id/eprint/${item.eprintId}/" }
        val levelLabel = when {
            item.thesisType.equals("S2", true) || item.thesisType.equals("masters", true) -> "Tesis Magister"
            item.thesisType.equals("D3", true) || item.thesisType.equals("diploma", true) -> "Tugas Akhir Diploma"
            item.itemType.equals("book", true) -> "Buku"
            else -> "Skripsi Sarjana"
        }

        return when (format) {
            CitationFormat.APA -> {
                val apaAuthors = authors.joinToString(", & ") { formatApaAuthor(it) }
                val typeSuffix = if (item.itemType.equals("book", true)) "" else " [$levelLabel, Universitas Malikussaleh]"
                "$apaAuthors ($year). $cleanTitle$typeSuffix. RAMA Universitas Malikussaleh. $uri"
            }
            CitationFormat.IEEE -> {
                val ieeeAuthors = authors.joinToString(", ") { formatIeeeAuthor(it) }
                "$ieeeAuthors, \"$cleanTitle,\" $levelLabel, Universitas Malikussaleh, Lhokseumawe, $year. [Daring]. Tersedia: $uri"
            }
            CitationFormat.BIBTEX -> {
                val entryType = if (item.itemType.equals("book", true)) "book" else "mastersthesis"
                val key = "rama_unimal_${item.eprintId}"
                val authorField = authors.joinToString(" and ")
                buildString {
                    appendLine("@$entryType{$key,")
                    appendLine("  author = {$authorField},")
                    appendLine("  title = {$cleanTitle},")
                    appendLine("  school = {Universitas Malikussaleh},")
                    appendLine("  year = {$year},")
                    if (item.departmentName.isNotBlank()) {
                        appendLine("  note = {${item.departmentName}},")
                    }
                    appendLine("  url = {$uri}")
                    append("}")
                }
            }
            CitationFormat.RIS -> {
                val ty = if (item.itemType.equals("book", true)) "BOOK" else "THES"
                buildString {
                    appendLine("TY  - $ty")
                    authors.forEach { appendLine("AU  - $it") }
                    appendLine("TI  - $cleanTitle")
                    appendLine("PY  - $year")
                    appendLine("PB  - Universitas Malikussaleh")
                    if (item.departmentName.isNotBlank()) {
                        appendLine("DP  - ${item.departmentName}")
                    }
                    item.keywords.forEach { appendLine("KW  - $it") }
                    appendLine("UR  - $uri")
                    append("ER  - ")
                }
            }
        }
    }

    private fun formatApaAuthor(raw: String): String {
        val parts = raw.trim().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size >= 2) {
            val family = parts[0]
            val initials = parts[1].split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .joinToString(" ") { "${it.first().uppercaseChar()}." }
            return "$family, $initials"
        }
        val words = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= 1) return raw.trim()
        val family = words.last()
        val initials = words.dropLast(1).joinToString(" ") { "${it.first().uppercaseChar()}." }
        return "$family, $initials"
    }

    private fun formatIeeeAuthor(raw: String): String {
        val parts = raw.trim().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size >= 2) {
            val family = parts[0]
            val initials = parts[1].split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .joinToString(" ") { "${it.first().uppercaseChar()}." }
            return "$initials $family"
        }
        val words = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= 1) return raw.trim()
        val family = words.last()
        val initials = words.dropLast(1).joinToString(" ") { "${it.first().uppercaseChar()}." }
        return "$initials $family"
    }
}
