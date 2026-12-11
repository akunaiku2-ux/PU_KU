package com.example.domain.model

import androidx.compose.runtime.Immutable

enum class DocSecurity {
    PUBLIC,
    VALID_USER
}

@Immutable
data class EprintDocument(
    val docId: Int,
    val filename: String,
    val filesizeBytes: Long,
    val mimeType: String,
    val url: String,
    val security: DocSecurity,
    val pos: Int = 0
) {
    val isRestricted: Boolean get() = security == DocSecurity.VALID_USER
    val formattedSize: String get() = formatBytes(filesizeBytes)
}

@Immutable
data class EprintItem(
    val eprintId: Int,
    val title: String,
    val authors: List<String>,
    val advisors: List<String> = emptyList(),
    val year: String,
    val date: String = "",
    val abstractText: String = "",
    val keywords: List<String> = emptyList(),
    val itemType: String = "Thesis",
    val thesisType: String = "",
    val divisions: List<String> = emptyList(),
    val departmentCode: String = "",
    val departmentName: String = "",
    val subjects: List<String> = emptyList(),
    val uri: String = "https://rama.unimal.ac.id/id/eprint/$eprintId/",
    val depositingUser: String = "",
    val dateDeposited: String = "",
    val lastModified: String = "",
    val documents: List<EprintDocument> = emptyList()
)

@Immutable
data class EprintSummary(
    val eprintId: Int,
    val title: String,
    val authors: List<String>,
    val year: String,
    val typeLabel: String = "",
    val availabilityHint: String = "",
    val url: String = "https://rama.unimal.ac.id/id/eprint/$eprintId/"
)

@Immutable
data class DivisionNode(
    val slug: String,
    val code: String,
    val name: String,
    val facultyCode: String,
    val facultyName: String,
    val departmentFilterValue: String,
    val count: Int = 0
)

@Immutable
data class FacultyGroup(
    val slug: String,
    val name: String,
    val count: Int = 0,
    val programs: List<DivisionNode> = emptyList()
)

@Immutable
data class YearBucket(
    val year: String,
    val count: Int,
    val href: String
)

@Immutable
data class SubjectNode(
    val code: String,
    val title: String,
    val count: Int,
    val href: String,
    val isChild: Boolean
)

@Immutable
data class AuthorEntry(
    val name: String,
    val count: Int,
    val href: String
)

@Immutable
data class StatEprintEntry(
    val rank: Int,
    val eprintId: Int,
    val title: String,
    val downloads: Int
)

@Immutable
data class StatAuthorEntry(
    val rank: Int,
    val name: String,
    val downloads: Int
)

@Immutable
data class SearchQuery(
    val keyword: String = "",
    val title: String = "",
    val author: String = "",
    val abstractText: String = "",
    val year: String = "",
    val departmentFilterValue: String = "",
    val subjectCode: String = "",
    val itemType: String = "",
    val satisfyAll: Boolean = true,
    val order: String = "-date/creators_name/title",
    val offset: Int = 0
)

@Immutable
data class SearchResultPage(
    val items: List<EprintSummary>,
    val totalCount: Int,
    val startIndex: Int,
    val endIndex: Int,
    val hasNext: Boolean,
    val usedBypass2000: Boolean = false
)

@Immutable
data class DepositItem(
    val eprintId: Int,
    val title: String,
    val itemType: String,
    val status: String,
    val lastModified: String
)

@Immutable
data class UserProfile(
    val username: String,
    val fullName: String,
    val email: String,
    val userType: String,
    val userIdNumber: String = ""
)

enum class CitationFormat(val label: String) {
    APA("APA 7"),
    IEEE("IEEE"),
    BIBTEX("BibTeX"),
    RIS("RIS")
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "PDF"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.toInt().coerceAtLeast(1)} KB"
    val mb = kb / 1024.0
    return String.format(java.util.Locale.US, "%.1f MB", mb)
}
