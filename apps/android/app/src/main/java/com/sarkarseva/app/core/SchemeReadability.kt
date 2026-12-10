package com.sarkarseva.app.core

import com.sarkarseva.app.domain.model.CatalogueDetail
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLEncoder

data class FormattedTitle(
    val title: String,
    val umbrella: String?,
    val original: String,
)

data class ParsedApplication(
    val isSteps: Boolean,
    val items: List<String>,
)

data class QuickFacts(
    val department: String?,
    val benefitHighlight: String?,
    val eligibilityHighlight: String?,
    val applyMode: String?, // "online", "offline", "both"
    val documentCount: Int,
)

data class PortalLink(
    val url: String,
    val host: String,
)

object SchemeReadability {
    private val decorativeQuotes = Regex("""^[“"'](.*)[”"']$""")
    private val componentUnderPattern = Regex(
        """^[“"'](.+?)[”"']\s+(?:under|component\s+of(?:\s+the)?)\s+[“"'](.+?)[”"'](?:\s+(scheme))?$""",
        RegexOption.IGNORE_CASE,
    )
    private val hiUmbrellaFirst = Regex("""^[“"]([^”"]+)[”"]\s*योजना\s*(?:का|की|के)\s*[“"]([^”"]+)[”"]\s*घटक$""")
    private val hiComponentFirst = Regex("""^[“"]([^”"]+)[”"]\s*(?:घटक\s*)?[“"]([^”"]+)[”"]\s*(?:योजना\s*(?:का|की|के)|के\s*अंतर्गत)""")
    private val knUmbrellaFirst = Regex("""^[“"]([^”"]+)[”"]\s*ಯೋಜನೆಯ\s*[“"]([^”"]+)[”"]\s*ಘಟಕ$""")
    private val knComponentFirst = Regex("""^[“"]([^”"]+)[”"]\s*(?:ಘಟಕ\s*)?[“"]([^”"]+)[”"]\s*(?:ಯೋಜನೆ|ಅಡಿಯಲ್ಲಿ)""")
    private val colonUmbrellaPattern = Regex("""^([^:]{24,}):\s+(.{12,})$""")

    private val protectedAbbr = setOf(
        "rs.", "no.", "sr.", "jr.", "dr.", "mr.", "mrs.", "ms.", "st.",
        "i.e.", "e.g.", "etc.", "vs.", "viz.", "govt.", "dept.", "dist.",
        "w.e.f.", "u/s.", "a.y.", "f.y.", "s.c.", "s.t.", "o.b.c.", "b.p.l.",
        "p.m.", "u.t.",
    )

    private val portalUrlRegex = Regex("""https?://[^\s<>"'\]\[`]+""", RegexOption.IGNORE_CASE)
    private val blockedHosts = setOf(
        "kaggle.com", "www.kaggle.com", "localhost", "127.0.0.1", "0.0.0.0",
        "example.com", "example.net", "example.org",
    )

    fun normalizeWhitespace(value: String): String =
        value.replace("\ufeff", "").replace(Regex("""\s+"""), " ").trim()

    private fun cleanQuotes(value: String): String {
        val trimmed = normalizeWhitespace(value)
        val wrapped = decorativeQuotes.find(trimmed)
        if (wrapped != null) return wrapped.groupValues[1].trim()
        return trimmed.replace(Regex("""^[“"]([^”"]+)[”"]\s+(Scheme\b)""", RegexOption.IGNORE_CASE), "$1 $2")
    }

    fun formatSchemeTitle(rawName: String): FormattedTitle {
        val original = normalizeWhitespace(rawName)
        if (original.isBlank()) return FormattedTitle("", null, "")

        componentUnderPattern.find(original)?.let { m ->
            val title = normalizeWhitespace(m.groupValues[1])
            val umbrellaBase = normalizeWhitespace(m.groupValues[2])
            val suffix = if (m.groupValues[3].isNotBlank()) " ${m.groupValues[3]}" else ""
            return FormattedTitle(title, "$umbrellaBase$suffix", original)
        }

        val localizedPatterns = listOf(
            hiUmbrellaFirst to true,
            hiComponentFirst to false,
            knUmbrellaFirst to true,
            knComponentFirst to false,
        )
        for ((pattern, umbrellaFirst) in localizedPatterns) {
            pattern.find(original)?.let { m ->
                val title = normalizeWhitespace(if (umbrellaFirst) m.groupValues[2] else m.groupValues[1])
                val umbrella = normalizeWhitespace(if (umbrellaFirst) m.groupValues[1] else m.groupValues[2])
                return FormattedTitle(title, umbrella, original)
            }
        }

        colonUmbrellaPattern.find(original)?.let { m ->
            if (original.length > 72) {
                return FormattedTitle(cleanQuotes(m.groupValues[2]), cleanQuotes(m.groupValues[1]), original)
            }
        }

        return FormattedTitle(cleanQuotes(original), null, original)
    }

    fun splitSentencesSafe(rawText: String): List<String> {
        val cleaned = rawText.replace("\ufeff", "").trim()
        if (cleaned.isEmpty()) return emptyList()

        val blocks = cleaned.split(Regex("""\r?\n+|•"""))
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.isNotEmpty() }

        val sentences = mutableListOf<String>()
        for (block in blocks) {
            var start = 0
            for (i in block.indices) {
                val ch = block[i]
                if (ch != '.' && ch != '!' && ch != '?' && ch != '।') continue
                val next = block.getOrNull(i + 1)
                if (next != null && !next.isWhitespace()) continue

                val slice = block.substring(start, i + 1).trim()
                if (slice.isEmpty()) continue

                if (ch == '.') {
                    val lastWord = slice.split(Regex("""\s+""")).lastOrNull()?.lowercase().orEmpty()
                    if (lastWord in protectedAbbr) continue
                    if (Regex("""^(?:[a-z]\.){1,3}$""", RegexOption.IGNORE_CASE).matches(lastWord)) continue
                    if (Regex("""\d\.$""").containsMatchIn(lastWord) && block.getOrNull(i + 2)?.isDigit() == true) continue
                    if (Regex("""^https?://|www\.""", RegexOption.IGNORE_CASE).containsMatchIn(lastWord)) continue
                }

                sentences.add(slice)
                start = i + 1
            }
            val tail = block.substring(start).trim()
            if (tail.isNotEmpty()) sentences.add(tail)
        }
        return sentences
    }

    fun cleanSummaryPreview(rawSummary: String, rawName: String, maxLength: Int = 175): String {
        var text = normalizeWhitespace(rawSummary)
        if (text.isEmpty()) return ""

        val (title, umbrella, _) = formatSchemeTitle(rawName)
        val componentLead = Regex(
            """^The\s+[“"][^”"]+[”"]\s+(?:is\s+a\s+Sub-Component\s+under\s+the\s+Umbrella\s+Scheme|Component\s+of(?:\s+the)?)\s+[“"][^”"]+[”"](?:\s+Scheme)?\s*(?:(?:is\s+introduced\s+by|was\s+launched\s+by|by)\s+(?:the\s+)?)?""",
            RegexOption.IGNORE_CASE,
        )
        val componentMatch = componentLead.find(text)
        if (componentMatch != null) {
            val matched = componentMatch.value
            val hasAgencyLead = Regex("""\bby\s+(?:the\s+)?$""", RegexOption.IGNORE_CASE).containsMatchIn(matched)
            val rest = text.removePrefix(matched).trim().removePrefix(",").trim()
            text = if (hasAgencyLead && rest.isNotEmpty() &&
                !Regex("""^(?:by|is|was|aims|provides|offers|has|will|can|may|covers|seeks)\b""", RegexOption.IGNORE_CASE).containsMatchIn(rest)
            ) {
                "By $rest"
            } else if (rest.isNotEmpty()) {
                rest.replaceFirstChar { it.uppercase() }
            } else {
                text
            }
        } else {
            val schemeLead = Regex(
                """^(?:The\s+scheme\s+)?[“"][^”"]+[”"]\s+(?:was\s+launched\s+by|is\s+a\s+scheme\s+(?:launched\s+)?by)\s+(?:the\s+)?""",
                RegexOption.IGNORE_CASE,
            )
            val schemeMatch = schemeLead.find(text)
            if (schemeMatch != null) {
                text = "By ${text.removePrefix(schemeMatch.value).trim()}"
            } else if (title.isNotEmpty() && text.startsWith(title, ignoreCase = true)) {
                val after = text.substring(title.length).replace(Regex("""^[\s"”:-]+"""), "")
                if (after.length > 30) text = after
            }
        }

        if (!umbrella.isNullOrBlank()) {
            val idx = text.indexOf(umbrella, ignoreCase = true)
            if (idx in 0 until 40) {
                val after = text.substring(idx + umbrella.length)
                    .replace(Regex("""^[\s"”,.;:-]+"""), "")
                    .trim()
                if (after.length > 30) text = after
            }
        }

        val sentences = splitSentencesSafe(text)
        val picked = sentences.take(2).joinToString(" ").ifEmpty { text }
        if (picked.length <= maxLength) return picked

        val candidate = picked.take(maxLength + 1)
        val lastSpace = candidate.lastIndexOf(' ')
        val cutAt = if (lastSpace >= (maxLength * 0.65).toInt()) lastSpace else maxLength
        return candidate.take(cutAt).replace(Regex("""[\s,;:.-]+$"""), "") + "…"
    }

    fun parseBulletPoints(rawText: String): List<String> {
        val cleaned = rawText.replace("\ufeff", "").trim()
        if (cleaned.isEmpty()) return emptyList()

        val withoutPrefix = cleaned.replace(
            Regex("""^(?:key\s+benefits?|benefits?|eligibility(?:\s+criteria)?|overview)\s*:\s*""", RegexOption.IGNORE_CASE),
            "",
        ).trim()

        val normalized = withoutPrefix.split(Regex("""\r?\n+|•"""))
            .flatMap { line -> line.split(Regex(""";\s+(?=[A-Z0-9₹(])""")) }
            .joinToString("\n")

        val points = splitSentencesSafe(normalized)
            .map { it.replace(Regex("""^\d+[.)]\s+"""), "").trim() }
            .filter { it.length > 1 }

        return points.ifEmpty { listOf(normalizeWhitespace(withoutPrefix)) }
    }

    fun parseApplicationSteps(rawText: String): ParsedApplication {
        val cleaned = normalizeWhitespace(rawText).replace(
            Regex("""^(?:registration\s+process|application\s+process|how\s+to\s+apply)\s*:\s*""", RegexOption.IGNORE_CASE),
            "",
        )
        if (cleaned.isEmpty()) return ParsedApplication(false, emptyList())

        val stepMatches = Regex("""(?:^|\s)(?:Step|चरण|ಹಂತ)\s*\d+\s*[:.-]\s*""", RegexOption.IGNORE_CASE)
            .findAll(cleaned).toList()
        if (stepMatches.size >= 2) {
            val items = stepMatches.mapIndexedNotNull { i, m ->
                val start = m.range.last + 1
                val end = if (i + 1 < stepMatches.size) stepMatches[i + 1].range.first else cleaned.length
                cleaned.substring(start, end).trim().takeIf { it.isNotEmpty() }
            }
            if (items.size >= 2) return ParsedApplication(true, items)
        }

        val numberedMatches = Regex("""(?:^|\s)(\d{1,2})\.\s+(?=[A-Z\p{L}])""").findAll(cleaned).toList()
        if (numberedMatches.size >= 2) {
            val items = numberedMatches.mapIndexedNotNull { i, m ->
                val start = m.range.last + 1
                val end = if (i + 1 < numberedMatches.size) numberedMatches[i + 1].range.first else cleaned.length
                cleaned.substring(start, end).trim().takeIf { it.isNotEmpty() }
            }
            if (items.size >= 2) return ParsedApplication(true, items)
        }

        return ParsedApplication(false, parseBulletPoints(rawText))
    }

    fun extractDocumentItems(rawText: String): List<String> {
        val cleaned = rawText.replace("\ufeff", "").trim()
        if (cleaned.isEmpty()) return emptyList()

        val coarse = cleaned.split(Regex("""\r?\n+|;|•""")).map { it.trim() }.filter { it.isNotEmpty() }
        val items = mutableListOf<String>()
        for (part in coarse) {
            val numbered = part.split(Regex("""\s+(?=\d{1,2}[.)]\s+)"""))
                .map { it.replace(Regex("""^\d{1,2}[.)]\s*"""), "").trim() }
                .filter { it.isNotEmpty() }
            for (piece in numbered) {
                items.addAll(
                    splitSentencesSafe(piece)
                        .map { it.removeSuffix(".").trim() }
                        .filter { it.isNotEmpty() }
                )
            }
        }
        val unique = items.distinct().filter { it.length <= 240 }.take(40)
        if (unique.size > 1) return unique
        if (unique.size == 1 && unique[0].length <= 120) return unique
        return emptyList()
    }

    private fun shortenHighlight(text: String, maxLength: Int = 135): String? {
        val first = splitSentencesSafe(text).firstOrNull() ?: normalizeWhitespace(text)
        if (first.isEmpty()) return null
        if (first.length <= maxLength) return first
        val slice = first.take(maxLength + 1)
        val space = slice.lastIndexOf(' ')
        val cut = if (space >= (maxLength * 0.6).toInt()) space else maxLength
        return slice.take(cut).replace(Regex("""[\s,;:.-]+$"""), "") + "…"
    }

    fun extractQuickFacts(record: CatalogueDetail): QuickFacts {
        val deptRegex = Regex(
            """\bby\s+(?:the\s+)?([^.;]{5,95}?)(?=\s*(?:,\s*(?:aims|to|for|is|was|provides|offers)|\.|;|$))""",
            RegexOption.IGNORE_CASE,
        )
        val department = deptRegex.find(normalizeWhitespace(record.summary))
            ?.groupValues?.getOrNull(1)
            ?.replace(Regex("""^the\s+""", RegexOption.IGNORE_CASE), "")
            ?.trim()

        val appLower = record.application.lowercase()
        val hasOnline = Regex("""https?://|www\.|\b(?:portal|online|website|otp|e-district|umang|digilocker|new registration)\b""")
            .containsMatchIn(appLower) ||
            Regex("""ऑनलाइन|पोर्टल|वेबसाइट|ಆನ್‌ಲೈನ್|ಪೋರ್ಟಲ್|ವೆಬ್‌ಸೈಟ್""").containsMatchIn(appLower)
        val hasOffline = Regex("""\b(?:visit|office|prescribed format|in person|offline|counter|block development|district|panchayat|tehsil)\b""")
            .containsMatchIn(appLower) ||
            Regex("""कार्यालय|दफ्तर|प्रपत्र|केंद्र|ಕಚೇರಿ|ನೇರವಾಗಿ""").containsMatchIn(appLower)

        val applyMode = when {
            hasOnline && hasOffline -> "both"
            hasOnline -> "online"
            hasOffline -> "offline"
            else -> null
        }

        return QuickFacts(
            department = department,
            benefitHighlight = shortenHighlight(record.benefits),
            eligibilityHighlight = shortenHighlight(record.eligibility),
            applyMode = applyMode,
            documentCount = extractDocumentItems(record.documents).size,
        )
    }

    fun buildSchemePageUrl(slug: String, apiSchemeUrl: String?): String {
        if (!apiSchemeUrl.isNullOrBlank() && Regex("""^https?://""", RegexOption.IGNORE_CASE).containsMatchIn(apiSchemeUrl)) {
            return apiSchemeUrl
        }
        return "https://www.myscheme.gov.in/schemes/${URLEncoder.encode(slug.trim(), "UTF-8")}"
    }

    private fun cleanPortalCandidate(rawMatch: String): PortalLink? {
        var candidate = rawMatch.trim().replace(Regex("""[.,;:!?"'`_]+$"""), "")
        while (candidate.endsWith(")") && candidate.count { it == ')' } > candidate.count { it == '(' }) {
            candidate = candidate.dropLast(1).replace(Regex("""[.,;:!?"'`_]+$"""), "")
        }
        if (!Regex("""^https?://""", RegexOption.IGNORE_CASE).containsMatchIn(candidate)) return null
        val parsed = candidate.toHttpUrlOrNull() ?: return null
        val host = parsed.host.lowercase().removeSuffix(".")
        if (!host.contains('.') || host in blockedHosts) return null
        if (Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""").matches(host) ||
            host.endsWith(".example") || host.endsWith(".invalid") ||
            host.endsWith(".localhost") || host.endsWith(".test")
        ) return null
        val cleanPath = parsed.encodedPath.removeSuffix("/")
        if ((host == "myscheme.gov.in" || host == "www.myscheme.gov.in") &&
            (cleanPath == "/search" || cleanPath.startsWith("/schemes/"))
        ) return null
        return PortalLink(parsed.toString(), host.removePrefix("www."))
    }

    fun extractPortalLinks(texts: List<String?>, apiPortalUrls: List<String>): List<PortalLink> {
        val seen = mutableSetOf<String>()
        val links = mutableListOf<PortalLink>()
        fun push(raw: String) {
            val link = cleanPortalCandidate(raw) ?: return
            val key = link.url.lowercase().removeSuffix("/")
            if (seen.add(key)) links.add(link)
        }
        apiPortalUrls.forEach(::push)
        texts.filterNotNull().forEach { txt ->
            portalUrlRegex.findAll(txt).forEach { m -> push(m.value) }
        }
        return links
    }
}
