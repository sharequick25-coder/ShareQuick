package uk.ac.tees.mad.sharequick.station.launch

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uk.ac.tees.mad.sharequick.app.AuthSessionState
import uk.ac.tees.mad.sharequick.app.SplashViewModel
import uk.ac.tees.mad.sharequick.ui.theme.*

@Composable
fun SplashScreen(viewModel: SplashViewModel, onNavigateToHome: () -> Unit, onNavigateToAuth: () -> Unit) {
    val sessionState by viewModel.sessionState.collectAsState()
    LaunchedEffect(sessionState) {
        when (sessionState) {
            is AuthSessionState.Active -> onNavigateToHome()
            is AuthSessionState.Expired -> onNavigateToAuth()
            else -> {}
        }
    }
    SplashContent()
}

@Composable
private fun SplashContent() {
    val scale = remember { Animatable(0.5f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing)) }

    Box(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colors = listOf(VioletDeep, VioletCore, VioletSoft.copy(alpha = 0.8f)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                modifier = Modifier.scale(scale.value).size(110.dp).clip(RoundedCornerShape(28.dp))
                    .background(Brush.radialGradient(listOf(CyanAccent.copy(alpha = 0.3f), VioletDeep))),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(CyanAccent.copy(alpha = 0.9f)))
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(width = 32.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(CyanAccent))
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(40.dp).clip(CircleShape).background(VioletSoft.copy(alpha = 0.6f)))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text("ShareQuick", style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp), color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text("Fast. Local. Yours.", style = MaterialTheme.typography.bodyMedium, color = CyanAccent.copy(alpha = 0.85f))
            Spacer(Modifier.height(56.dp))
            CircularProgressIndicator(color = CyanAccent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        }
        Text("v1.0.0", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.3f), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp))
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SplashScreenPreview() {
    ShareQuickTheme { SplashContent() }
}

@Preview(showBackground = true, showSystemUi = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SplashScreenDarkPreview() {
    ShareQuickTheme(darkTheme = true) { SplashContent() }
}