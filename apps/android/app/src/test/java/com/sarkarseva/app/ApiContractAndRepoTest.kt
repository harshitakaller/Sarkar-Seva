package com.sarkarseva.app

import com.sarkarseva.app.core.AppLocale
import com.sarkarseva.app.core.AppStrings
import com.sarkarseva.app.core.ReferenceData
import com.sarkarseva.app.core.SchemeReadability
import com.sarkarseva.app.data.remote.ApiHttpClient
import com.sarkarseva.app.data.repository.MatchingRepositoryImpl
import com.sarkarseva.app.data.repository.SchemeRepositoryImpl
import com.sarkarseva.app.domain.model.ProfileFacts
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApiContractAndRepoTest {

    private lateinit var server: MockWebServer
    private lateinit var http: ApiHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        http = ApiHttpClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `profile facts detects presence accurately`() {
        assertFalse(ProfileFacts().hasAnyFact())
        assertTrue(ProfileFacts(age = 21).hasAnyFact())
        assertTrue(ProfileFacts(isStudent = true).hasAnyFact())
    }

    @Test
    fun `reference data covers all 36 indian states and union territories`() {
        assertEquals(36, ReferenceData.states.size)
        assertEquals("Maharashtra", ReferenceData.stateName("MH"))
        assertEquals("Karnataka", ReferenceData.stateName("KA"))
        assertEquals(16, ReferenceData.catalogueCategories.size)
    }

    @Test
    fun `localization switches copy cleanly for EN HI and KN`() {
        assertEquals("Matches", AppStrings.forLocale(AppLocale.EN).navMatches)
        assertEquals("मिलान", AppStrings.forLocale(AppLocale.HI).navMatches)
        assertEquals("ಹೊಂದಾಣಿಕೆ", AppStrings.forLocale(AppLocale.KN).navMatches)
        assertEquals("शिक्षा और अध्ययन", ReferenceData.translateCatalogueCategory("Education & Learning", AppLocale.HI))
        assertEquals("ಶಿಕ್ಷಣ ಮತ್ತು ಕಲಿಕೆ", ReferenceData.translateCatalogueCategory("Education & Learning", AppLocale.KN))
        assertEquals("महाराष्ट्र", ReferenceData.stateName("MH", AppLocale.HI))
        assertEquals("ಕರ್ನಾಟಕ", ReferenceData.stateName("KA", AppLocale.KN))
    }

    @Test
    fun `catalogue listing parses scheme_url and portal_urls`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "items": [
                        {
                          "slug": "sak-deg",
                          "name": "AICTE Saksham Scholarship",
                          "category": "Education & Learning",
                          "government_level": "central",
                          "summary": "Scholarship for students with disabilities.",
                          "verification_status": "unverified",
                          "scheme_url": "https://www.myscheme.gov.in/schemes/sak-deg",
                          "portal_urls": ["https://scholarships.gov.in/"]
                        }
                      ],
                      "total": 3397,
                      "offset": 0,
                      "limit": 8,
                      "categories": ["Education & Learning"],
                      "notice": "Verify on official portal."
                    }
                    """.trimIndent()
                )
        )

        val repo = SchemeRepositoryImpl(server.url("/api/v1").toString(), http)
        val result = repo.listCatalogue(query = "saksham", lang = "en").getOrThrow()

        assertEquals(3397, result.total)
        assertEquals(1, result.items.size)
        assertEquals("https://www.myscheme.gov.in/schemes/sak-deg", result.items.first().schemeUrl)
        assertEquals(listOf("https://scholarships.gov.in/"), result.items.first().portalUrls)

        val recorded = server.takeRequest()
        assertTrue(recorded.path!!.contains("q=saksham"))
    }

    @Test
    fun `matches endpoint sends explicit facts payload and parses preliminary results`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "run_id": "20000000-0000-4000-8000-000000000001",
                      "results": [
                        {
                          "scheme_id": "10000000-0000-4000-8000-000000000001",
                          "scheme_name": "PM-KISAN",
                          "scheme_version_id": "30000000-0000-4000-8000-000000000001",
                          "status": "all_checked_conditions_met",
                          "relevance_score": 0.92,
                          "matched_rules": [],
                          "failed_rules": [],
                          "unknown_rules": [],
                          "manual_review_rules": [],
                          "verification_status": "preliminary",
                          "matching_reasons": ["Matches agriculture farmer profile"],
                          "slug": "pm-kisan",
                          "scheme_url": "https://www.myscheme.gov.in/schemes/pm-kisan",
                          "portal_urls": ["https://pmkisan.gov.in/"]
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val repo = MatchingRepositoryImpl(server.url("/api/v1").toString(), http)
        val res = repo.fetchMatches(
            sessionId = "40000000-0000-4000-8000-000000000001",
            facts = ProfileFacts(age = 24, stateCode = "MH", occupation = "farmer"),
            lang = "hi",
        ).getOrThrow()

        assertEquals(1, res.results.size)
        val match = res.results.first()
        assertEquals("all_checked_conditions_met", match.status)
        assertEquals("https://pmkisan.gov.in/", match.portalUrls.first())

        val reqBody = server.takeRequest().body.readUtf8()
        assertNotNull(reqBody)
        assertTrue(reqBody.contains("\"state_code\":\"MH\""))
        assertTrue(reqBody.contains("\"lang\":\"hi\""))
    }

    @Test
    fun `readability engine formats titles steps documents and blocks kaggle`() {
        val formatted = SchemeReadability.formatSchemeTitle(
            "'Merit Scholarship' under 'Higher Education Mission' scheme"
        )
        assertEquals("Merit Scholarship", formatted.title)
        assertEquals("Higher Education Mission scheme", formatted.umbrella)

        val steps = SchemeReadability.parseApplicationSteps(
            "Step 1: Visit scholarships.gov.in and register. Step 2: Upload certificates and submit."
        )
        assertTrue(steps.isSteps)
        assertEquals(2, steps.items.size)

        val docs = SchemeReadability.extractDocumentItems("Aadhaar card; Income certificate\n• Bonafide letter")
        assertEquals(listOf("Aadhaar card", "Income certificate", "Bonafide letter"), docs)

        val portals = SchemeReadability.extractPortalLinks(
            listOf("Apply at https://scholarships.gov.in/ and see https://www.kaggle.com/datasets/test"),
            emptyList(),
        )
        assertEquals(1, portals.size)
        assertEquals("scholarships.gov.in", portals.first().host)
    }
}
