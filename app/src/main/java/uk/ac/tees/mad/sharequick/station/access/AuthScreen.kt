package uk.ac.tees.mad.sharequick.station.access

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import uk.ac.tees.mad.sharequick.capability.auth.*
import uk.ac.tees.mad.sharequick.foundation.component.SqErrorBanner
import uk.ac.tees.mad.sharequick.foundation.component.SqPrimaryButton
import uk.ac.tees.mad.sharequick.ui.theme.*

@Composable
fun AuthScreen(viewModel: AuthViewModel, onNavigateToHome: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    LaunchedEffect(uiState) { if (uiState is AuthUiState.Success) onNavigateToHome() }
    AuthContent(uiState, activeTab, viewModel::switchTab, viewModel::signIn, viewModel::register, viewModel::clearError)
}

@Composable
private fun AuthContent(uiState: AuthUiState, activeTab: AuthTab, onSwitchTab: (AuthTab) -> Unit, onSignIn: (String, String) -> Unit, onRegister: (String, String, String) -> Unit, onClearError: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(modifier = Modifier.fillMaxWidth().height(220.dp).background(Brush.verticalGradient(listOf(VioletDeep, VioletCore, MaterialTheme.colorScheme.background))))

        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(72.dp))
            Text("ShareQuick", style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text("Share files with nearby devices", style = MaterialTheme.typography.bodyMedium, color = CyanAccent.copy(alpha = 0.9f))
            Spacer(Modifier.height(36.dp))

            Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(20.dp)) {
                Column {
                    TabRow(selectedTabIndex = if (activeTab is AuthTab.SignIn) 0 else 1, containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.primary, modifier = Modifier.clip(RoundedCornerShape(12.dp))) {
                        Tab(selected = activeTab is AuthTab.SignIn, onClick = { onSwitchTab(AuthTab.SignIn); email = ""; password = "" }, text = { Text("Sign In", style = MaterialTheme.typography.labelLarge) })
                        Tab(selected = activeTab is AuthTab.Register, onClick = { onSwitchTab(AuthTab.Register); email = ""; password = "" }, text = { Text("Register", style = MaterialTheme.typography.labelLarge) })
                    }
                    Spacer(Modifier.height(20.dp))

                    AnimatedContent(targetState = activeTab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { tab ->
                        Column {
                            if (tab is AuthTab.Register) {
                                SqTextField(displayName, { displayName = it }, "Display Name", leadingIcon = { Icon(Icons.Default.Person, null, Modifier.size(20.dp)) })
                                Spacer(Modifier.height(12.dp))
                            }
                            SqTextField(email, { email = it; onClearError() }, "Email", leadingIcon = { Icon(Icons.Default.Email, null, Modifier.size(20.dp)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                            Spacer(Modifier.height(12.dp))
                            SqTextField(password, { password = it; onClearError() }, "Password",
                                leadingIcon = { Icon(Icons.Default.Lock, null, Modifier.size(20.dp)) },
                                trailingIcon = { IconButton(onClick = { passwordVisible = !passwordVisible }) { Icon(if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, null, Modifier.size(20.dp)) } },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                            )
                        }
                    }

                    if (uiState is AuthUiState.Error) { Spacer(Modifier.height(12.dp)); SqErrorBanner(uiState.message, Modifier.padding(vertical = 4.dp)) }
                    Spacer(Modifier.height(20.dp))
                    SqPrimaryButton(
                        label = if (activeTab is AuthTab.SignIn) "Sign In" else "Create Account",
                        onClick = { if (activeTab is AuthTab.SignIn) onSignIn(email, password) else onRegister(email, password, displayName) },
                        loading = uiState is AuthUiState.Loading
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SqTextField(value: String, onValueChange: (String) -> Unit, label: String, leadingIcon: @Composable (() -> Unit)? = null, trailingIcon: @Composable (() -> Unit)? = null, visualTransformation: VisualTransformation = VisualTransformation.None, keyboardOptions: KeyboardOptions = KeyboardOptions.Default) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label, style = MaterialTheme.typography.bodySmall) }, leadingIcon = leadingIcon, trailingIcon = trailingIcon, visualTransformation = visualTransformation, keyboardOptions = keyboardOptions, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary, unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)))
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun AuthScreenSignInPreview() {
    ShareQuickTheme { AuthContent(AuthUiState.Idle, AuthTab.SignIn, {}, { _, _ -> }, { _, _, _ -> }, {}) }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun AuthScreenRegisterPreview() {
    ShareQuickTheme { AuthContent(AuthUiState.Idle, AuthTab.Register, {}, { _, _ -> }, { _, _, _ -> }, {}) }
}

@Preview(showBackground = true, showSystemUi = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AuthScreenErrorDarkPreview() {
    ShareQuickTheme(darkTheme = true) { AuthContent(AuthUiState.Error("Invalid credentials"), AuthTab.SignIn, {}, { _, _ -> }, { _, _, _ -> }, {}) }
}