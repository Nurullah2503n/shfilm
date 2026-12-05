package com.shsinema.app

import java.text.Normalizer
import java.util.Locale

data class Movie(
    val id: Int,
    val title: String,          // ham başlık
    val displayTitle: String,   // temizlenmiş film adı
    val year: String?,
    val info: String?,          // tür • oyuncular
    val searchKey: String,      // aksansız, küçük harf arama metni
    val url: String,
    val logo: String?,
    val group: String,
    val userAgent: String? = null,
    val referer: String? = null,
)

private val yearRegex = Regex("""\((\d{4})\)""")
private val marksRegex = Regex("""\p{M}+""")
private val spaceRegex = Regex("""\s+""")
private val yearRange = Regex("""^(\d{4}) (\d{4})$""")

/** "Ad (2024)(Aksiyon-Macera--Oyuncu-Oyuncu)" -> (Ad, 2024, "Aksiyon • Macera  |  Oyuncu, Oyuncu") */
fun parseTitle(raw: String): Triple<String, String?, String?> {
    val m = yearRegex.find(raw) ?: return Triple(raw.trim(), null, null)
    val name = raw.substring(0, m.range.first).trim().ifBlank { raw.trim() }
    val rest = raw.substring(m.range.last + 1).trim().removePrefix("(").removeSuffix(")").trim()
    val info = when {
        rest.isBlank() -> null
        rest.contains("--") -> {
            val genres = rest.substringBefore("--").split('-')
                .map { it.trim() }.filter { it.isNotBlank() }
                .joinToString(" • ") { it.replaceFirstChar { c -> c.uppercase() } }
            val cast = rest.substringAfter("--").split('-')
                .map { it.trim() }.filter { it.isNotBlank() }
                .joinToString(", ")
            listOf(genres, cast).filter { it.isNotBlank() }.joinToString("  |  ").ifBlank { null }
        }
        else -> rest
    }
    return Triple(name, m.groupValues[1], info)
}

/** Türkçe karakterleri sadeleştirip küçük harfe çevirir: "Yüzüklerin" -> "yuzuklerin" */
fun normalizeForSearch(s: String): String =
    Normalizer.normalize(s.lowercase(Locale.ROOT).replace('ı', 'i'), Normalizer.Form.NFD)
        .replace(marksRegex, "")

/** "✨YABANCI✨TR DB" -> "YABANCI TR DB", "2023 ✨ 2024" -> "2023 – 2024" */
fun categoryLabel(group: String): String {
    val cleaned = buildString {
        group.forEach { append(if (it.isLetterOrDigit() || it == '&' || it == '\'' || it == '+' || it == '-') it else ' ') }
    }.replace(spaceRegex, " ").trim(' ', '-')
    return yearRange.replace(cleaned, "\$1 – \$2").ifBlank { group.trim() }
}
