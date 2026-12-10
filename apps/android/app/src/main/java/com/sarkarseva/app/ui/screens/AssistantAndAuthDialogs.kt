package com.sarkarseva.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sarkarseva.app.core.LocalizedCopy
import com.sarkarseva.app.core.SchemeReadability
import com.sarkarseva.app.domain.model.GuidanceResponse
import com.sarkarseva.app.ui.components.DisclaimerCard
import com.sarkarseva.app.ui.components.OfficialLinksRow
import com.sarkarseva.app.ui.components.sevaOutlinedBorder
import com.sarkarseva.app.ui.components.sevaOutlinedButtonColors
import com.sarkarseva.app.ui.components.sevaTextFieldColors
import com.sarkarseva.app.ui.theme.SevaColors
import com.sarkarseva.app.ui.viewmodel.AssistantUiState
import com.sarkarseva.app.ui.viewmodel.AuthUiState
import com.sarkarseva.app.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantSheet(
    vm: MainViewModel,
    strings: LocalizedCopy,
    state: AssistantUiState,
) {
    Dialog(
        onDismissRequest = { vm.setAssistantOpen(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            containerColor = SevaColors.CreamBg,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SevaColors.SurfaceWhite,
                        navigationIconContentColor = SevaColors.Ink,
                    ),
                    navigationIcon = {
                        IconButton(onClick = { vm.setAssistantOpen(false) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.closeLabel)
                        }
                    },
                    title = { Text(strings.assistantTitle, maxLines = 1, color = SevaColors.Ink) },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(strings.assistantLead, style = MaterialTheme.typography.bodyMedium)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    strings.assistantExamples.forEach { sample ->
                        AssistChip(
                            onClick = { vm.askAssistant(sample) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = Color.White,
                                labelColor = SevaColors.Ink,
                            ),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            label = { Text(sample) },
                        )
                    }
                }

                OutlinedTextField(
                    value = state.question,
                    onValueChange = { vm.updateAssistantQuestion(it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.assistantQuestionLabel) },
                    placeholder = { Text(strings.assistantPlaceholder) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SevaColors.Primary) },
                    minLines = 2,
                    maxLines = 4,
                    colors = sevaTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.askAssistant() }),
                )

                Button(
                    onClick = { vm.askAssistant() },
                    enabled = state.question.isNotBlank() && !state.loading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SevaColors.Primary,
                        contentColor = Color.White,
                        disabledContainerColor = SevaColors.Primary.copy(alpha = 0.45f),
                        disabledContentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (state.loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(strings.askButton, fontWeight = FontWeight.Bold)
                    }
                }

                if (!state.error.isNullOrBlank()) {
                    Text(state.error, color = SevaColors.Crimson)
                }

                state.response?.let { res ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
                        border = BorderStroke(1.dp, SevaColors.Line),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(res.answer, style = MaterialTheme.typography.bodyLarge)
                            if (res.sources.isNotEmpty()) {
                                Text(strings.passagesTitle, style = MaterialTheme.typography.labelMedium, color = SevaColors.Primary)
                            }
                            res.sources.forEach { src ->
                                val title = SchemeReadability.formatSchemeTitle(src.name).title
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            vm.setAssistantOpen(false)
                                            vm.openSchemeDetail(src.slug)
                                        },
                                    colors = CardDefaults.cardColors(containerColor = SevaColors.CreamBg),
                                    border = BorderStroke(1.dp, SevaColors.Line),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(title, style = MaterialTheme.typography.titleMedium, color = SevaColors.Ink)
                                        Text(
                                            SchemeReadability.cleanSummaryPreview(src.excerpt, src.name, 220),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SevaColors.Ink,
                                        )
                                        OfficialLinksRow(
                                            schemeUrl = src.schemeUrl,
                                            portalUrls = src.portalUrls,
                                            schemeButtonLabel = strings.openSchemeLink,
                                            portalButtonLabel = strings.openOfficialPortal,
                                        )
                                    }
                                }
                            }
                            DisclaimerCard(strings.disclaimer)
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun AccountAuthDialog(
    vm: MainViewModel,
    strings: LocalizedCopy,
    state: AuthUiState,
) {
    Dialog(onDismissRequest = { vm.setAuthDialogVisible(false) }) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
            shape = RoundedCornerShape(20.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val user = state.user
                if (user != null) {
                    Text(strings.accountTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(user.name, style = MaterialTheme.typography.titleMedium)
                    Text(user.email, style = MaterialTheme.typography.bodyMedium)
                    Text(strings.accountSyncedNote, style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = {
                            vm.signOut()
                            vm.setAuthDialogVisible(false)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = SevaColors.Crimson, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(strings.signOut, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { vm.setAuthDialogVisible(false) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = sevaOutlinedButtonColors(SevaColors.Ink),
                        border = sevaOutlinedBorder(SevaColors.Ink),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(strings.closeLabel, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    var selectedTab by remember { mutableIntStateOf(0) }
                    var name by remember { mutableStateOf("") }
                    var email by remember { mutableStateOf("") }
                    var password by remember { mutableStateOf("") }
                    var confirmPassword by remember { mutableStateOf("") }

                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = SevaColors.SurfaceWhite,
                        contentColor = SevaColors.Primary,
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                vm.clearAuthError()
                            },
                            text = { Text(strings.signIn, fontWeight = FontWeight.SemiBold) },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                selectedTab = 1
                                vm.clearAuthError()
                            },
                            text = { Text(strings.signUp, fontWeight = FontWeight.SemiBold) },
                        )
                    }

                    if (selectedTab == 1) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(strings.fullNameLabel) },
                            singleLine = true,
                            colors = sevaTextFieldColors(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(strings.emailLabel) },
                        singleLine = true,
                        colors = sevaTextFieldColors(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(strings.passwordLabel) },
                        singleLine = true,
                        colors = sevaTextFieldColors(),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (selectedTab == 0) ImeAction.Done else ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                    )
                    if (selectedTab == 1) {
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            label = { Text(strings.confirmPasswordLabel) },
                            singleLine = true,
                            colors = sevaTextFieldColors(),
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                        )
                    }

                    if (!state.error.isNullOrBlank()) {
                        Text(state.error, color = SevaColors.Crimson, style = MaterialTheme.typography.bodyMedium)
                    }

                    Button(
                        onClick = {
                            if (selectedTab == 0) vm.signIn(email, password)
                            else vm.signUp(name, email, password, confirmPassword)
                        },
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SevaColors.Primary,
                            contentColor = Color.White,
                            disabledContainerColor = SevaColors.Primary.copy(alpha = 0.45f),
                            disabledContentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (state.busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(if (selectedTab == 0) strings.signIn else strings.signUp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { vm.setAuthDialogVisible(false) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = sevaOutlinedButtonColors(SevaColors.Ink),
                        border = sevaOutlinedBorder(Color(0xFF94A3B8)),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(strings.closeLabel)
                    }
                }
            }
        }
    }
}

@Composable
fun GuidanceDialog(
    guidance: GuidanceResponse,
    strings: LocalizedCopy,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SevaColors.SurfaceWhite),
            shape = RoundedCornerShape(18.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(guidance.schemeName, style = MaterialTheme.typography.titleLarge)
                OfficialLinksRow(
                    schemeUrl = null,
                    portalUrls = listOf(guidance.officialApplicationUrl),
                    schemeButtonLabel = strings.openSchemeLink,
                    portalButtonLabel = strings.openOfficialPortal,
                )
                if (guidance.documents.isNotEmpty()) {
                    Text(strings.guidanceChecklist, style = MaterialTheme.typography.titleMedium, color = SevaColors.Primary)
                    guidance.documents.forEach { doc ->
                        Text("• ${doc.name} (${doc.status})", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (guidance.steps.isNotEmpty()) {
                    Text(strings.guidanceStepsHeading, style = MaterialTheme.typography.titleMedium, color = SevaColors.Primary)
                    guidance.steps.forEach { step ->
                        Text("${step.stepNumber}. ${step.instruction}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                DisclaimerCard(guidance.disclaimer.ifBlank { strings.disclaimer })
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = sevaOutlinedButtonColors(SevaColors.Ink),
                    border = sevaOutlinedBorder(SevaColors.Ink),
                ) {
                    Text(strings.closeLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
