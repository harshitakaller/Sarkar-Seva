package com.sarkarseva.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sarkarseva.app.core.AppLocale
import com.sarkarseva.app.data.remote.ApiHttpClient
import com.sarkarseva.app.di.AppContainer
import com.sarkarseva.app.domain.model.AppCapabilities
import com.sarkarseva.app.domain.model.AssistantResponse
import com.sarkarseva.app.domain.model.AssistantSource
import com.sarkarseva.app.domain.model.CatalogueDetail
import com.sarkarseva.app.domain.model.CatalogueListing
import com.sarkarseva.app.domain.model.CatalogueSummary
import com.sarkarseva.app.domain.model.GuidanceResponse
import com.sarkarseva.app.domain.model.MatchesResponse
import com.sarkarseva.app.domain.model.NextQuestion
import com.sarkarseva.app.domain.model.ProfileFacts
import com.sarkarseva.app.domain.model.ProfileSession
import com.sarkarseva.app.domain.model.SavedSchemeItem
import com.sarkarseva.app.domain.model.SchemeMatch
import com.sarkarseva.app.domain.model.UserAccount
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

enum class AppTab {
    HOME,
    BROWSE,
    DISCOVER,
    MATCHES,
    SAVED,
}

data class CatalogueUiState(
    val query: String = "",
    val selectedCategory: String? = null,
    val selectedLevel: String? = null,
    val items: List<CatalogueSummary> = emptyList(),
    val categories: List<String> = emptyList(),
    val total: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val notice: String = "",
    val activeDetail: CatalogueDetail? = null,
    val detailLoading: Boolean = false,
    val detailError: String? = null,
) {
    val hasMore: Boolean get() = items.size < total
}

data class ProfileMatchingUiState(
    val promptText: String = "",
    val draftFacts: ProfileFacts = ProfileFacts(),
    val confirmedFacts: ProfileFacts? = null,
    val confirmed: Boolean = false,
    val hydrating: Boolean = false,
    val session: ProfileSession? = null,
    val extracting: Boolean = false,
    val confirming: Boolean = false,
    val matching: Boolean = false,
    val profileError: String? = null,
    val matchesResponse: MatchesResponse? = null,
    val matchError: String? = null,
    val matchFilter: String = "all",
    val nextQuestion: NextQuestion? = null,
    val questionLoading: Boolean = false,
    val questionSubmitting: Boolean = false,
    val questionNotice: String? = null,
    val questionError: String? = null,
    val guidance: GuidanceResponse? = null,
    val guidanceLoading: Boolean = false,
    val guidanceError: String? = null,
)

data class AssistantUiState(
    val question: String = "",
    val loading: Boolean = false,
    val response: AssistantResponse? = null,
    val error: String? = null,
)

data class AuthUiState(
    val user: UserAccount? = null,
    val restoring: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val dialogVisible: Boolean = false,
)

class MainViewModel(private val container: AppContainer) : ViewModel() {
    private val authRepo = container.authRepository
    private val schemeRepo = container.schemeRepository
    private val matchingRepo = container.matchingRepository
    private val savedRepo = container.savedSchemesRepository
    private val json = ApiHttpClient.defaultJson

    private val catalogueCache = mutableMapOf<String, CatalogueListing>()
    private var catalogueJob: Job? = null
    private var matchesJob: Job? = null

    private val _locale = MutableStateFlow(
        AppLocale.fromCode(container.prefs.getString(KEY_LOCALE, "en"))
    )
    val locale: StateFlow<AppLocale> = _locale.asStateFlow()

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _assistantOpen = MutableStateFlow(false)
    val assistantOpen: StateFlow<Boolean> = _assistantOpen.asStateFlow()

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _catalogueState = MutableStateFlow(CatalogueUiState())
    val catalogueState: StateFlow<CatalogueUiState> = _catalogueState.asStateFlow()

    private val _profileState = MutableStateFlow(ProfileMatchingUiState())
    val profileState: StateFlow<ProfileMatchingUiState> = _profileState.asStateFlow()

    private val _assistantState = MutableStateFlow(AssistantUiState())
    val assistantState: StateFlow<AssistantUiState> = _assistantState.asStateFlow()

    private val _capabilities = MutableStateFlow(AppCapabilities())
    val capabilities: StateFlow<AppCapabilities> = _capabilities.asStateFlow()

    private val _checkedDocs = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val checkedDocs: StateFlow<Map<String, Set<String>>> = _checkedDocs.asStateFlow()

    val savedSchemes: StateFlow<List<SavedSchemeItem>> = savedRepo.observeSavedSchemes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        preloadCachedCatalogue(_locale.value.code)
        restoreUserAndWarmUp()
        loadCatalogue(reset = true)
    }

    private fun cacheKey(
        lang: String,
        query: String,
        category: String?,
        level: String?,
        offset: Int,
    ): String = "$lang|${category.orEmpty()}|${level.orEmpty()}|${query.trim()}|$offset"

    private fun preloadCachedCatalogue(lang: String) {
        val raw = container.prefs.getString("$KEY_CATALOGUE_CACHE_PREFIX$lang", null) ?: return
        runCatching { json.decodeFromString<CatalogueListing>(raw) }.onSuccess { cached ->
            if (cached.items.isNotEmpty()) {
                catalogueCache[cacheKey(lang, "", null, null, 0)] = cached
                _catalogueState.update { cur ->
                    if (cur.items.isEmpty()) {
                        cur.copy(
                            items = cached.items,
                            total = cached.total,
                            categories = cached.categories,
                            notice = cached.notice,
                        )
                    } else cur
                }
            }
        }
    }

    private fun restoreUserAndWarmUp() {
        viewModelScope.launch {
            launch {
                schemeRepo.getCapabilities().onSuccess { _capabilities.value = it }
            }
            val res = authRepo.restoreSession()
            val user = res.getOrNull()
            _authState.update { it.copy(user = user, restoring = false) }
            val storedFacts = user?.profile?.facts
            if (storedFacts != null && storedFacts.hasAnyFact()) {
                hydrateSignedInFacts(storedFacts)
            }
        }
    }

    private suspend fun hydrateSignedInFacts(facts: ProfileFacts) {
        _profileState.update {
            it.copy(
                hydrating = true,
                draftFacts = facts,
                confirmedFacts = null,
                confirmed = false,
                profileError = null,
            )
        }
        val sessionRes = matchingRepo.createSession()
        sessionRes.onSuccess { created ->
            val hydrated = created.copy(facts = facts)
            _profileState.update {
                it.copy(
                    hydrating = false,
                    session = hydrated,
                    confirmedFacts = facts,
                    confirmed = true,
                )
            }
            runMatching(hydrated.sessionId, facts)
        }.onFailure { err ->
            _profileState.update {
                it.copy(
                    hydrating = false,
                    confirmed = false,
                    profileError = err.message,
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        if (tab == AppTab.BROWSE && _catalogueState.value.items.isEmpty() && !_catalogueState.value.loading) {
            loadCatalogue(reset = true)
        }
    }

    fun setAssistantOpen(open: Boolean) {
        _assistantOpen.value = open
    }

    fun setLocale(newLocale: AppLocale) {
        if (_locale.value == newLocale) return
        _locale.value = newLocale
        container.prefs.edit().putString(KEY_LOCALE, newLocale.code).apply()
        preloadCachedCatalogue(newLocale.code)
        loadCatalogue(reset = true)
        val detail = _catalogueState.value.activeDetail
        if (detail != null) {
            openSchemeDetail(detail.slug)
        }
        val state = _profileState.value
        val activeSession = state.session
        val confirmedFacts = state.confirmedFacts
        if (state.confirmed && activeSession != null && confirmedFacts != null) {
            matchesJob?.cancel()
            matchesJob = viewModelScope.launch {
                runMatching(activeSession.sessionId, confirmedFacts)
            }
        }
    }

    // --- Auth ---

    fun setAuthDialogVisible(visible: Boolean) {
        _authState.update { it.copy(dialogVisible = visible, error = null) }
    }

    fun clearAuthError() {
        _authState.update { it.copy(error = null) }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _authState.update { it.copy(error = "Enter your email and password.") }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(busy = true, error = null) }
            authRepo.signIn(email, password).onSuccess { user ->
                _authState.update {
                    it.copy(user = user, busy = false, error = null, dialogVisible = false)
                }
                val accountFacts = user.profile?.facts
                val currentConfirmed = _profileState.value.confirmedFacts
                if (accountFacts != null && accountFacts.hasAnyFact()) {
                    hydrateSignedInFacts(accountFacts)
                } else if (currentConfirmed != null && currentConfirmed.hasAnyFact()) {
                    authRepo.saveProfileFacts(currentConfirmed).onSuccess { updated ->
                        _authState.update { st -> st.copy(user = updated) }
                    }
                }
            }.onFailure { err ->
                _authState.update { it.copy(busy = false, error = err.message ?: "Sign in failed") }
            }
        }
    }

    fun signUp(name: String, email: String, password: String, confirmPassword: String) {
        if (name.isBlank() || email.isBlank() || password.length < 8) {
            _authState.update {
                it.copy(error = "Enter name, valid email, and password (8+ characters).")
            }
            return
        }
        if (password != confirmPassword) {
            _authState.update { it.copy(error = "Passwords do not match.") }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(busy = true, error = null) }
            authRepo.signUp(name, email, password).onSuccess { user ->
                _authState.update {
                    it.copy(user = user, busy = false, error = null, dialogVisible = false)
                }
                val currentConfirmed = _profileState.value.confirmedFacts
                if (currentConfirmed != null && currentConfirmed.hasAnyFact()) {
                    authRepo.saveProfileFacts(currentConfirmed).onSuccess { updated ->
                        _authState.update { st -> st.copy(user = updated) }
                    }
                }
            }.onFailure { err ->
                _authState.update { it.copy(busy = false, error = err.message ?: "Sign up failed") }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepo.signOut()
            _authState.update { it.copy(user = null, error = null) }
            _profileState.value = ProfileMatchingUiState()
        }
    }

    // --- Catalogue & Browse (Small fast batches of 8 + caching) ---

    fun updateSearchQuery(q: String) {
        _catalogueState.update { it.copy(query = q) }
    }

    fun applyCategoryAndLevel(category: String?, level: String?) {
        _catalogueState.update { it.copy(selectedCategory = category, selectedLevel = level) }
        loadCatalogue(reset = true)
    }

    fun clearCatalogueFilters() {
        _catalogueState.update {
            it.copy(query = "", selectedCategory = null, selectedLevel = null)
        }
        loadCatalogue(reset = true)
    }

    fun searchCatalogueAndNavigate(query: String? = null, category: String? = null) {
        _catalogueState.update {
            it.copy(
                query = query ?: it.query,
                selectedCategory = category,
            )
        }
        _currentTab.value = AppTab.BROWSE
        loadCatalogue(reset = true)
    }

    fun loadCatalogue(reset: Boolean) {
        val snapshot = _catalogueState.value
        val offset = if (reset) 0 else snapshot.items.size
        val lang = _locale.value.code
        val key = cacheKey(lang, snapshot.query, snapshot.selectedCategory, snapshot.selectedLevel, offset)

        val cached = catalogueCache[key]
        if (cached != null && reset) {
            _catalogueState.update { cur ->
                cur.copy(
                    items = cached.items,
                    total = cached.total,
                    categories = cached.categories.ifEmpty { cur.categories },
                    notice = cached.notice,
                    loading = false,
                    error = null,
                )
            }
        }

        catalogueJob?.cancel()
        catalogueJob = viewModelScope.launch {
            _catalogueState.update {
                it.copy(
                    loading = reset && cached == null,
                    loadingMore = !reset,
                    error = null,
                )
            }
            schemeRepo.listCatalogue(
                query = snapshot.query,
                category = snapshot.selectedCategory,
                governmentLevel = snapshot.selectedLevel,
                offset = offset,
                limit = CATALOGUE_PAGE_SIZE,
                lang = lang,
            ).onSuccess { listing ->
                catalogueCache[key] = listing
                if (offset == 0 && snapshot.query.isBlank() &&
                    snapshot.selectedCategory == null && snapshot.selectedLevel == null
                ) {
                    runCatching {
                        container.prefs.edit()
                            .putString("$KEY_CATALOGUE_CACHE_PREFIX$lang", json.encodeToString(listing))
                            .apply()
                    }
                }
                _catalogueState.update { cur ->
                    val merged = if (reset) listing.items else (cur.items + listing.items).distinctBy { it.slug }
                    cur.copy(
                        items = merged,
                        total = listing.total,
                        categories = listing.categories.ifEmpty { cur.categories },
                        notice = listing.notice,
                        loading = false,
                        loadingMore = false,
                        error = null,
                    )
                }
            }.onFailure { err ->
                _catalogueState.update {
                    it.copy(
                        loading = false,
                        loadingMore = false,
                        error = err.message ?: "Failed to load schemes",
                    )
                }
            }
        }
    }

    fun openSchemeDetail(slug: String) {
        viewModelScope.launch {
            _catalogueState.update { it.copy(detailLoading = true, detailError = null) }
            schemeRepo.getCatalogueDetail(slug, _locale.value.code)
                .onSuccess { detail ->
                    _catalogueState.update { it.copy(activeDetail = detail, detailLoading = false) }
                }
                .onFailure { err ->
                    _catalogueState.update {
                        it.copy(detailLoading = false, detailError = err.message ?: "Unable to load scheme")
                    }
                }
        }
    }

    fun closeSchemeDetail() {
        _catalogueState.update { it.copy(activeDetail = null, detailError = null) }
    }

    // --- Profile & Matching ---

    fun updatePromptText(text: String) {
        _profileState.update { it.copy(promptText = text) }
    }

    fun updateDraftFacts(transform: (ProfileFacts) -> ProfileFacts) {
        _profileState.update {
            it.copy(
                draftFacts = transform(it.draftFacts),
                confirmed = false,
                profileError = null,
            )
        }
    }

    fun extractFromPrompt() {
        val text = _profileState.value.promptText.trim()
        if (text.isBlank()) return
        viewModelScope.launch {
            _profileState.update { it.copy(extracting = true, profileError = null) }
            matchingRepo.extractProfile(text, _locale.value.code)
                .onSuccess { res ->
                    _profileState.update { cur ->
                        val merged = mergeFacts(cur.draftFacts, res.facts)
                        cur.copy(
                            draftFacts = merged,
                            confirmed = false,
                            extracting = false,
                        )
                    }
                    if (_profileState.value.session == null) {
                        matchingRepo.createSession().onSuccess { s ->
                            _profileState.update { cur -> cur.copy(session = s) }
                        }
                    }
                }
                .onFailure { err ->
                    _profileState.update {
                        it.copy(extracting = false, profileError = err.message ?: "Extraction failed")
                    }
                }
        }
    }

    fun confirmProfileAndMatch(navigateToMatches: Boolean = true) {
        val facts = _profileState.value.draftFacts
        matchesJob?.cancel()
        matchesJob = viewModelScope.launch {
            _profileState.update {
                it.copy(
                    confirming = true,
                    profileError = null,
                    matchError = null,
                    questionNotice = null,
                )
            }
            val activeSession = _profileState.value.session
                ?: matchingRepo.createSession().getOrElse { err ->
                    _profileState.update {
                        it.copy(confirming = false, profileError = err.message ?: "Could not start session")
                    }
                    return@launch
                }

            val updatedSession = activeSession.copy(facts = facts)
            if (_authState.value.user != null) {
                authRepo.saveProfileFacts(facts).onSuccess { updatedUser ->
                    _authState.update { it.copy(user = updatedUser) }
                }
            }

            _profileState.update {
                it.copy(
                    session = updatedSession,
                    confirmed = true,
                    confirmedFacts = facts,
                    confirming = false,
                )
            }
            if (navigateToMatches) {
                _currentTab.value = AppTab.MATCHES
            }
            runMatching(updatedSession.sessionId, facts)
        }
    }

    fun rematch() {
        val state = _profileState.value
        val sessionId = state.session?.sessionId ?: return
        val facts = state.confirmedFacts ?: state.draftFacts
        matchesJob?.cancel()
        matchesJob = viewModelScope.launch {
            runMatching(sessionId, facts)
        }
    }

    private suspend fun runMatching(sessionId: String, facts: ProfileFacts) {
        _profileState.update { it.copy(matching = true, matchError = null) }
        val result = matchingRepo.fetchMatches(
            sessionId = sessionId,
            facts = facts,
            lang = _locale.value.code,
            limit = MATCHES_PAGE_SIZE,
        )
        result.onSuccess { response ->
            _profileState.update {
                it.copy(
                    matching = false,
                    matchesResponse = response,
                    matchError = null,
                )
            }
            fetchNextQuestion(sessionId, response.runId)
        }.onFailure { err ->
            if (err.message?.contains("expired", ignoreCase = true) == true ||
                err.message?.contains("404") == true
            ) {
                val recreated = matchingRepo.createSession().getOrNull()
                if (recreated != null) {
                    val refreshed = recreated.copy(facts = facts)
                    _profileState.update { it.copy(session = refreshed) }
                    val retryRes = matchingRepo.fetchMatches(
                        sessionId = refreshed.sessionId,
                        facts = facts,
                        lang = _locale.value.code,
                        limit = MATCHES_PAGE_SIZE,
                    )
                    retryRes.onSuccess { response ->
                        _profileState.update {
                            it.copy(matching = false, matchesResponse = response, matchError = null)
                        }
                        fetchNextQuestion(refreshed.sessionId, response.runId)
                        return
                    }
                }
            }
            _profileState.update {
                it.copy(matching = false, matchError = err.message ?: "Could not load matches")
            }
        }
    }

    private suspend fun fetchNextQuestion(sessionId: String, runId: String) {
        _profileState.update { it.copy(questionLoading = true, questionError = null) }
        matchingRepo.nextQuestion(sessionId, runId)
            .onSuccess { q ->
                _profileState.update { it.copy(questionLoading = false, nextQuestion = q) }
            }
            .onFailure {
                _profileState.update { it.copy(questionLoading = false, nextQuestion = null) }
            }
    }

    fun submitFollowUpAnswer(field: String, rawValue: Any?) {
        val state = _profileState.value
        val sessionId = state.session?.sessionId ?: return
        val previousCount = state.matchesResponse?.results
            ?.count { it.status == "all_checked_conditions_met" } ?: 0

        viewModelScope.launch {
            _profileState.update {
                it.copy(questionSubmitting = true, questionError = null, questionNotice = null)
            }
            matchingRepo.answerQuestion(sessionId, field, rawValue)
                .onSuccess { answerRes ->
                    val updatedFacts = answerRes.facts
                    val updatedSession = state.session.copy(facts = updatedFacts)
                    if (_authState.value.user != null) {
                        authRepo.saveProfileFacts(updatedFacts).onSuccess { updatedUser ->
                            _authState.update { it.copy(user = updatedUser) }
                        }
                    }
                    _profileState.update {
                        it.copy(
                            session = updatedSession,
                            draftFacts = updatedFacts,
                            confirmedFacts = updatedFacts,
                        )
                    }
                    matchingRepo.fetchMatches(
                        sessionId = sessionId,
                        facts = updatedFacts,
                        lang = _locale.value.code,
                        limit = MATCHES_PAGE_SIZE,
                    ).onSuccess { nextMatches ->
                        val nextCount = nextMatches.results
                            .count { it.status == "all_checked_conditions_met" }
                        val notice = if (nextCount > previousCount) {
                            "✓ $nextCount"
                        } else {
                            "✓"
                        }
                        _profileState.update {
                            it.copy(
                                questionSubmitting = false,
                                matchesResponse = nextMatches,
                                questionNotice = notice,
                            )
                        }
                        fetchNextQuestion(sessionId, nextMatches.runId)
                    }.onFailure { err ->
                        _profileState.update {
                            it.copy(questionSubmitting = false, questionError = err.message)
                        }
                    }
                }
                .onFailure { err ->
                    _profileState.update {
                        it.copy(
                            questionSubmitting = false,
                            questionError = err.message ?: "Failed to save answer",
                        )
                    }
                }
        }
    }

    fun setMatchFilter(filter: String) {
        _profileState.update { it.copy(matchFilter = filter) }
    }

    fun clearProfile() {
        val activeSession = _profileState.value.session
        viewModelScope.launch {
            if (activeSession != null) {
                matchingRepo.deleteSession(activeSession.sessionId)
            }
            if (_authState.value.user != null) {
                authRepo.clearProfileFacts().onSuccess { updated ->
                    _authState.update { it.copy(user = updated) }
                }
            }
            _profileState.value = ProfileMatchingUiState()
        }
    }

    fun loadVerifiedGuidance(schemeId: String) {
        val sessionId = _profileState.value.session?.sessionId
        viewModelScope.launch {
            _profileState.update { it.copy(guidanceLoading = true, guidanceError = null, guidance = null) }
            schemeRepo.getGuidance(schemeId, sessionId)
                .onSuccess { res ->
                    _profileState.update { it.copy(guidance = res, guidanceLoading = false) }
                }
                .onFailure { err ->
                    _profileState.update {
                        it.copy(guidanceLoading = false, guidanceError = err.message ?: "Guidance unavailable")
                    }
                }
        }
    }

    fun dismissGuidance() {
        _profileState.update { it.copy(guidance = null, guidanceError = null) }
    }

    // --- Saved Schemes ---

    fun toggleSavedCatalogue(item: CatalogueSummary) {
        viewModelScope.launch {
            val currentlySaved = savedSchemes.value.any { it.slug == item.slug }
            if (currentlySaved) {
                savedRepo.removeScheme(item.slug)
            } else {
                savedRepo.saveScheme(
                    SavedSchemeItem(
                        id = item.slug,
                        slug = item.slug,
                        name = item.name,
                        category = item.category,
                        governmentLevel = item.governmentLevel,
                        summary = item.summary,
                        schemeUrl = item.schemeUrl,
                        portalUrls = item.portalUrls,
                    )
                )
            }
        }
    }

    fun toggleSavedMatch(match: SchemeMatch) {
        viewModelScope.launch {
            val key = match.slug ?: match.schemeId
            val currentlySaved = savedSchemes.value.any { it.slug == key || it.id == match.schemeId }
            if (currentlySaved) {
                savedRepo.removeScheme(key)
            } else {
                savedRepo.saveScheme(
                    SavedSchemeItem(
                        id = match.schemeId,
                        slug = match.slug ?: match.schemeId,
                        name = match.schemeName,
                        category = match.verificationStatus.replaceFirstChar { it.uppercase() },
                        governmentLevel = "central",
                        summary = match.benefitText ?: match.matchingReasons.firstOrNull().orEmpty(),
                        schemeUrl = match.schemeUrl,
                        portalUrls = match.portalUrls.ifEmpty { match.officialSourceUrls },
                    )
                )
            }
        }
    }

    fun removeSaved(idOrSlug: String) {
        viewModelScope.launch {
            savedRepo.removeScheme(idOrSlug)
        }
    }

    // --- Checklist Persistence ---

    fun loadChecklist(slug: String) {
        if (_checkedDocs.value.containsKey(slug)) return
        val saved = container.prefs.getStringSet("$KEY_CHECKLIST_PREFIX$slug", emptySet()) ?: emptySet()
        _checkedDocs.update { it + (slug to saved.toSet()) }
    }

    fun toggleChecklistItem(slug: String, item: String) {
        val current = _checkedDocs.value[slug] ?: emptySet()
        val updated = if (item in current) current - item else current + item
        _checkedDocs.update { it + (slug to updated) }
        container.prefs.edit().putStringSet("$KEY_CHECKLIST_PREFIX$slug", updated).apply()
    }

    // --- AI Assistant (with smart keyword catalogue fallback) ---

    fun updateAssistantQuestion(q: String) {
        _assistantState.update { it.copy(question = q) }
    }

    fun askAssistant(overrideQuestion: String? = null) {
        val q = (overrideQuestion ?: _assistantState.value.question).trim()
        if (q.isBlank()) return
        val lang = _locale.value.code
        viewModelScope.launch {
            _assistantState.update {
                it.copy(question = q, loading = true, error = null)
            }
            val primary = schemeRepo.askAssistant(q, lang)
            val response = primary.getOrNull()
            if (response != null && response.sources.isNotEmpty()) {
                _assistantState.update { it.copy(loading = false, response = response) }
                return@launch
            }

            // Fallback: extract meaningful search terms and retrieve matching records from all 3,397 schemes
            val keywordQuery = extractAssistantSearchTerms(q)
            val fallbackListing = schemeRepo.listCatalogue(
                query = keywordQuery,
                limit = 5,
                lang = lang,
            ).getOrNull() ?: schemeRepo.listCatalogue(
                query = keywordQuery.split(' ').firstOrNull().orEmpty(),
                limit = 5,
                lang = lang,
            ).getOrNull()

            if (fallbackListing != null && fallbackListing.items.isNotEmpty()) {
                val sources = fallbackListing.items.map { item ->
                    AssistantSource(
                        slug = item.slug,
                        name = item.name,
                        excerpt = item.summary,
                        verificationStatus = item.verificationStatus,
                        schemeUrl = item.schemeUrl,
                        portalUrls = item.portalUrls,
                    )
                }
                val fallbackAnswer = when (lang) {
                    "hi" -> "रिकॉर्ड से मिले संबंधित योजना विवरण नीचे दिए गए हैं। विवरण और आधिकारिक लिंक देखने के लिए किसी भी योजना को खोलें।"
                    "kn" -> "ದಾಖಲೆಗಳಿಂದ ಸಿಕ್ಕ ಸಂಬಂಧಿತ ಯೋಜನೆಗಳು ಕೆಳಗಿವೆ. ವಿವರಗಳು ಮತ್ತು ಅಧಿಕೃತ ಲಿಂಕ್‌ಗಳನ್ನು ನೋಡಲು ಯಾವುದೇ ಯೋಜನೆಯನ್ನು ತೆರೆಯಿರಿ."
                    else -> "Here are relevant scheme records matching your search. Open any record to read full benefits, eligibility, and official portal links."
                }
                _assistantState.update {
                    it.copy(
                        loading = false,
                        response = AssistantResponse(
                            mode = "extractive",
                            answer = fallbackAnswer,
                            notice = fallbackListing.notice,
                            sources = sources,
                        ),
                    )
                }
            } else if (response != null) {
                _assistantState.update { it.copy(loading = false, response = response) }
            } else {
                val err = primary.exceptionOrNull()
                _assistantState.update {
                    it.copy(loading = false, error = err?.message ?: "Assistant request failed")
                }
            }
        }
    }

    private fun extractAssistantSearchTerms(raw: String): String {
        val stopWords = setOf(
            "what", "which", "how", "do", "i", "get", "for", "the", "a", "an", "in", "on", "to",
            "of", "is", "are", "me", "my", "schemes", "scheme", "about", "tell", "find", "show",
            "give", "can", "apply", "government", "support", "help", "yojana",
            "योजना", "योजनाएँ", "के", "लिए", "मुझे", "कैसे", "क्या", "बताएं", "बताएँ",
            "ಯೋಜನೆ", "ಯೋಜನೆಗಳು", "ಗಾಗಿ", "ಹೇಗೆ", "ನನಗೆ", "ತಿಳಿಸಿ",
        )
        val tokens = raw.lowercase()
            .replace(Regex("""[?.,!।]+"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 2 && it !in stopWords }
        return tokens.take(3).joinToString(" ").ifBlank { raw.trim() }
    }

    private fun mergeFacts(base: ProfileFacts, extracted: ProfileFacts): ProfileFacts =
        ProfileFacts(
            age = extracted.age ?: base.age,
            stateCode = extracted.stateCode ?: base.stateCode,
            occupation = extracted.occupation ?: base.occupation,
            familyIncomeInr = extracted.familyIncomeInr ?: base.familyIncomeInr,
            landAreaAcres = extracted.landAreaAcres ?: base.landAreaAcres,
            landRegistration = extracted.landRegistration ?: base.landRegistration,
            category = extracted.category ?: base.category,
            socialCategory = extracted.socialCategory ?: base.socialCategory,
            gender = extracted.gender ?: base.gender,
            hasDisability = extracted.hasDisability ?: base.hasDisability,
            isStudent = extracted.isStudent ?: base.isStudent,
            supportNeeds = extracted.supportNeeds ?: base.supportNeeds,
        )

    companion object {
        private const val KEY_LOCALE = "sarkarseva_locale"
        private const val KEY_CATALOGUE_CACHE_PREFIX = "sarkarseva_catalogue_cache_"
        private const val KEY_CHECKLIST_PREFIX = "sarkarseva_checklist_"
        private const val CATALOGUE_PAGE_SIZE = 8
        private const val MATCHES_PAGE_SIZE = 5

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MainViewModel(container) as T
            }
    }
}
