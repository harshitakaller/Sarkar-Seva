package com.sarkarseva.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sarkarseva.app.core.AppLocale
import com.sarkarseva.app.core.LocalizedCopy
import com.sarkarseva.app.domain.model.SavedSchemeItem
import com.sarkarseva.app.ui.components.OfficialLinksRow
import com.sarkarseva.app.ui.components.StatusPill
import com.sarkarseva.app.ui.components.sevaOutlinedBorder
import com.sarkarseva.app.ui.components.sevaOutlinedButtonColors
import com.sarkarseva.app.ui.theme.SevaColors
import com.sarkarseva.app.ui.viewmodel.AppTab
import com.sarkarseva.app.ui.viewmodel.MainViewModel

@Composable
fun SavedScreen(
    vm: MainViewModel,
    locale: AppLocale,
    strings: LocalizedCopy,
    savedSchemes: List<SavedSchemeItem>,
) {
    if (savedSchemes.isEmpty()) {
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
                    Text(strings.savedTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(strings.savedEmpty, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = { vm.selectTab(AppTab.BROWSE) },
                        colors = sevaOutlinedButtonColors(SevaColors.Primary),
                        border = sevaOutlinedBorder(SevaColors.Primary),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(strings.actionBrowse)
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${strings.savedTitle} (${savedSchemes.size})", style = MaterialTheme.typography.headlineMedium)
                Text(strings.savedSubtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }

        items(savedSchemes, key = { it.slug }) { item ->
            val levelLabel = if (item.governmentLevel == "central") strings.central else strings.state
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (!item.slug.contains("-") || item.slug != item.id) {
                            vm.openSchemeDetail(item.slug)
                        }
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
                            if (item.category.isNotBlank()) {
                                StatusPill(
                                    text = item.category,
                                    containerColor = SevaColors.EmeraldSoft,
                                    contentColor = SevaColors.Emerald,
                                )
                            }
                        }
                        IconButton(onClick = { vm.removeSaved(item.slug) }) {
                            Icon(
                                Icons.Filled.BookmarkRemove,
                                contentDescription = strings.removeLabel,
                                tint = SevaColors.Crimson,
                            )
                        }
                    }

                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                    if (item.summary.isNotBlank()) {
                        Text(
                            item.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OfficialLinksRow(
                        schemeUrl = item.schemeUrl,
                        portalUrls = item.portalUrls,
                        schemeButtonLabel = strings.openSchemeLink,
                        portalButtonLabel = strings.openOfficialPortal,
                    )
                }
            }
        }
    }
}
