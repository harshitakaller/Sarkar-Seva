package com.sarkarseva.app.data.local

data class SearchIndexEntry(
    val id: Int,
    val slug: String,
    val nameLower: String,
    val summaryLower: String,
    val level: String,
    val rawCategories: Set<String>,
)

object SchemeSearchLogic {
    const val NOTICE =
        "These are unverified dataset records, not current official policy or an eligibility decision. " +
            "Confirm requirements with the administering department before applying."

    const val DATASET_URL = "https://www.kaggle.com/datasets/jainamgada45/indian-government-schemes"

    val STOP_WORDS: Set<String> = setOf(
        "the", "a", "an", "i", "am", "for", "of", "in", "to", "and", "is", "my", "me",
        "can", "what", "which", "how", "get", "need", "help", "with", "are", "financial",
        "please", "want", "scheme", "schemes", "do", "does", "you", "your", "know", "about",
        "offer", "offers", "there", "any", "tell", "could", "would", "should", "available",
        "benefits", "योजना", "योजनाएं", "योजनाओं", "के", "लिए", "में", "मुझे", "ಕೋಸ್ಕರ", "ಯೋಜನೆ", "ಯೋಜನೆಗಳು",
    )

    private val SYNONYM_GROUPS: List<Set<String>> = listOf(
        setOf(
            "scholarship", "scholarships", "student", "students", "college", "fees",
            "tuition", "education", "छात्रवृत्ति", "शिक्षा", "विद्यार्थी", "ವಿದ್ಯಾರ್ಥಿವೇತನ", "ಶಿಕ್ಷಣ", "ವಿದ್ಯಾರ್ಥಿ",
        ),
        setOf("farmer", "farmers", "farming", "agriculture", "agricultural", "किसान", "कृषि", "फसल", "ರೈತ", "ಕೃಷಿ", "ಬೆಳೆ"),
        setOf("housing", "house", "home", "आवास", "मकान", "घर", "ವಸತಿ", "ಮನೆ"),
        setOf("pension", "elderly", "retirement", "पेंशन", "वृद्धावस्था", "ಪಿಂಚಣಿ", "ವೃದ್ಧಾಪ್ಯ"),
        setOf("women", "woman", "female", "girl", "maternity", "महिला", "बालिका", "बेटी", "ಮಹಿಳೆ", "ಹೆಣ್ಣು"),
        setOf("disability", "disabled", "divyang", "दिव्यांग", "विकलांग", "ವಿಕಲಚೇತನ", "ದಿವ್ಯಾಂಗ"),
        setOf("health", "medical", "hospital", "treatment", "स्वास्थ्य", "चिकित्सा", "इलाज", "ಆರೋಗ್ಯ", "ವೈದ್ಯಕೀಯ"),
        setOf("business", "entrepreneur", "enterprise", "msme", "startup", "व्यवसाय", "उद्यम", "व्यापार", "ವ್ಯಾಪಾರ", "ಉದ್ಯಮ"),
        setOf("employment", "job", "skill", "training", "रोजगार", "रोज़गार", "कौशल", "प्रशिक्षण", "ಉದ್ಯೋಗ", "ಕೌಶಲ್ಯ", "ತರಬೇತಿ"),
        setOf("loan", "loans", "credit", "subsidy", "ऋण", "कर्ज", "सब्सिडी", "ಸಾಲ", "ಸಬ್ಸಿಡಿ"),
    )

    private val SYNONYM_LOOKUP: Map<String, List<String>> = buildMap {
        for (group in SYNONYM_GROUPS) {
            val sorted = group.sorted()
            for (word in group) {
                put(word, sorted)
            }
        }
    }

    val CATEGORY_TRANSLATIONS: Map<String, Map<String, String>> = mapOf(
        "Agriculture, Rural & Environment" to mapOf(
            "hi" to "कृषि, ग्रामीण और पर्यावरण",
            "kn" to "ಕೃಷಿ, ಗ್ರಾಮೀಣ ಮತ್ತು ಪರಿಸರ",
        ),
        "Banking, Financial Services and Insurance" to mapOf(
            "hi" to "बैंकिंग, वित्तीय सेवाएं और बीमा",
            "kn" to "ಬ್ಯಾಂಕಿಂಗ್, ಹಣಕಾಸು ಸೇವೆಗಳು ಮತ್ತು ವಿಮೆ",
        ),
        "Business & Entrepreneurship" to mapOf(
            "hi" to "व्यापार और उद्यमिता",
            "kn" to "ವ್ಯಾಪಾರ ಮತ್ತು ಉದ್ಯಮಶೀಲತೆ",
        ),
        "Education & Learning" to mapOf(
            "hi" to "शिक्षा और अध्ययन",
            "kn" to "ಶಿಕ್ಷಣ ಮತ್ತು ಕಲಿಕೆ",
        ),
        "Health & Wellness" to mapOf(
            "hi" to "स्वास्थ्य और कल्याण",
            "kn" to "ಆರೋಗ್ಯ ಮತ್ತು ಕ್ಷೇಮ",
        ),
        "Housing & Shelter" to mapOf(
            "hi" to "आवास और आश्रय",
            "kn" to "ವಸತಿ ಮತ್ತು ಆಶ್ರಯ",
        ),
        "Law & Justice" to mapOf(
            "hi" to "कानून और न्याय",
            "kn" to "ಕಾನೂನು ಮತ್ತು ನ್ಯಾಯ",
        ),
        "Public Safety" to mapOf(
            "hi" to "सार्वजनिक सुरक्षा",
            "kn" to "ಸಾರ್ವಜನಿಕ ಸುರಕ್ಷತೆ",
        ),
        "Science, IT & Communications" to mapOf(
            "hi" to "विज्ञान, आईटी और संचार",
            "kn" to "ವಿಜ್ಞಾನ, ಐಟಿ ಮತ್ತು ಸಂವಹನ",
        ),
        "Skills & Employment" to mapOf(
            "hi" to "कौशल और रोजगार",
            "kn" to "ಕೌಶಲ್ಯ ಮತ್ತು ಉದ್ಯೋಗ",
        ),
        "Social welfare & Empowerment" to mapOf(
            "hi" to "सामाजिक कल्याण और सशक्तिकरण",
            "kn" to "ಸಾಮಾಜಿಕ ಕಲ್ಯಾಣ ಮತ್ತು ಸಬಲೀಕರಣ",
        ),
        "Sports & Culture" to mapOf(
            "hi" to "खेल और संस्कृति",
            "kn" to "ಕ್ರೀಡೆ ಮತ್ತು ಸಂಸ್ಕೃತಿ",
        ),
        "Transport & Infrastructure" to mapOf(
            "hi" to "परिवहन और बुनियादी ढांचा",
            "kn" to "ಸಾರಿಗೆ ಮತ್ತು ಮೂಲಸೌಕರ್ಯ",
        ),
        "Travel & Tourism" to mapOf(
            "hi" to "यात्रा और पर्यटन",
            "kn" to "ಪ್ರವಾಸ ಮತ್ತು ಪ್ರವಾಸೋದ್ಯಮ",
        ),
        "Utility & Sanitation" to mapOf(
            "hi" to "उपयोगिता और स्वच्छता",
            "kn" to "ಸೌಲಭ್ಯ ಮತ್ತು ನೈರ್ಮಲ್ಯ",
        ),
        "Women and Child" to mapOf(
            "hi" to "महिला और बाल विकास",
            "kn" to "ಮಹಿಳೆ ಮತ್ತು ಮಕ್ಕಳ ಅಭಿವೃದ್ಧಿ",
        ),
    )

    private val TOKEN_RE = Regex("""[\p{L}\p{N}\p{M}]+""")

    fun translateCategory(category: String, lang: String): String {
        if (lang == "en") return category
        return CATEGORY_TRANSLATIONS[category]?.get(lang) ?: category
    }

    fun extractTokens(text: String): List<String> =
        TOKEN_RE.findAll(text)
            .map { it.value.lowercase() }
            .filter { it !in STOP_WORDS }
            .distinct()
            .sorted()
            .toList()

    fun aliasesFor(token: String): List<String> = SYNONYM_LOOKUP[token] ?: listOf(token)

    fun rankIds(
        entries: List<SearchIndexEntry>,
        query: String,
        category: String,
        level: String,
    ): List<Int> {
        val qTrimmed = query.trim()
        val tokens = if (qTrimmed.isNotEmpty()) extractTokens(qTrimmed) else emptyList()
        if (qTrimmed.isNotEmpty() && tokens.isEmpty()) return emptyList()

        val catTrimmed = category.trim()
        val levelTrimmed = level.trim().lowercase()

        val filtered = entries.asSequence().filter { e ->
            (catTrimmed.isEmpty() || catTrimmed in e.rawCategories) &&
                (levelTrimmed.isEmpty() || e.level == levelTrimmed)
        }

        if (tokens.isEmpty()) {
            return filtered.map { it.id }.toList()
        }

        val tokenAliases = tokens.map { it to aliasesFor(it) }
        val scored = ArrayList<Pair<Int, Int>>(64)
        for (entry in filtered) {
            var score = 0
            for ((token, aliases) in tokenAliases) {
                score += when {
                    entry.nameLower.contains(token) -> 8
                    aliases.any { entry.nameLower.contains(it) } -> 4
                    aliases.any { entry.summaryLower.contains(it) } -> 1
                    else -> 0
                }
            }
            if (score > 0) {
                scored.add(-score to entry.id)
            }
        }
        scored.sortWith(compareBy<Pair<Int, Int>>({ it.first }, { it.second }))
        return scored.map { it.second }
    }

    fun retrieveAssistantIds(
        entries: List<SearchIndexEntry>,
        question: String,
        limit: Int = 5,
    ): List<Int> {
        val tokens = extractTokens(question)
        if (tokens.isEmpty()) return emptyList()

        val tokenAliases = tokens.map { it to aliasesFor(it) }
        val scored = ArrayList<Pair<Int, Int>>(32)
        for (entry in entries) {
            var score = 0
            var matchedAll = true
            for ((token, aliases) in tokenAliases) {
                val inc = when {
                    entry.nameLower.contains(token) -> 8
                    aliases.any { entry.nameLower.contains(it) } -> 4
                    aliases.any { entry.summaryLower.contains(it) } -> 1
                    else -> {
                        matchedAll = false
                        0
                    }
                }
                if (!matchedAll) break
                score += inc
            }
            if (matchedAll) {
                scored.add(-score to entry.id)
            }
        }
        // Relax to ANY token match if strict AND returned 0 (greatly improves multi-word queries)
        if (scored.isEmpty() && tokenAliases.size > 1) {
            for (entry in entries) {
                var score = 0
                for ((token, aliases) in tokenAliases) {
                    score += when {
                        entry.nameLower.contains(token) -> 8
                        aliases.any { entry.nameLower.contains(it) } -> 4
                        aliases.any { entry.summaryLower.contains(it) } -> 1
                        else -> 0
                    }
                }
                if (score > 0) scored.add(-score to entry.id)
            }
        }
        scored.sortWith(compareBy<Pair<Int, Int>>({ it.first }, { it.second }))
        return scored.take(limit).map { it.second }
    }

    fun relevantExcerpt(text: String, question: String): String {
        if (text.length <= 1200) return text
        val aliases = extractTokens(question).flatMap { aliasesFor(it) }.distinct()
        val lowered = text.lowercase()
        val positions = aliases.mapNotNull { term ->
            val idx = lowered.indexOf(term)
            if (idx >= 0) idx else null
        }
        val start = maxOf(0, (positions.minOrNull() ?: 0) - 120)
        val end = minOf(text.length, start + 1196)
        val excerpt = text.substring(start, end)
        return (if (start > 0) "… " else "") + excerpt + (if (end < text.length) " …" else "")
    }

    fun assistantAnswerText(hasSources: Boolean, lang: String): String =
        when (lang) {
            "hi" -> if (hasSources) {
                "मुझे आयातित योजना रिकॉर्ड में ये प्रासंगिक विवरण मिले हैं। लाभ, पात्रता और आवेदन मार्गदर्शन पढ़ने के लिए प्रत्येक रिकॉर्ड खोलें।"
            } else {
                "कोई सहायक योजना रिकॉर्ड नहीं मिला। कृपया किसी योजना का नाम या छात्रवृत्ति, आवास या किसान जैसी विशिष्ट आवश्यकता लिखें।"
            }
            "kn" -> if (hasSources) {
                "ಆಮದು ಮಾಡಿದ ಯೋಜನೆ ದಾಖಲೆಗಳಲ್ಲಿ ನನಗೆ ಈ ಸಂಬಂಧಿತ ವಿವರಗಳು ಸಿಕ್ಕಿವೆ. ಪ್ರಯೋಜನಗಳು, ಅರ್ಹತೆ ಮತ್ತು ಅರ್ಜಿ ಮಾರ್ಗದರ್ಶನವನ್ನು ಓದಲು ಪ್ರತಿ ದಾಖಲೆಯನ್ನು ತೆರೆಯಿರಿ."
            } else {
                "ಸಂಬಂಧಿತ ಯೋಜನೆ ದಾಖಲೆಗಳು ಕಂಡುಬಂದಿಲ್ಲ. ದಯವಿಟ್ಟು ಯೋಜನೆಯ ಹೆಸರು ಅಥವಾ ವಿದ್ಯಾರ್ಥಿವೇತನ, ವಸತಿ ಅಥವಾ ರೈತ ಮುಂತಾದ ನಿರ್ದಿಷ್ಟ ಅಗತ್ಯವನ್ನು ನಮೂದಿಸಿ."
            }
            else -> if (hasSources) {
                "I found these relevant passages in the imported scheme records. Open each record to read its benefits, requirements and application guidance."
            } else {
                "I could not find supporting scheme records. Try a scheme name or a specific need, such as scholarship, housing or farming."
            }
        }
}
