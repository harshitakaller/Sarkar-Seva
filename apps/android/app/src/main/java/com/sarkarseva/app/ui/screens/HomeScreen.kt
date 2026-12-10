package com.sarkarseva.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarkarseva.app.core.AppLocale
import com.sarkarseva.app.core.LocalizedCopy
import com.sarkarseva.app.core.ReferenceData
import com.sarkarseva.app.ui.components.DisclaimerCard
import com.sarkarseva.app.ui.components.StatusPill
import com.sarkarseva.app.ui.components.openExternalUrl
import com.sarkarseva.app.ui.components.sevaOutlinedBorder
import com.sarkarseva.app.ui.components.sevaOutlinedButtonColors
import com.sarkarseva.app.ui.components.sevaTextFieldColors
import com.sarkarseva.app.ui.theme.SevaColors
import com.sarkarseva.app.ui.viewmodel.AppTab
import com.sarkarseva.app.ui.viewmodel.AuthUiState
import com.sarkarseva.app.ui.viewmodel.MainViewModel
import com.sarkarseva.app.ui.viewmodel.ProfileMatchingUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    vm: MainViewModel,
    locale: AppLocale,
    strings: LocalizedCopy,
    authState: AuthUiState,
    profileState: ProfileMatchingUiState,
    savedCount: Int,
) {
    val context = LocalContext.current
    var quickQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 1. Exact Website HeroSection
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                border = BorderStroke(1.dp, SevaColors.Line),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = Color(0xFFFFF3E8),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Filled.Shield,
                                contentDescription = null,
                                tint = SevaColors.Primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = strings.heroIndependence,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SevaColors.Primary,
                            )
                        }
                    }

                    Text(
                        text = buildAnnotatedString {
                            append(strings.heroLead)
                            append("\n")
                            withStyle(
                                SpanStyle(
                                    color = SevaColors.Primary,
                                    fontStyle = FontStyle.Italic,
                                    fontFamily = FontFamily.Serif,
                                )
                            ) {
                                append(strings.heroAccent)
                            }
                        },
                        style = MaterialTheme.typography.headlineLarge,
                    )

                    Text(
                        text = strings.heroBody,
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    OutlinedTextField(
                        value = quickQuery,
                        onValueChange = { quickQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SevaColors.Primary) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = sevaTextFieldColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { vm.searchCatalogueAndNavigate(query = quickQuery) }
                        ),
                    )

                    Button(
                        onClick = { vm.searchCatalogueAndNavigate(query = quickQuery) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SevaColors.Primary, contentColor = Color.White),
                    ) {
                        Text(strings.searchButton, fontWeight = FontWeight.Bold)
                    }

                    // Popular search chips matching HeroSection
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${strings.popularLabel}:",
                            style = MaterialTheme.typography.labelMedium,
                            color = SevaColors.Ink,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            strings.popularTerms.forEach { term ->
                                AssistChip(
                                    onClick = { vm.searchCatalogueAndNavigate(query = term) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = SevaColors.CreamBg,
                                        labelColor = SevaColors.Ink,
                                    ),
                                    border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                                    label = { Text(term, fontWeight = FontWeight.Medium) },
                                )
                            }
                        }
                    }

                    // Website Hero action links
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HeroActionLink(strings.actionBrowse) { vm.selectTab(AppTab.BROWSE) }
                        HeroActionLink(strings.actionFindMine) { vm.selectTab(AppTab.DISCOVER) }
                        HeroActionLink(strings.actionAssistant) { vm.setAssistantOpen(true) }
                    }
                }
            }
        }

        // 2. Account / Dashboard Sync Card
        item {
            Card(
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (profileState.confirmed) Icons.Filled.CheckCircle else Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = if (profileState.confirmed) SevaColors.Emerald else SevaColors.Primary,
                                modifier = Modifier.size(26.dp),
                            )
                            Column {
                                Text(
                                    text = authState.user?.name ?: strings.yourProfileTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                val statusText = when {
                                    profileState.confirmed -> strings.statusConfirmed
                                    profileState.draftFacts.hasAnyFact() -> strings.statusDraft
                                    else -> strings.noProfileBody
                                }
                                Text(statusText, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            }
                        }
                        if (authState.user == null) {
                            OutlinedButton(
                                onClick = { vm.setAuthDialogVisible(true) },
                                colors = sevaOutlinedButtonColors(SevaColors.Primary),
                                border = sevaOutlinedBorder(SevaColors.Primary),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(strings.signIn, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            StatusPill(strings.statusConfirmed, SevaColors.EmeraldSoft, SevaColors.Emerald)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                if (profileState.confirmed) vm.selectTab(AppTab.MATCHES)
                                else vm.selectTab(AppTab.DISCOVER)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SevaColors.Ink, contentColor = Color.White),
                        ) {
                            Text(
                                if (profileState.confirmed) strings.navMatches else strings.createProfileAction,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        OutlinedButton(
                            onClick = { vm.selectTab(AppTab.SAVED) },
                            colors = sevaOutlinedButtonColors(SevaColors.Ink),
                            border = sevaOutlinedBorder(SevaColors.Ink),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("${strings.navSaved} ($savedCount)", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 3. Benefits Strip (matching BenefitsStrip.tsx)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                strings.benefits.forEach { b ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(b.title, style = MaterialTheme.typography.titleMedium)
                            Text(b.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // 4. How It Works (3 steps matching HowItWorks.tsx)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.howEyebrow.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = SevaColors.Primary,
                )
                Text(strings.howTitle, style = MaterialTheme.typography.headlineMedium)
                Text(strings.howLead, style = MaterialTheme.typography.bodyMedium)

                strings.howSteps.forEachIndexed { idx, step ->
                    val num = (idx + 1).toString().padStart(2, '0')
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (idx == 0) vm.selectTab(AppTab.DISCOVER)
                                else vm.selectTab(AppTab.MATCHES)
                            },
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StatusPill(
                                    text = "${strings.howStepPrefix} $num",
                                    containerColor = Color(0xFFFFF3E8),
                                    contentColor = SevaColors.Primary,
                                )
                            }
                            Text(step.title, style = MaterialTheme.typography.titleMedium)
                            Text(step.text, style = MaterialTheme.typography.bodyMedium)
                            if (idx == 0) {
                                Surface(
                                    color = SevaColors.CreamBg,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, SevaColors.Line),
                                ) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text(
                                            strings.forExample.uppercase(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SevaColors.MutedInk,
                                        )
                                        Text(
                                            "“${strings.examplePrompt}”",
                                            fontSize = 12.sp,
                                            fontStyle = FontStyle.Italic,
                                            color = SevaColors.Ink,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${step.linkOrTag} →",
                                color = SevaColors.Primary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // 5. Popular Categories (matching PopularCategories.tsx)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.categoriesTitle, style = MaterialTheme.typography.headlineMedium)
                        Text(strings.categoriesLead, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "${strings.viewAllSchemes} →",
                        color = SevaColors.Primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { vm.searchCatalogueAndNavigate(query = "", category = null) },
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ReferenceData.interestCategories(locale).forEach { (key, label) ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth(0.48f)
                                .clickable {
                                    vm.searchCatalogueAndNavigate(query = ReferenceData.interestQueryFor(key), category = null)
                                },
                            colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                            border = BorderStroke(1.dp, SevaColors.Line),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(strings.categorySchemesSuffix, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // 6. Trusted Official Sources (matching TrustedSources.tsx)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.sourcesTitle, style = MaterialTheme.typography.headlineMedium)
                Text(strings.sourcesLead, style = MaterialTheme.typography.bodyMedium)

                listOf(
                    strings.ministryAgriculture to "https://agricoop.gov.in/",
                    strings.ministryEducation to "https://www.education.gov.in/",
                    strings.ministryRural to "https://rural.gov.in/",
                    "${strings.nationalPortal} (${strings.governmentOfIndia})" to "https://www.india.gov.in/",
                ).forEach { (title, url) ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openExternalUrl(context, url) },
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = SevaColors.Primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E8)),
                    border = BorderStroke(1.dp, SevaColors.Line),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(strings.sourcesCalloutTitle, style = MaterialTheme.typography.titleMedium)
                        Text(strings.sourcesCalloutText, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${strings.sourcesCalloutLink} →",
                            color = SevaColors.Primary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { vm.selectTab(AppTab.DISCOVER) },
                        )
                    }
                }
            }
        }

        // 7. Application Guidance (matching ApplicationGuidance.tsx)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    strings.guidanceEyebrow.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = SevaColors.Primary,
                )
                Text(strings.guidanceTitle, style = MaterialTheme.typography.headlineMedium)
                Text(strings.guidanceLead, style = MaterialTheme.typography.bodyMedium)

                strings.guidanceSteps.forEachIndexed { idx, step ->
                    val stepNum = (idx + 1).toString().padStart(2, '0')
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            StatusPill(
                                text = stepNum,
                                containerColor = Color(0xFFFFF3E8),
                                contentColor = SevaColors.Primary,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(step.title, style = MaterialTheme.typography.titleMedium)
                                Text(step.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        item {
            DisclaimerCard(strings.disclaimer)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HeroActionLink(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = Color.Transparent,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = SevaColors.Primary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = SevaColors.Primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
