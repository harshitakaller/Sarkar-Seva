package com.sarkarseva.app

import com.sarkarseva.app.data.remote.ApiHttpClient
import com.sarkarseva.app.data.repository.AuthRepositoryImpl
import com.sarkarseva.app.data.repository.MatchingRepositoryImpl
import com.sarkarseva.app.data.repository.SchemeRepositoryImpl
import com.sarkarseva.app.domain.model.ProfileFacts
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.lang.reflect.Proxy
import android.content.SharedPreferences

class LiveBackendIntegrationTest {

    private fun inMemoryPrefs(): SharedPreferences {
        val store = mutableMapOf<String, Any?>()
        return Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getString" -> store[args[0] as String] as? String ?: args[1]
                "edit" -> Proxy.newProxyInstance(
                    SharedPreferences.Editor::class.java.classLoader,
                    arrayOf(SharedPreferences.Editor::class.java),
                ) { editorProxy, eMethod, eArgs ->
                    when (eMethod.name) {
                        "putString" -> {
                            store[eArgs[0] as String] = eArgs[1]
                            editorProxy
                        }
                        "remove" -> {
                            store.remove(eArgs[0] as String)
                            editorProxy
                        }
                        "apply", "commit" -> true
                        else -> editorProxy
                    }
                }
                else -> null
            }
        } as SharedPreferences
    }

    @Test
    fun `live auth database profile sync, catalogue, assistant, extraction and matching work end to end`() = runTest {
        assumeTrue(System.getProperty("runLive") == "true")

        val http = ApiHttpClient()
        val authRepo = AuthRepositoryImpl(
            authBaseUrl = "https://alsqodvrsefjlinstzth.supabase.co/functions/v1/citizen-auth",
            http = http,
            prefs = inMemoryPrefs(),
        )
        val schemeRepo = SchemeRepositoryImpl(
            apiBaseUrl = "https://sarkarseva-v2-api-s7ad.onrender.com/api/v1",
            http = http,
        )
        val matchingRepo = MatchingRepositoryImpl(
            apiBaseUrl = "https://sarkarseva-v2-api-s7ad.onrender.com/api/v1",
            http = http,
        )

        // 1. Capabilities + All 3,397 catalogue schemes + Detail + Assistant
        val caps = schemeRepo.getCapabilities().getOrThrow()
        assertTrue(caps.profileExtraction)

        val fullListing = schemeRepo.listCatalogue(limit = 1).getOrThrow()
        assertEquals(3397, fullListing.total)

        val listing = schemeRepo.listCatalogue(query = "scholarship", limit = 5).getOrThrow()
        assertTrue(listing.total in 500..3397)
        assertTrue(listing.items.isNotEmpty())
        val firstSlug = listing.items.first().slug
        assertFalseOrEmptyCheck(listing.items.first().schemeUrl)

        val detail = schemeRepo.getCatalogueDetail(firstSlug).getOrThrow()
        assertEquals(firstSlug, detail.slug)
        assertTrue(detail.schemeUrl?.startsWith("https://www.myscheme.gov.in/schemes/") == true)

        val assistant = schemeRepo.askAssistant("scholarship for girl student", "en").getOrThrow()
        assertTrue(assistant.sources.isNotEmpty())

        // 2. Database Auth: Sign up -> Save profile -> Restore /me -> Sign out -> Sign in
        val email = "android-live-${System.currentTimeMillis()}@example.test"
        val signedUp = authRepo.signUp("Android Live Test", email, "TestPass123").getOrThrow()
        assertEquals("Android Live Test", signedUp.name)
        assertEquals(email, signedUp.email)

        val facts = ProfileFacts(
            age = 21,
            stateCode = "MH",
            occupation = "student",
            familyIncomeInr = 150000,
            category = "education",
            socialCategory = "General",
            gender = "Female",
            isStudent = true,
        )
        val savedUser = authRepo.saveProfileFacts(facts).getOrThrow()
        assertEquals(21, savedUser.profile?.facts?.age)

        val restored = authRepo.restoreSession().getOrThrow()
        assertNotNull(restored)
        assertEquals("MH", restored?.profile?.facts?.stateCode)

        authRepo.signOut().getOrThrow()
        assertNull(authRepo.restoreSession().getOrThrow())

        val signedIn = authRepo.signIn(email, "TestPass123").getOrThrow()
        assertEquals(150000, signedIn.profile?.facts?.familyIncomeInr)

        // 3. Profile Extraction + Session + Matching + Next Question + Answer
        val extracted = matchingRepo.extractProfile("I am a 24 year old farmer in Maharashtra", "en").getOrThrow()
        assertEquals(24, extracted.facts.age)
        assertEquals("MH", extracted.facts.stateCode)

        val session = matchingRepo.createSession().getOrThrow()
        val matches = matchingRepo.fetchMatches(session.sessionId, facts, "en", limit = 5).getOrThrow()
        assertTrue(matches.results.isNotEmpty())

        val question = matchingRepo.nextQuestion(session.sessionId, matches.runId).getOrThrow()
        assertNotNull(question)

        val answered = matchingRepo.answerQuestion(session.sessionId, "has_disability", false).getOrThrow()
        assertEquals(false, answered.facts.hasDisability)

        matchingRepo.deleteSession(session.sessionId).getOrThrow()
        authRepo.signOut().getOrThrow()
    }

    private fun assertFalseOrEmptyCheck(url: String?) {
        assertTrue(url == null || url.startsWith("https://"))
    }
}
