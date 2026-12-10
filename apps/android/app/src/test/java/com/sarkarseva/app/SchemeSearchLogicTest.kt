package com.sarkarseva.app

import com.sarkarseva.app.data.local.SchemeSearchLogic
import com.sarkarseva.app.data.local.SearchIndexEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemeSearchLogicTest {

    private val sampleEntries = listOf(
        SearchIndexEntry(
            id = 0,
            slug = "sak-deg",
            nameLower = "aicte – saksham scholarship scheme for specially-abled student (degree)",
            summaryLower = "financial assistance of rs. 50000 per annum to pursue technical degree.",
            level = "central",
            rawCategories = setOf("Education & Learning", "Social welfare & Empowerment"),
        ),
        SearchIndexEntry(
            id = 1,
            slug = "pm-kisan",
            nameLower = "pradhan mantri kisan samman nidhi",
            summaryLower = "income support for small and marginal farmers cultivating agricultural land.",
            level = "central",
            rawCategories = setOf("Agriculture, Rural & Environment"),
        ),
        SearchIndexEntry(
            id = 2,
            slug = "karnataka-vidyasiri",
            nameLower = "vidyasiri food and accommodation scholarship",
            summaryLower = "post-matric fee concession and hostel stipend for karnataka college students.",
            level = "state",
            rawCategories = setOf("Education & Learning"),
        ),
    )

    @Test
    fun `extractTokens strips English and regional stopwords`() {
        val tokens = SchemeSearchLogic.extractTokens("Please find scholarship schemes for students in college")
        assertFalse(tokens.contains("please"))
        assertFalse(tokens.contains("schemes"))
        assertTrue(tokens.containsAll(listOf("college", "scholarship", "students")))
    }

    @Test
    fun `rankIds prioritizes exact title match over synonym and summary`() {
        val ids = SchemeSearchLogic.rankIds(
            entries = sampleEntries,
            query = "scholarship",
            category = "",
            level = "",
        )
        assertEquals(listOf(0, 2), ids)

        val stateOnly = SchemeSearchLogic.rankIds(
            entries = sampleEntries,
            query = "scholarship",
            category = "Education & Learning",
            level = "state",
        )
        assertEquals(listOf(2), stateOnly)
    }

    @Test
    fun `rankIds and retrieveAssistantIds match Hindi and Kannada terms to English schemes`() {
        val hiFarmerIds = SchemeSearchLogic.retrieveAssistantIds(sampleEntries, "किसान योजना")
        assertEquals(listOf(1), hiFarmerIds)

        val knScholarshipIds = SchemeSearchLogic.retrieveAssistantIds(sampleEntries, "ವಿದ್ಯಾರ್ಥಿವೇತನ ಯೋಜನೆ")
        assertTrue(knScholarshipIds.containsAll(listOf(0, 2)))
    }

    @Test
    fun `translateCategory localizes canonical categories cleanly`() {
        assertEquals("शिक्षा और अध्ययन", SchemeSearchLogic.translateCategory("Education & Learning", "hi"))
        assertEquals("ಶಿಕ್ಷಣ ಮತ್ತು ಕಲಿಕೆ", SchemeSearchLogic.translateCategory("Education & Learning", "kn"))
        assertEquals("Education & Learning", SchemeSearchLogic.translateCategory("Education & Learning", "en"))
    }

    @Test
    fun `relevantExcerpt centers long descriptions around matched keyword`() {
        val prefix = "General administrative background. ".repeat(45)
        val body = "Eligible farmers receive annual support through direct benefit transfer."
        val text = prefix + body + " ".repeat(200) + "end."
        val excerpt = SchemeSearchLogic.relevantExcerpt(text, "farmer")
        assertTrue(excerpt.contains("farmers"))
        assertTrue(excerpt.startsWith("… "))
    }
}
