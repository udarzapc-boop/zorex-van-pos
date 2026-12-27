package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ZorexLocalStorage
import com.example.ui.ZorexUiState
import com.example.ui.components.ZorexCard
import com.example.ui.components.ZorexSubScreenHeader
import com.example.ui.theme.*

@Composable
fun ApiSettingsScreen(
    state: ZorexUiState,
    onBack: () -> Unit,
    onVerifyAuth: (username: String, password: String) -> Unit,
    onTestConnection: (url: String) -> Unit,
    onSaveSettings: (url: String, sheetId: String) -> Unit,
    onResetDefaultUrl: () -> String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = if (state.isSettingsUnlocked) "API & Database Config" else "Admin / Rep Verification",
            subtitle = if (state.isSettingsUnlocked) "Dynamic Google Apps Script endpoint" else "Authenticate to edit server URL",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!state.isSettingsUnlocked) {
                ApiSettingsAuthGateCard(
                    defaultUsername = state.currentRep?.username ?: "",
                    isVerifying = state.isVerifyingSettingsAuth,
                    errorMessage = state.apiAuthError,
                    onVerify = onVerifyAuth
                )
            } else {
                ApiSettingsConfigForm(
                    initialApiUrl = state.apiUrl,
                    initialSheetId = state.sheetId,
                    isTesting = state.isTestingConnection,
                    pingResultSuccess = state.pingResultSuccess,
                    pingResultMessage = state.pingResultMessage,
                    onTestConnection = onTestConnection,
                    onSaveSettings = onSaveSettings,
                    onResetDefaultUrl = onResetDefaultUrl
                )
            }
        }
    }
}

@Composable
private fun ApiSettingsAuthGateCard(
    defaultUsername: String,
    isVerifying: Boolean,
    errorMessage: String?,
    onVerify: (String, String) -> Unit
) {
    var username by remember(defaultUsername) { mutableStateOf(defaultUsername) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    ZorexCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ZorexLavenderBanner),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = RoyalViolet,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Admin / Rep Verification",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = "Enter your active ERP credentials to unlock Server & API Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Username") },
            placeholder = { Text("Enter active username") },
            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = RoyalViolet) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_auth_username_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            placeholder = { Text("Enter password") },
            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = RoyalViolet) },
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                    )
                }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (!isVerifying) onVerify(username, password) }
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_auth_password_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = CoralSoftBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_auth_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = CoralOrangeDark,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralOrangeDark
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = { onVerify(username, password) },
            enabled = !isVerifying,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("settings_unlock_button")
        ) {
            if (isVerifying) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Verifying...", fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Filled.LockOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Verify & Unlock Settings", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun ApiSettingsConfigForm(
    initialApiUrl: String,
    initialSheetId: String,
    isTesting: Boolean,
    pingResultSuccess: Boolean?,
    pingResultMessage: String?,
    onTestConnection: (String) -> Unit,
    onSaveSettings: (String, String) -> Unit,
    onResetDefaultUrl: () -> String
) {
    var apiUrlText by remember(initialApiUrl) { mutableStateOf(initialApiUrl) }
    var sheetIdText by remember(initialSheetId) { mutableStateOf(initialSheetId) }

    ZorexCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(20.dp))
            Text(
                text = "API & Database Configuration",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Changes take effect immediately across all sync, login, and billing requests.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = apiUrlText,
            onValueChange = { apiUrlText = it },
            label = { Text("Apps Script Web App URL") },
            placeholder = { Text("https://script.google.com/macros/s/.../exec") },
            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null, tint = RoyalViolet) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("api_url_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = sheetIdText,
            onValueChange = { raw ->
                sheetIdText = ZorexLocalStorage.extractSheetId(raw)
            },
            label = { Text("Google Sheet ID (Optional)") },
            placeholder = { Text("Paste Sheet ID or full Google Sheets URL") },
            leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null, tint = RoyalViolet) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("api_sheet_id_input")
        )

        if (!pingResultMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            val isOk = pingResultSuccess == true
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isOk) EmeraldSoftBg else CoralSoftBg,
                border = BorderStroke(1.dp, if (isOk) EmeraldGreen.copy(alpha = 0.4f) else CoralOrange.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ping_result_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isOk) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = if (isOk) EmeraldGreen else CoralOrangeDark,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = pingResultMessage,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isOk) EmeraldGreen else CoralOrangeDark
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = { onTestConnection(apiUrlText) },
            enabled = !isTesting,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, RoyalViolet),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("test_connection_button")
        ) {
            if (isTesting) {
                CircularProgressIndicator(
                    color = RoyalViolet,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Testing Connection...", color = RoyalViolet, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Filled.NetworkCheck, contentDescription = null, tint = RoyalViolet)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Connection", color = RoyalViolet, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = { onSaveSettings(apiUrlText, sheetIdText) },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_api_url_button")
        ) {
            Icon(Icons.Filled.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save & Apply URL", style = MaterialTheme.typography.titleMedium)
        }

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(
            onClick = { apiUrlText = onResetDefaultUrl() },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .testTag("reset_api_url_button")
        ) {
            Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = CoralOrangeDark)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reset to Default URL", color = CoralOrangeDark, fontWeight = FontWeight.SemiBold)
        }
    }
}
