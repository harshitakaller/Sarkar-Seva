package com.sarkarseva.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sarkarseva.app.core.AppLocale
import com.sarkarseva.app.core.LocalizedCopy
import com.sarkarseva.app.core.SchemeReadability
import com.sarkarseva.app.domain.model.CatalogueDetail
import com.sarkarseva.app.domain.model.CatalogueSummary
import com.sarkarseva.app.domain.model.SavedSchemeItem
import com.sarkarseva.app.ui.components.DisclaimerCard
import com.sarkarseva.app.ui.components.OfficialLinksRow
import com.sarkarseva.app.ui.components.SaveIconButton
import com.sarkarseva.app.ui.components.StatusPill
import com.sarkarseva.app.ui.components.openExternalUrl
import com.sarkarseva.app.ui.components.sevaOutlinedBorder
import com.sarkarseva.app.ui.components.sevaOutlinedButtonColors
import com.sarkarseva.app.ui.theme.SevaColors
import com.sarkarseva.app.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchemeDetailScreen(
    vm: MainViewModel,
    locale: AppLocale,
    strings: LocalizedCopy,
    detail: CatalogueDetail?,
    loading: Boolean,
    error: String?,
    savedSchemes: List<SavedSchemeItem>,
) {
    val context = LocalContext.current
    val checkedMap by vm.checkedDocs.collectAsStateWithLifecycle()

    LaunchedEffect(detail?.slug) {
        detail?.slug?.let { vm.loadChecklist(it) }
    }

    Scaffold(
        containerColor = SevaColors.CreamBg,
        topBar = {
            TopAppBar(
                title = { Text(strings.schemeDetailsTitle, maxLines = 1, color = SevaColors.Ink) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SevaColors.SurfaceWhite,
                    navigationIconContentColor = SevaColors.Ink,
                ),
                navigationIcon = {
                    IconButton(onClick = { vm.closeSchemeDetail() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel)
                    }
                },
                actions = {
                    if (detail != null) {
                        val isSaved = savedSchemes.any { it.slug == detail.slug }
                        SaveIconButton(
                            saved = isSaved,
                            onToggle = {
                                vm.toggleSavedCatalogue(
                                    CatalogueSummary(
                                        slug = detail.slug,
                                        name = detail.name,
                                        category = detail.category,
                                        governmentLevel = detail.governmentLevel,
                                        summary = detail.summary,
                                        verificationStatus = detail.verificationStatus,
                                        schemeUrl = detail.schemeUrl,
                                        portalUrls = detail.portalUrls,
                                    )
                                )
                            },
                        )
                    }
                },
            )
        },
    ) { padding ->
        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = SevaColors.Primary)
                        Text(strings.loadingSchemes, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            error != null || detail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(16.dp),
                ) {
                    Text(error ?: strings.unavailableText, color = SevaColors.Crimson)
                }
            }
            else -> {
                val formatted = SchemeReadability.formatSchemeTitle(detail.name)
                val quickFacts = SchemeReadability.extractQuickFacts(detail)
                val application = SchemeReadability.parseApplicationSteps(detail.application)
                val docItems = SchemeReadability.extractDocumentItems(detail.documents)
                val checkedSet = checkedMap[detail.slug].orEmpty()
                val schemeUrl = SchemeReadability.buildSchemePageUrl(detail.slug, detail.schemeUrl)
                val portalLinks = SchemeReadability.extractPortalLinks(
                    listOf(detail.application, detail.summary, detail.benefits, detail.eligibility, detail.documents),
                    detail.portalUrls,
                )
                val levelLabel = if (detail.governmentLevel == "central") strings.central else strings.state
                val applyModeLabel = when (quickFacts.applyMode) {
                    "online" -> strings.applyOnlineLabel
                    "offline" -> strings.applyOfflineLabel
                    "both" -> strings.applyBothLabel
                    else -> null
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header + umbrella scheme
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = levelLabel,
                            containerColor = SevaColors.SurfaceMuted,
                            contentColor = SevaColors.Ink,
                        )
                        StatusPill(
                            text = detail.category,
                            containerColor = SevaColors.EmeraldSoft,
                            contentColor = SevaColors.Emerald,
                        )
                        StatusPill(
                            text = strings.unverifiedBadge,
                            containerColor = SevaColors.AmberSoft,
                            contentColor = SevaColors.Amber,
                        )
                    }

                    Text(formatted.title, style = MaterialTheme.typography.headlineMedium)

                    if (!formatted.umbrella.isNullOrBlank()) {
                        Text(
                            text = "${strings.underSchemeLabel}: ${formatted.umbrella}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SevaColors.Primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    OfficialLinksRow(
                        schemeUrl = schemeUrl,
                        portalUrls = portalLinks.map { it.url },
                        richPortalLinks = portalLinks,
                        schemeButtonLabel = strings.openSchemeLink,
                        portalButtonLabel = strings.openOfficialPortal,
                    )

                    // At a Glance (same clean 4-part summary card as RecordDetail.tsx)
                    if (quickFacts.benefitHighlight != null ||
                        quickFacts.eligibilityHighlight != null ||
                        applyModeLabel != null ||
                        quickFacts.department != null ||
                        quickFacts.documentCount > 0
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F2)),
                            border = BorderStroke(1.dp, SevaColors.Primary.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = strings.quickGlanceTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SevaColors.Primary,
                                )
                                quickFacts.benefitHighlight?.let {
                                    GlanceRow(strings.keyBenefitLabel, it)
                                }
                                quickFacts.eligibilityHighlight?.let {
                                    GlanceRow(strings.whoCanApplyLabel, it)
                                }
                                applyModeLabel?.let {
                                    GlanceRow(strings.howToApplyModeLabel, it)
                                }
                                if (quickFacts.documentCount > 0) {
                                    GlanceRow(
                                        strings.documentsHeading,
                                        strings.documentsCountTemplate.replace("{count}", quickFacts.documentCount.toString()),
                                    )
                                }
                                quickFacts.department?.let {
                                    GlanceRow(strings.runByLabel, it)
                                }
                            }
                        }
                    }

                    // Overview, Benefits, Eligibility formatted into clean readable bullet points
                    BulletSectionCard(
                        title = strings.overviewHeading,
                        rawText = detail.summary,
                        unavailable = strings.unavailableText,
                    )
                    BulletSectionCard(
                        title = strings.benefitsHeading,
                        rawText = detail.benefits,
                        unavailable = strings.unavailableText,
                    )
                    BulletSectionCard(
                        title = strings.eligibilityHeading,
                        rawText = detail.eligibility,
                        unavailable = strings.unavailableText,
                    )

                    // Application Guidance (numbered Step 01, 02, ... cards)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(strings.applicationHeading, style = MaterialTheme.typography.titleMedium, color = SevaColors.Primary)
                            if (application.items.isEmpty()) {
                                Text(strings.unavailableText, style = MaterialTheme.typography.bodyMedium)
                            } else if (application.isSteps) {
                                application.items.forEachIndexed { idx, step ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        StatusPill(
                                            text = (idx + 1).toString().padStart(2, '0'),
                                            containerColor = Color(0xFFFFF3E8),
                                            contentColor = SevaColors.Primary,
                                        )
                                        Text(
                                            text = step,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (idx < application.items.lastIndex) {
                                        HorizontalDivider(color = SevaColors.Line)
                                    }
                                }
                            } else {
                                BulletList(application.items)
                            }
                        }
                    }

                    // Interactive Documents Checklist (matching PreparationChecklist.tsx)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(strings.documentsHeading, style = MaterialTheme.typography.titleMedium, color = SevaColors.Primary)
                            if (docItems.isNotEmpty()) {
                                Text(strings.checklistTitle, style = MaterialTheme.typography.labelMedium, color = SevaColors.Ink)
                                Text(strings.checklistNote, style = MaterialTheme.typography.bodyMedium, fontSize = 12.sp)
                                docItems.forEach { doc ->
                                    val isChecked = doc in checkedSet
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { vm.toggleChecklistItem(detail.slug, doc) }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { vm.toggleChecklistItem(detail.slug, doc) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = SevaColors.Emerald,
                                                uncheckedColor = SevaColors.Ink,
                                            ),
                                        )
                                        Text(
                                            text = doc,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            } else if (detail.documents.isNotBlank()) {
                                val pts = SchemeReadability.parseBulletPoints(detail.documents)
                                BulletList(pts)
                            } else {
                                Text(strings.unavailableText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    // Official Sources & myScheme directory
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(strings.sourceHeading, style = MaterialTheme.typography.titleMedium, color = SevaColors.Primary)
                            OfficialLinksRow(
                                schemeUrl = schemeUrl,
                                portalUrls = portalLinks.map { it.url },
                                richPortalLinks = portalLinks,
                                schemeButtonLabel = strings.openSchemeLink,
                                portalButtonLabel = strings.openOfficialPortal,
                            )
                            OutlinedButton(
                                onClick = { openExternalUrl(context, "https://www.myscheme.gov.in/search") },
                                colors = sevaOutlinedButtonColors(SevaColors.Ink),
                                border = sevaOutlinedBorder(SevaColors.Ink),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(strings.mySchemeDirectoryLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.size(6.dp))
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    DisclaimerCard(strings.disclaimer)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun GlanceRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = SevaColors.Primary,
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = SevaColors.Ink)
    }
}

@Composable
private fun BulletSectionCard(title: String, rawText: String, unavailable: String) {
    val points = SchemeReadability.parseBulletPoints(rawText)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
        border = BorderStroke(1.dp, SevaColors.Line),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = SevaColors.Primary)
            if (points.isEmpty()) {
                Text(unavailable, style = MaterialTheme.typography.bodyMedium)
            } else if (points.size == 1) {
                Text(points.first(), style = MaterialTheme.typography.bodyLarge)
            } else {
                BulletList(points)
            }
        }
    }
}

@Composable
private fun BulletList(points: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        points.forEach { point ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = SevaColors.Emerald,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(14.dp),
                )
                Text(
                    text = point,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
