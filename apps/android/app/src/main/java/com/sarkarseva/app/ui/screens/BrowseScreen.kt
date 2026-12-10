package com.sarkarseva.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sarkarseva.app.core.AppLocale
import com.sarkarseva.app.core.LocalizedCopy
import com.sarkarseva.app.core.ReferenceData
import com.sarkarseva.app.core.SchemeReadability
import com.sarkarseva.app.domain.model.SavedSchemeItem
import com.sarkarseva.app.ui.components.ErrorRetryCard
import com.sarkarseva.app.ui.components.OfficialLinksRow
import com.sarkarseva.app.ui.components.SaveIconButton
import com.sarkarseva.app.ui.components.StatusPill
import com.sarkarseva.app.ui.components.sevaFilterChipBorder
import com.sarkarseva.app.ui.components.sevaFilterChipColors
import com.sarkarseva.app.ui.components.sevaOutlinedBorder
import com.sarkarseva.app.ui.components.sevaOutlinedButtonColors
import com.sarkarseva.app.ui.components.sevaTextFieldColors
import com.sarkarseva.app.ui.theme.SevaColors
import com.sarkarseva.app.ui.viewmodel.CatalogueUiState
import com.sarkarseva.app.ui.viewmodel.MainViewModel

@Composable
fun BrowseScreen(
    vm: MainViewModel,
    locale: AppLocale,
    strings: LocalizedCopy,
    state: CatalogueUiState,
    savedSchemes: List<SavedSchemeItem>,
) {
    val allCategories = state.categories.ifEmpty { ReferenceData.catalogueCategories }
    val chipColors = sevaFilterChipColors()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                strings.browseEyebrow.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = SevaColors.Primary,
            )
            Text(strings.browseTitle, style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = state.query,
                onValueChange = { vm.updateSearchQuery(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SevaColors.Primary) },
                trailingIcon = {
                    if (state.query.isNotBlank()) {
                        IconButton(onClick = { vm.clearCatalogueFilters() }) {
                            Icon(Icons.Filled.Close, contentDescription = strings.clearFilters, tint = SevaColors.Ink)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = sevaTextFieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.loadCatalogue(reset = true) }),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    null to strings.allLevels,
                    "central" to strings.central,
                    "state" to strings.state,
                ).forEach { (level, label) ->
                    val selected = state.selectedLevel == level
                    FilterChip(
                        selected = selected,
                        onClick = { vm.applyCategoryAndLevel(state.selectedCategory, level) },
                        colors = chipColors,
                        border = sevaFilterChipBorder(selected),
                        label = { Text(label, fontWeight = FontWeight.SemiBold) },
                    )
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { vm.loadCatalogue(reset = true) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SevaColors.Primary, contentColor = Color.White),
                ) {
                    Text(strings.searchButton, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val allSelected = state.selectedCategory == null
                FilterChip(
                    selected = allSelected,
                    onClick = { vm.applyCategoryAndLevel(null, state.selectedLevel) },
                    colors = chipColors,
                    border = sevaFilterChipBorder(allSelected),
                    label = { Text(strings.allCategories, fontWeight = FontWeight.SemiBold) },
                )
                allCategories.forEach { cat ->
                    val selected = state.selectedCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = if (selected) null else cat
                            vm.applyCategoryAndLevel(next, state.selectedLevel)
                        },
                        colors = chipColors,
                        border = sevaFilterChipBorder(selected),
                        label = { Text(ReferenceData.translateCatalogueCategory(cat, locale), fontWeight = FontWeight.Medium) },
                    )
                }
            }

            if (state.loading || state.loadingMore) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = SevaColors.Primary,
                )
            }

            if (state.items.isNotEmpty() || !state.loading) {
                Text(
                    text = "${strings.pageShowing} ${state.items.size} / ${state.total} ${strings.resultsCountPrefix}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SevaColors.Ink,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (state.loading && state.items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(color = SevaColors.Primary)
                    Text(strings.loadingSchemes, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else if (state.error != null && state.items.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                ErrorRetryCard(
                    message = state.error,
                    retryLabel = strings.retry,
                    onRetry = { vm.loadCatalogue(reset = true) },
                )
            }
        } else if (state.items.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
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
                        Text(strings.emptyTitle, style = MaterialTheme.typography.titleMedium)
                        Text(strings.emptySubtitle, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(
                            onClick = { vm.clearCatalogueFilters() },
                            colors = sevaOutlinedButtonColors(SevaColors.Primary),
                            border = sevaOutlinedBorder(SevaColors.Primary),
                        ) {
                            Text(strings.clearFilters, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = { it.slug }) { item ->
                    val isSaved = savedSchemes.any { it.slug == item.slug }
                    val levelLabel = if (item.governmentLevel == "central") strings.central else strings.state
                    val formatted = SchemeReadability.formatSchemeTitle(item.name)
                    val preview = SchemeReadability.cleanSummaryPreview(item.summary, item.name)
                    val schemeUrl = SchemeReadability.buildSchemePageUrl(item.slug, item.schemeUrl)
                    val portals = SchemeReadability.extractPortalLinks(listOf(item.summary), item.portalUrls)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.openSchemeDetail(item.slug) },
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    StatusPill(
                                        text = levelLabel,
                                        containerColor = SevaColors.SurfaceMuted,
                                        contentColor = SevaColors.Ink,
                                    )
                                    StatusPill(
                                        text = item.category,
                                        containerColor = SevaColors.EmeraldSoft,
                                        contentColor = SevaColors.Emerald,
                                    )
                                }
                                SaveIconButton(
                                    saved = isSaved,
                                    onToggle = { vm.toggleSavedCatalogue(item) },
                                )
                            }

                            Text(formatted.title, style = MaterialTheme.typography.titleMedium)
                            if (!formatted.umbrella.isNullOrBlank()) {
                                Text(
                                    text = "${strings.underSchemeLabel}: ${formatted.umbrella}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SevaColors.Primary,
                                )
                            }
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SevaColors.Ink,
                            )
                            OfficialLinksRow(
                                schemeUrl = schemeUrl,
                                portalUrls = portals.map { it.url },
                                richPortalLinks = portals,
                                schemeButtonLabel = strings.openSchemeLink,
                                portalButtonLabel = strings.openOfficialPortal,
                            )
                        }
                    }
                }

                if (state.hasMore) {
                    item {
                        OutlinedButton(
                            onClick = { vm.loadCatalogue(reset = false) },
                            enabled = !state.loadingMore,
                            colors = sevaOutlinedButtonColors(SevaColors.Primary),
                            border = sevaOutlinedBorder(SevaColors.Primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = if (state.loadingMore) strings.loadingSchemes else "${strings.next} →",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
