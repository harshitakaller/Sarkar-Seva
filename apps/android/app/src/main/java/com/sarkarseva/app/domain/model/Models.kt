package com.sarkarseva.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StoredProfile(
    val version: Int = 1,
    val facts: ProfileFacts = ProfileFacts(),
    @SerialName("confirmed_at") val confirmedAt: String? = null,
)

@Serializable
data class UserAccount(
    val id: String,
    val email: String,
    @SerialName("full_name") val name: String,
    val profile: StoredProfile? = null,
)

@Serializable
data class ProfileFacts(
    val age: Int? = null,
    @SerialName("state_code") val stateCode: String? = null,
    val occupation: String? = null,
    @SerialName("family_income_inr") val familyIncomeInr: Int? = null,
    @SerialName("land_area_acres") val landAreaAcres: Double? = null,
    @SerialName("land_registration") val landRegistration: String? = null,
    val category: String? = null,
    @SerialName("social_category") val socialCategory: String? = null,
    val gender: String? = null,
    @SerialName("has_disability") val hasDisability: Boolean? = null,
    @SerialName("is_student") val isStudent: Boolean? = null,
    @SerialName("support_needs") val supportNeeds: List<String>? = null,
) {
    fun hasAnyFact(): Boolean =
        age != null ||
            stateCode != null ||
            occupation != null ||
            familyIncomeInr != null ||
            landAreaAcres != null ||
            landRegistration != null ||
            category != null ||
            socialCategory != null ||
            gender != null ||
            hasDisability != null ||
            isStudent != null ||
            !supportNeeds.isNullOrEmpty()
}

@Serializable
data class ProfileSession(
    @SerialName("session_id") val sessionId: String,
    @SerialName("expires_at") val expiresAt: String,
    val facts: ProfileFacts = ProfileFacts(),
)

@Serializable
data class ExtractionResult(
    val facts: ProfileFacts,
    @SerialName("unknown_fields") val unknownFields: List<String> = emptyList(),
    @SerialName("needs_review") val needsReview: Boolean = true,
)

@Serializable
data class AnswerResult(
    @SerialName("session_id") val sessionId: String,
    val facts: ProfileFacts,
    @SerialName("requires_rematch") val requiresRematch: Boolean = true,
)

@Serializable
data class RuleOutcome(
    @SerialName("rule_key") val ruleKey: String,
    val result: String,
    @SerialName("source_id") val sourceId: String,
    val reason: String,
    @SerialName("required_field") val requiredField: String? = null,
)

@Serializable
data class SchemeMatch(
    @SerialName("scheme_id") val schemeId: String,
    @SerialName("scheme_name") val schemeName: String,
    @SerialName("scheme_version_id") val schemeVersionId: String,
    val status: String,
    @SerialName("relevance_score") val relevanceScore: Double,
    @SerialName("matched_rules") val matchedRules: List<RuleOutcome> = emptyList(),
    @SerialName("failed_rules") val failedRules: List<RuleOutcome> = emptyList(),
    @SerialName("unknown_rules") val unknownRules: List<RuleOutcome> = emptyList(),
    @SerialName("manual_review_rules") val manualReviewRules: List<RuleOutcome> = emptyList(),
    @SerialName("last_verified_at") val lastVerifiedAt: String? = null,
    @SerialName("official_source_urls") val officialSourceUrls: List<String> = emptyList(),
    @SerialName("verification_status") val verificationStatus: String = "verified",
    @SerialName("matching_reasons") val matchingReasons: List<String> = emptyList(),
    @SerialName("missing_information") val missingInformation: List<String> = emptyList(),
    @SerialName("benefit_text") val benefitText: String? = null,
    @SerialName("documents_text") val documentsText: String? = null,
    @SerialName("application_text") val applicationText: String? = null,
    val slug: String? = null,
    @SerialName("scheme_url") val schemeUrl: String? = null,
    @SerialName("portal_urls") val portalUrls: List<String> = emptyList(),
)

@Serializable
data class MatchesResponse(
    @SerialName("run_id") val runId: String,
    val results: List<SchemeMatch> = emptyList(),
)

@Serializable
data class NextQuestion(
    val field: String? = null,
    val question: String? = null,
    @SerialName("answer_type") val answerType: String? = null,
    val options: List<String> = emptyList(),
    val reason: String? = null,
)

@Serializable
data class CatalogueSummary(
    val slug: String,
    val name: String,
    val category: String,
    @SerialName("government_level") val governmentLevel: String,
    val summary: String,
    @SerialName("verification_status") val verificationStatus: String = "unverified",
    @SerialName("scheme_url") val schemeUrl: String? = null,
    @SerialName("portal_urls") val portalUrls: List<String> = emptyList(),
)

@Serializable
data class CatalogueListing(
    val items: List<CatalogueSummary> = emptyList(),
    val total: Int = 0,
    val offset: Int = 0,
    val limit: Int = 20,
    val categories: List<String> = emptyList(),
    val notice: String = "",
)

@Serializable
data class CatalogueDetail(
    val slug: String,
    val name: String,
    val category: String,
    @SerialName("government_level") val governmentLevel: String,
    val summary: String,
    @SerialName("verification_status") val verificationStatus: String = "unverified",
    @SerialName("scheme_url") val schemeUrl: String? = null,
    @SerialName("portal_urls") val portalUrls: List<String> = emptyList(),
    val benefits: String = "",
    val eligibility: String = "",
    val application: String = "",
    val documents: String = "",
    val notice: String = "",
)

@Serializable
data class AssistantSource(
    val slug: String,
    val name: String,
    val excerpt: String,
    @SerialName("verification_status") val verificationStatus: String = "unverified",
    @SerialName("scheme_url") val schemeUrl: String? = null,
    @SerialName("portal_urls") val portalUrls: List<String> = emptyList(),
)

@Serializable
data class AssistantResponse(
    val mode: String = "extractive",
    val answer: String,
    val notice: String = "",
    val sources: List<AssistantSource> = emptyList(),
)

@Serializable
data class SourceReference(
    val id: String,
    val title: String,
    @SerialName("official_url") val officialUrl: String,
    @SerialName("checked_at") val checkedAt: String,
    @SerialName("document_date") val documentDate: String? = null,
    @SerialName("excerpt_locator") val excerptLocator: String = "",
)

@Serializable
data class GuidanceDocument(
    val name: String,
    val status: String,
    val note: String? = null,
    @SerialName("source_id") val sourceId: String,
)

@Serializable
data class GuidanceStep(
    @SerialName("step_number") val stepNumber: Int,
    val instruction: String,
    @SerialName("official_url") val officialUrl: String? = null,
    @SerialName("source_id") val sourceId: String,
)

@Serializable
data class GuidanceResponse(
    @SerialName("scheme_id") val schemeId: String,
    @SerialName("scheme_version_id") val schemeVersionId: String,
    @SerialName("scheme_name") val schemeName: String,
    val documents: List<GuidanceDocument> = emptyList(),
    val steps: List<GuidanceStep> = emptyList(),
    @SerialName("official_application_url") val officialApplicationUrl: String,
    @SerialName("unresolved_preconditions") val unresolvedPreconditions: List<String> = emptyList(),
    val sources: List<SourceReference> = emptyList(),
    val disclaimer: String = "",
)

@Serializable
data class SavedSchemeItem(
    val id: String,
    val slug: String,
    val name: String,
    val category: String,
    @SerialName("government_level") val governmentLevel: String = "central",
    val summary: String = "",
    @SerialName("scheme_url") val schemeUrl: String? = null,
    @SerialName("portal_urls") val portalUrls: List<String> = emptyList(),
    @SerialName("saved_at") val savedAt: String = "",
)

@Serializable
data class AppCapabilities(
    val speech: Boolean = false,
    @SerialName("profile_extraction") val profileExtraction: Boolean = false,
)
