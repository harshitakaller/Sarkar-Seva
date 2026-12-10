package com.sarkarseva.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sarkarseva.app.core.AppLocale
import com.sarkarseva.app.core.LocalizedCopy
import com.sarkarseva.app.core.ReferenceData
import com.sarkarseva.app.ui.components.StatusPill
import com.sarkarseva.app.ui.components.sevaFilterChipBorder
import com.sarkarseva.app.ui.components.sevaFilterChipColors
import com.sarkarseva.app.ui.components.sevaOutlinedBorder
import com.sarkarseva.app.ui.components.sevaOutlinedButtonColors
import com.sarkarseva.app.ui.components.sevaTextFieldColors
import com.sarkarseva.app.ui.theme.SevaColors
import com.sarkarseva.app.ui.viewmodel.MainViewModel
import com.sarkarseva.app.ui.viewmodel.ProfileMatchingUiState

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    vm: MainViewModel,
    strings: LocalizedCopy,
    locale: AppLocale,
    state: ProfileMatchingUiState,
) {
    val context = LocalContext.current
    var showAdditional by remember { mutableStateOf(false) }
    var stateDropdownExpanded by remember { mutableStateOf(false) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                vm.updatePromptText(spoken)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    strings.discoverEyebrow.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = SevaColors.Primary,
                )
                Text(strings.discoverTitle, style = MaterialTheme.typography.headlineMedium)
                Text(strings.discoverLead, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Natural-language AI extraction card (01)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                border = BorderStroke(1.dp, SevaColors.Line),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.profileTitle, style = MaterialTheme.typography.titleMedium)
                            Text(strings.profileLead, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = {
                            val langTag = when (locale) {
                                AppLocale.HI -> "hi-IN"
                                AppLocale.KN -> "kn-IN"
                                AppLocale.EN -> "en-IN"
                            }
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                            }
                            runCatching { speechLauncher.launch(intent) }.onFailure {
                                Toast.makeText(context, strings.voiceUnavailable, Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Filled.Mic, contentDescription = null, tint = SevaColors.Primary)
                        }
                    }

                    OutlinedTextField(
                        value = state.promptText,
                        onValueChange = { vm.updatePromptText(it) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        label = { Text(strings.textLabel) },
                        placeholder = { Text(strings.textPlaceholder) },
                        colors = sevaTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { vm.updatePromptText(strings.examplePrompt) },
                            colors = sevaOutlinedButtonColors(SevaColors.Primary),
                            border = sevaOutlinedBorder(SevaColors.Primary),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.tryExample, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { vm.extractFromPrompt() },
                            enabled = state.promptText.isNotBlank() && !state.extracting,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SevaColors.Ink,
                                contentColor = Color.White,
                                disabledContainerColor = SevaColors.Ink.copy(alpha = 0.45f),
                                disabledContentColor = Color.White,
                            ),
                        ) {
                            if (state.extracting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(strings.extractButton, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Complete 12-field Citizen Profile Form & Confirmation (02)
        item {
            val facts = state.draftFacts
            Card(
                colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                border = BorderStroke(1.dp, SevaColors.Line),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        strings.confirmEyebrow,
                        style = MaterialTheme.typography.labelMedium,
                        color = SevaColors.Primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.confirmTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        StatusPill(
                            text = if (state.confirmed) strings.statusConfirmed else strings.statusDraft,
                            containerColor = if (state.confirmed) SevaColors.EmeraldSoft else SevaColors.AmberSoft,
                            contentColor = if (state.confirmed) SevaColors.Emerald else SevaColors.Amber,
                        )
                    }
                    Text(strings.confirmLead, style = MaterialTheme.typography.bodyMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = facts.age?.toString().orEmpty(),
                            onValueChange = { raw ->
                                val parsed = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, 120)
                                vm.updateDraftFacts { it.copy(age = parsed) }
                            },
                            label = { Text(strings.fieldAge) },
                            colors = sevaTextFieldColors(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                        )
                        OutlinedTextField(
                            value = facts.familyIncomeInr?.toString().orEmpty(),
                            onValueChange = { raw ->
                                val parsed = raw.filter { it.isDigit() }.toIntOrNull()
                                vm.updateDraftFacts { it.copy(familyIncomeInr = parsed) }
                            },
                            label = { Text(strings.fieldIncome) },
                            colors = sevaTextFieldColors(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                            shape = RoundedCornerShape(10.dp),
                        )
                    }

                    Text(strings.fieldCategory, style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ReferenceData.interestCategories(locale).forEach { (key, label) ->
                            val selected = facts.category == key || facts.category.equals(label, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                colors = sevaFilterChipColors(),
                                border = sevaFilterChipBorder(selected),
                                onClick = {
                                    vm.updateDraftFacts {
                                        it.copy(category = if (selected) null else key)
                                    }
                                },
                                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                            )
                        }
                    }

                    // Expandable Additional Details
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdditional = !showAdditional },
                        color = SevaColors.SurfaceMuted,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    strings.accordionTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(strings.accordionSubtitle, style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(
                                imageVector = if (showAdditional) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAdditional) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ExposedDropdownMenuBox(
                                expanded = stateDropdownExpanded,
                                onExpandedChange = { stateDropdownExpanded = !stateDropdownExpanded },
                            ) {
                                OutlinedTextField(
                                    value = ReferenceData.stateName(facts.stateCode, locale),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(strings.fieldState) },
                                    colors = sevaTextFieldColors(),
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateDropdownExpanded)
                                    },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                ExposedDropdownMenu(
                                    expanded = stateDropdownExpanded,
                                    onDismissRequest = { stateDropdownExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(strings.unsetOption) },
                                        onClick = {
                                            vm.updateDraftFacts { it.copy(stateCode = null) }
                                            stateDropdownExpanded = false
                                        },
                                    )
                                    ReferenceData.stateList(locale).forEach { (code, name) ->
                                        DropdownMenuItem(
                                            text = { Text("$name ($code)") },
                                            onClick = {
                                                vm.updateDraftFacts { it.copy(stateCode = code) }
                                                stateDropdownExpanded = false
                                            },
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = facts.occupation.orEmpty(),
                                onValueChange = { raw ->
                                    vm.updateDraftFacts { it.copy(occupation = raw.ifBlank { null }) }
                                },
                                label = { Text(strings.fieldOccupation) },
                                colors = sevaTextFieldColors(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = facts.gender.orEmpty(),
                                    onValueChange = { raw ->
                                        vm.updateDraftFacts { it.copy(gender = raw.ifBlank { null }) }
                                    },
                                    label = { Text(strings.fieldGender) },
                                    colors = sevaTextFieldColors(),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                OutlinedTextField(
                                    value = facts.socialCategory.orEmpty(),
                                    onValueChange = { raw ->
                                        vm.updateDraftFacts { it.copy(socialCategory = raw.ifBlank { null }) }
                                    },
                                    label = { Text(strings.fieldSocialCategory) },
                                    colors = sevaTextFieldColors(),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                            }

                            BooleanTriStateRow(
                                label = strings.fieldStudent,
                                strings = strings,
                                value = facts.isStudent,
                                onSelect = { selected -> vm.updateDraftFacts { it.copy(isStudent = selected) } },
                            )

                            BooleanTriStateRow(
                                label = strings.fieldDisability,
                                strings = strings,
                                value = facts.hasDisability,
                                onSelect = { selected -> vm.updateDraftFacts { it.copy(hasDisability = selected) } },
                            )

                            OutlinedTextField(
                                value = facts.landAreaAcres?.toString().orEmpty(),
                                onValueChange = { raw ->
                                    vm.updateDraftFacts { it.copy(landAreaAcres = raw.toDoubleOrNull()) }
                                },
                                label = { Text(strings.fieldLandArea) },
                                colors = sevaTextFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                            )

                            Text(strings.fieldLandReg, style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    null to strings.unsetOption,
                                    "yes" to strings.yesOption,
                                    "no" to strings.noOption,
                                    "not_sure" to strings.notSureOption,
                                ).forEach { (v, l) ->
                                    val selected = facts.landRegistration == v
                                    FilterChip(
                                        selected = selected,
                                        colors = sevaFilterChipColors(),
                                        border = sevaFilterChipBorder(selected),
                                        onClick = { vm.updateDraftFacts { it.copy(landRegistration = v) } },
                                        label = { Text(l, fontWeight = FontWeight.SemiBold) },
                                    )
                                }
                            }
                        }
                    }

                    if (!state.profileError.isNullOrBlank()) {
                        Text(state.profileError, color = SevaColors.Crimson, style = MaterialTheme.typography.bodyMedium)
                    }

                    Button(
                        onClick = { vm.confirmProfileAndMatch(navigateToMatches = true) },
                        enabled = !state.confirming && !state.hydrating,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SevaColors.Primary,
                            contentColor = Color.White,
                            disabledContainerColor = SevaColors.Primary.copy(alpha = 0.45f),
                            disabledContentColor = Color.White,
                        ),
                    ) {
                        if (state.confirming) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(strings.confirmAndMatch, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (facts.hasAnyFact() || state.confirmed) {
                        OutlinedButton(
                            onClick = { vm.clearProfile() },
                            colors = sevaOutlinedButtonColors(SevaColors.Crimson),
                            border = sevaOutlinedBorder(SevaColors.Crimson),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(strings.clearProfile, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun BooleanTriStateRow(
    label: String,
    strings: LocalizedCopy,
    value: Boolean?,
    onSelect: (Boolean?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                null to strings.unsetOption,
                true to strings.yesOption,
                false to strings.noOption,
            ).forEach { (v, text) ->
                val selected = value == v
                FilterChip(
                    selected = selected,
                    colors = sevaFilterChipColors(),
                    border = sevaFilterChipBorder(selected),
                    onClick = { onSelect(v) },
                    label = { Text(text, fontWeight = FontWeight.SemiBold) },
                )
            }
        }
    }
}
