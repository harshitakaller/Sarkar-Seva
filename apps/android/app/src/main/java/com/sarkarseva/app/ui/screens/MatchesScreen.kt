package com.sarkarseva.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sarkarseva.app.core.AppLocale
import com.sarkarseva.app.core.LocalizedCopy
import com.sarkarseva.app.core.ReferenceData
import com.sarkarseva.app.domain.model.NextQuestion
import com.sarkarseva.app.domain.model.SavedSchemeItem
import com.sarkarseva.app.domain.model.SchemeMatch
import com.sarkarseva.app.ui.components.DisclaimerCard
import com.sarkarseva.app.ui.components.ErrorRetryCard
import com.sarkarseva.app.ui.components.OfficialLinksRow
import com.sarkarseva.app.ui.components.SaveIconButton
import com.sarkarseva.app.ui.components.StatusPill
import com.sarkarseva.app.ui.components.VerdictBadge
import com.sarkarseva.app.ui.components.sevaFilterChipBorder
import com.sarkarseva.app.ui.components.sevaFilterChipColors
import com.sarkarseva.app.ui.components.sevaOutlinedBorder
import com.sarkarseva.app.ui.components.sevaOutlinedButtonColors
import com.sarkarseva.app.ui.components.sevaTextFieldColors
import com.sarkarseva.app.ui.theme.SevaColors
import com.sarkarseva.app.ui.viewmodel.AppTab
import com.sarkarseva.app.ui.viewmodel.MainViewModel
import com.sarkarseva.app.ui.viewmodel.ProfileMatchingUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchesScreen(
    vm: MainViewModel,
    locale: AppLocale,
    strings: LocalizedCopy,
    state: ProfileMatchingUiState,
    savedSchemes: List<SavedSchemeItem>,
) {
    when {
        state.hydrating || state.confirming -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = SevaColors.Primary)
                    Text(strings.loadingMatches, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        !state.confirmed -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                    border = BorderStroke(1.dp, SevaColors.Line),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (state.draftFacts.hasAnyFact()) strings.draftProfileTitle else strings.noProfileTitle,
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = if (state.draftFacts.hasAnyFact()) strings.draftProfileBody else strings.noProfileBody,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (state.draftFacts.hasAnyFact()) {
                            Button(
                                onClick = { vm.confirmProfileAndMatch(navigateToMatches = false) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = SevaColors.Primary),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(strings.confirmAndMatch)
                            }
                        }
                        OutlinedButton(
                            onClick = { vm.selectTab(AppTab.DISCOVER) },
                            colors = sevaOutlinedButtonColors(SevaColors.Ink),
                            border = sevaOutlinedBorder(SevaColors.Ink),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(strings.createProfileAction, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        else -> {
            val allResults = state.matchesResponse?.results.orEmpty()
            val visibleResults = if (state.matchFilter == "all") {
                allResults
            } else {
                allResults.filter { it.status == state.matchFilter }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            strings.matchesEyebrow.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = SevaColors.Primary,
                        )
                        Text(strings.matchesTitle, style = MaterialTheme.typography.headlineMedium)
                        Text(strings.matchesLead, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                // Confirmed profile summary bar
                item {
                    val f = state.confirmedFacts ?: state.draftFacts
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(strings.yourProfileTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = strings.editLabel,
                                    color = SevaColors.Primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { vm.selectTab(AppTab.DISCOVER) },
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                f.age?.let { StatusPill("${strings.fieldAge}: $it", SevaColors.SurfaceMuted, SevaColors.Ink) }
                                f.stateCode?.let { StatusPill(ReferenceData.stateName(it, locale), SevaColors.SurfaceMuted, SevaColors.Ink) }
                                f.familyIncomeInr?.let { StatusPill("₹$it", SevaColors.SurfaceMuted, SevaColors.Ink) }
                                f.occupation?.let { StatusPill(it, SevaColors.SurfaceMuted, SevaColors.Ink) }
                                f.category?.let { StatusPill(it, SevaColors.EmeraldSoft, SevaColors.Emerald) }
                                if (f.isStudent == true) StatusPill(strings.fieldStudent, SevaColors.SurfaceMuted, SevaColors.Ink)
                                f.gender?.let { StatusPill(it, SevaColors.SurfaceMuted, SevaColors.Ink) }
                                f.socialCategory?.let { StatusPill(it, SevaColors.SurfaceMuted, SevaColors.Ink) }
                            }
                        }
                    }
                }

                // Follow-up adaptive question card
                val question = state.nextQuestion
                if (question?.question != null && question.field != null) {
                    item {
                        FollowUpQuestionCard(
                            question = question,
                            strings = strings,
                            submitting = state.questionSubmitting,
                            notice = state.questionNotice,
                            error = state.questionError,
                            onSubmit = { answerVal ->
                                vm.submitFollowUpAnswer(question.field, answerVal)
                            },
                        )
                    }
                }

                // Filter chips
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "all" to "${strings.allStatuses} (${allResults.size})",
                            "all_checked_conditions_met" to strings.verdictMet,
                            "needs_information" to strings.verdictNeedsInfo,
                            "manual_review" to strings.verdictManual,
                            "not_eligible" to strings.verdictNotEligible,
                        ).forEach { (key, label) ->
                            val selected = state.matchFilter == key
                            FilterChip(
                                selected = selected,
                                colors = sevaFilterChipColors(),
                                border = sevaFilterChipBorder(selected),
                                onClick = { vm.setMatchFilter(key) },
                                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                            )
                        }
                    }
                }

                when {
                    state.matching && state.matchesResponse == null -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(color = SevaColors.Primary)
                                    Text(strings.loadingMatches, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    state.matchError != null && state.matchesResponse == null -> {
                        item {
                            ErrorRetryCard(
                                message = state.matchError,
                                retryLabel = strings.retry,
                                onRetry = { vm.rematch() },
                            )
                        }
                    }
                    visibleResults.isEmpty() -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                                border = BorderStroke(1.dp, SevaColors.Line),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(strings.noMatchesTitle, style = MaterialTheme.typography.titleMedium)
                                    Text(strings.noMatchesBody, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    else -> {
                        items(visibleResults, key = { "${it.schemeId}-${it.schemeVersionId}" }) { match ->
                            val isSaved = savedSchemes.any {
                                it.id == match.schemeId || (match.slug != null && it.slug == match.slug)
                            }
                            MatchResultCard(
                                match = match,
                                strings = strings,
                                isSaved = isSaved,
                                onToggleSave = { vm.toggleSavedMatch(match) },
                                onOpenDetail = { match.slug?.let { vm.openSchemeDetail(it) } },
                                onOpenGuidance = { vm.loadVerifiedGuidance(match.schemeId) },
                            )
                        }
                    }
                }

                item {
                    DisclaimerCard(strings.disclaimer)
                }
            }
        }
    }
}

@Composable
private fun FollowUpQuestionCard(
    question: NextQuestion,
    strings: LocalizedCopy,
    submitting: Boolean,
    notice: String?,
    error: String?,
    onSubmit: (Any?) -> Unit,
) {
    var selectedOption by remember(question.field, question.question) { mutableStateOf("") }
    var textValue by remember(question.field, question.question) { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
        border = BorderStroke(1.5.dp, SevaColors.Primary.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = SevaColors.Primary)
                Text(strings.followUpTitle, style = MaterialTheme.typography.labelMedium, color = SevaColors.Primary)
            }

            Text(question.question.orEmpty(), style = MaterialTheme.typography.titleMedium)
            if (!question.reason.isNullOrBlank()) {
                Text(question.reason, style = MaterialTheme.typography.bodyMedium)
            }

            if (question.answerType == "single_choice") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    question.options.forEach { option ->
                        val label = when (option.lowercase()) {
                            "yes", "true" -> strings.yesOption
                            "no", "false" -> strings.noOption
                            "not_sure" -> strings.notSureOption
                            else -> option.replace("_", " ").replaceFirstChar { it.uppercase() }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !submitting) { selectedOption = option }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedOption == option,
                                onClick = { if (!submitting) selectedOption = option },
                            )
                            Text(text = label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = sevaTextFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (question.answerType == "number") KeyboardType.Number else KeyboardType.Text
                    ),
                    placeholder = { Text(strings.answerPlaceholder) },
                    shape = RoundedCornerShape(10.dp),
                )
            }

            if (!notice.isNullOrBlank()) {
                Text(notice, color = SevaColors.Emerald, style = MaterialTheme.typography.bodyMedium)
            }
            if (!error.isNullOrBlank()) {
                Text(error, color = SevaColors.Crimson, style = MaterialTheme.typography.bodyMedium)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val canSubmit = if (question.answerType == "single_choice") {
                    selectedOption.isNotBlank()
                } else {
                    textValue.isNotBlank()
                }
                Button(
                    onClick = {
                        val parsed: Any? = when (question.answerType) {
                            "single_choice" -> when (selectedOption) {
                                "true" -> true
                                "false" -> false
                                else -> selectedOption
                            }
                            "number" -> textValue.toDoubleOrNull()?.let { d ->
                                if (d % 1.0 == 0.0) d.toInt() else d
                            } ?: textValue
                            else -> textValue.trim()
                        }
                        onSubmit(parsed)
                    },
                    enabled = canSubmit && !submitting,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SevaColors.Primary,
                        contentColor = Color.White,
                        disabledContainerColor = SevaColors.Primary.copy(alpha = 0.45f),
                        disabledContentColor = Color.White,
                    ),
                ) {
                    Text(strings.submitAnswer, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onSubmit(null) },
                    enabled = !submitting,
                    colors = sevaOutlinedButtonColors(SevaColors.Ink),
                    border = sevaOutlinedBorder(SevaColors.Ink),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(strings.skipQuestion, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MatchResultCard(
    match: SchemeMatch,
    strings: LocalizedCopy,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onOpenDetail: () -> Unit,
    onOpenGuidance: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
        border = BorderStroke(1.dp, SevaColors.Line),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VerdictBadge(match.status, strings)
                    StatusPill(
                        text = if (match.verificationStatus == "verified") strings.verifiedRulesLabel else strings.preliminaryLabel,
                        containerColor = SevaColors.SurfaceMuted,
                        contentColor = SevaColors.MutedInk,
                    )
                }
                SaveIconButton(saved = isSaved, onToggle = onToggleSave)
            }

            Text(match.schemeName, style = MaterialTheme.typography.titleLarge)

            if (!match.benefitText.isNullOrBlank()) {
                Text(match.benefitText, style = MaterialTheme.typography.bodyMedium)
            }

            if (match.matchingReasons.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    match.matchingReasons.take(3).forEach { reason ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Filled.CheckCircleOutline,
                                contentDescription = null,
                                tint = SevaColors.Emerald,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(reason, style = MaterialTheme.typography.bodyMedium, color = SevaColors.Ink)
                        }
                    }
                }
            }

            OfficialLinksRow(
                schemeUrl = match.schemeUrl,
                portalUrls = match.portalUrls.ifEmpty { match.officialSourceUrls },
                schemeButtonLabel = strings.openSchemeLink,
                portalButtonLabel = strings.openOfficialPortal,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.clickable { expanded = !expanded },
                    color = Color.Transparent,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (expanded) strings.hideConditions else strings.showConditions,
                            color = SevaColors.Primary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = SevaColors.Primary,
                        )
                    }
                }

                if (match.slug != null) {
                    Text(
                        text = "${strings.fullRecordLink} →",
                        color = SevaColors.Ink,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onOpenDetail() },
                    )
                } else if (match.verificationStatus == "verified") {
                    Text(
                        text = "${strings.applyGuidanceLink} →",
                        color = SevaColors.Emerald,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onOpenGuidance() },
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    if (!match.documentsText.isNullOrBlank()) {
                        Text(strings.documentsHeading, style = MaterialTheme.typography.labelMedium, color = SevaColors.Primary)
                        Text(match.documentsText, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (!match.applicationText.isNullOrBlank()) {
                        Text(strings.applicationHeading, style = MaterialTheme.typography.labelMedium, color = SevaColors.Primary)
                        Text(match.applicationText, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (match.matchedRules.isNotEmpty()) {
                        Text(strings.passedLabel, style = MaterialTheme.typography.labelMedium, color = SevaColors.Emerald)
                        match.matchedRules.forEach { r ->
                            Text("• ${r.reason}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (match.unknownRules.isNotEmpty()) {
                        Text(strings.missingLabel, style = MaterialTheme.typography.labelMedium, color = SevaColors.Amber)
                        match.unknownRules.forEach { r ->
                            Text("• ${r.reason}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (match.failedRules.isNotEmpty()) {
                        Text(strings.failedLabel, style = MaterialTheme.typography.labelMedium, color = SevaColors.Crimson)
                        match.failedRules.forEach { r ->
                            Text("• ${r.reason}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
