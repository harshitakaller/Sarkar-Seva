package com.sarkarseva.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarkarseva.app.core.LocalizedCopy
import com.sarkarseva.app.core.PortalLink
import com.sarkarseva.app.ui.theme.SevaColors
import kotlin.math.cos
import kotlin.math.sin

fun openExternalUrl(context: Context, rawUrl: String) {
    val cleanUrl = rawUrl.trim()
    if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
        Toast.makeText(context, "Invalid link URL", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = Uri.parse(cleanUrl)
    runCatching {
        val customTabs = CustomTabsIntent.Builder().setShowTitle(true).build()
        customTabs.launchUrl(context, uri)
    }.onFailure {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "No browser app found to open link", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun sevaTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = SevaColors.Ink,
    unfocusedTextColor = SevaColors.Ink,
    disabledTextColor = SevaColors.MutedInk,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    focusedBorderColor = SevaColors.Primary,
    unfocusedBorderColor = Color(0xFF94A3B8),
    focusedLabelColor = SevaColors.Primary,
    unfocusedLabelColor = SevaColors.Ink,
    focusedPlaceholderColor = SevaColors.MutedInk,
    unfocusedPlaceholderColor = SevaColors.MutedInk,
    cursorColor = SevaColors.Primary,
)

@Composable
fun sevaFilterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Color.White,
    labelColor = SevaColors.Ink,
    iconColor = SevaColors.Ink,
    selectedContainerColor = SevaColors.Primary,
    selectedLabelColor = Color.White,
    selectedLeadingIconColor = Color.White,
)

@Composable
fun sevaFilterChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = Color(0xFFCBD5E1),
    selectedBorderColor = SevaColors.Primary,
    borderWidth = 1.dp,
    selectedBorderWidth = 1.dp,
)

@Composable
fun sevaOutlinedButtonColors(tint: Color = SevaColors.Primary) =
    ButtonDefaults.outlinedButtonColors(
        containerColor = Color.White,
        contentColor = tint,
        disabledContainerColor = SevaColors.SurfaceMuted,
        disabledContentColor = SevaColors.MutedInk,
    )

fun sevaOutlinedBorder(tint: Color = SevaColors.Primary) =
    BorderStroke(1.3.dp, tint)

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun VerdictBadge(
    status: String,
    strings: LocalizedCopy,
    modifier: Modifier = Modifier,
) {
    val (label, bg, fg) = when (status) {
        "all_checked_conditions_met" -> Triple(strings.verdictMet, SevaColors.EmeraldSoft, SevaColors.Emerald)
        "needs_information" -> Triple(strings.verdictNeedsInfo, SevaColors.AmberSoft, SevaColors.Amber)
        "not_eligible" -> Triple(strings.verdictNotEligible, SevaColors.CrimsonSoft, SevaColors.Crimson)
        else -> Triple(strings.verdictManual, SevaColors.SlateSoft, SevaColors.Slate)
    }
    StatusPill(text = label, containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun SaveIconButton(
    saved: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onToggle, modifier = modifier) {
        Icon(
            imageVector = if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
            contentDescription = null,
            tint = if (saved) SevaColors.Primary else SevaColors.Ink,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficialLinksRow(
    schemeUrl: String?,
    portalUrls: List<String>,
    schemeButtonLabel: String,
    portalButtonLabel: String,
    richPortalLinks: List<PortalLink> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resolvedPortals: List<Pair<String, String>> = if (richPortalLinks.isNotEmpty()) {
        richPortalLinks.map { it.url to "$portalButtonLabel (${it.host})" }
    } else {
        portalUrls.distinct().filter { it.isNotBlank() }.mapIndexed { idx, url ->
            val label = if (portalUrls.size > 1) "$portalButtonLabel ${idx + 1}" else portalButtonLabel
            url to label
        }
    }
    if (schemeUrl.isNullOrBlank() && resolvedPortals.isEmpty()) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!schemeUrl.isNullOrBlank()) {
            OutlinedButton(
                onClick = { openExternalUrl(context, schemeUrl) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = sevaOutlinedButtonColors(SevaColors.Primary),
                border = sevaOutlinedBorder(SevaColors.Primary),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = SevaColors.Primary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = schemeButtonLabel,
                    fontSize = 12.sp,
                    color = SevaColors.Primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        resolvedPortals.forEach { (url, label) ->
            Button(
                onClick = { openExternalUrl(context, url) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SevaColors.Emerald,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Public,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
fun ErrorRetryCard(
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SevaColors.CrimsonSoft),
        border = BorderStroke(1.dp, SevaColors.Crimson.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = SevaColors.Crimson,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SevaColors.Crimson,
                )
            }
            OutlinedButton(
                onClick = onRetry,
                colors = sevaOutlinedButtonColors(SevaColors.Crimson),
                border = sevaOutlinedBorder(SevaColors.Crimson),
            ) {
                Text(retryLabel, color = SevaColors.Crimson, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun DisclaimerCard(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SevaColors.SurfaceMuted,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SevaColors.Line),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = SevaColors.Ink,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = SevaColors.Ink,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

/** Exact replica of Brand.tsx's 12-spoke #FF8A32 Ashoka-wheel icon on #1A1A2E. */
@Composable
fun BrandMarkBox(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(36.dp)
            .background(SevaColors.Ink, RoundedCornerShape(10.dp))
            .padding(5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val wheelColor = Color(0xFFFF8A32)
            val strokePx = size.minDimension * 0.085f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.42f
            val innerR = size.minDimension * 0.11f

            drawCircle(
                color = wheelColor,
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(width = strokePx),
            )
            drawCircle(
                color = wheelColor,
                radius = innerR,
                center = Offset(cx, cy),
                style = Stroke(width = strokePx),
            )
            for (i in 0 until 12) {
                val rad = Math.toRadians((i * 30).toDouble())
                val startX = cx + (innerR * sin(rad)).toFloat()
                val startY = cy - (innerR * cos(rad)).toFloat()
                val endX = cx + (outerR * sin(rad)).toFloat()
                val endY = cy - (outerR * cos(rad)).toFloat()
                drawLine(
                    color = wheelColor,
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    strokeWidth = strokePx * 0.9f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
fun BrandHeader(tagline: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BrandMarkBox()
        Column {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = SevaColors.Ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                    ) {
                        append("Sarkar")
                    }
                    withStyle(
                        SpanStyle(
                            color = SevaColors.Primary,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontSize = 19.sp,
                        )
                    ) {
                        append("Seva")
                    }
                },
                maxLines = 1,
            )
            Text(
                text = tagline,
                fontSize = 10.sp,
                color = SevaColors.MutedInk,
                maxLines = 1,
            )
        }
    }
}
