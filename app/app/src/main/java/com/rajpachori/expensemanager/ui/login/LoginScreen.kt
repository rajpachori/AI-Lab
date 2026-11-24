package com.rajpachori.expensemanager.ui.login

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rajpachori.expensemanager.ui.components.LockIcon
import com.rajpachori.expensemanager.ui.theme.BrandBlue
import com.rajpachori.expensemanager.ui.theme.ChipBlue
import com.rajpachori.expensemanager.ui.theme.ExpenseManagerTheme
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.OutlineGrey
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.Spacing

/**
 * Mockup 1. The single primary button drives both steps of the flow: send, then verify.
 * Validation lives in [mobileError] / [otpError]; the in-flight guard lives in the
 * ViewModel (contract §4.2: a repeated tap must not issue two requests).
 */
@Composable
fun LoginScreen(
    onAuthenticated: () -> Unit,
    onTermsClick: () -> Unit,
    viewModel: LoginViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.messageId) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
    }

    LaunchedEffect(state.authenticated) {
        if (state.authenticated) onAuthenticated()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            BrandBadge()
            Spacer(Modifier.height(Spacing.md))
            Text(
                text = "Expense Manager",
                style = MaterialTheme.typography.headlineMedium,
                color = BrandBlue,
            )

            Spacer(Modifier.height(40.dp))
            Text(
                text = "Welcome back",
                style = MaterialTheme.typography.headlineLarge,
                color = Ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = "Sign in to manage your expenses",
                style = MaterialTheme.typography.bodyLarge,
                color = InkMuted,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(32.dp))
            Text(
                text = "Mobile number",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Spacing.sm))
            OutlinedTextField(
                value = state.mobile,
                onValueChange = viewModel::onMobileChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = state.mobileError != null,
                placeholder = { Text("Enter 10-digit mobile number") },
                prefix = { PhonePrefix() },
                shape = RoundedCornerShape(Radius.md),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next,
                ),
                colors = appFieldColors(),
                supportingText = state.mobileError?.let { message ->
                    { Text(message, style = MaterialTheme.typography.bodySmall) }
                },
            )

            Spacer(Modifier.height(Spacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "One-time password (OTP)",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                TextButton(
                    onClick = viewModel::resend,
                    enabled = state.cooldownSeconds == 0 && !state.inFlight,
                ) {
                    Text(
                        text = if (state.cooldownSeconds > 0) {
                            "Resend in ${state.cooldownSeconds}s"
                        } else {
                            "Resend OTP"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state.cooldownSeconds > 0) InkMuted else BrandBlue,
                    )
                }
            }
            OutlinedTextField(
                value = state.otp,
                onValueChange = viewModel::onOtpChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = state.otpError != null,
                placeholder = { Text("Enter 6-digit OTP") },
                leadingIcon = { LockIcon(tint = InkMuted) },
                shape = RoundedCornerShape(Radius.md),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { viewModel.primaryAction() }),
                colors = appFieldColors(),
                supportingText = state.otpError?.let { message ->
                    { Text(message, style = MaterialTheme.typography.bodySmall) }
                },
            )

            Spacer(Modifier.height(28.dp))
            Button(
                onClick = viewModel::primaryAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                enabled = !state.inFlight,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandBlue,
                    contentColor = Color.White,
                ),
            ) {
                if (state.inFlight) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = "Verify & Continue",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(Spacing.xl))
            SecurityPill()

            Spacer(Modifier.height(48.dp))
            Row(horizontalArrangement = Arrangement.Center) {
                Text(
                    text = "By continuing, you agree to our ",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )
                Text(
                    text = "Terms & Privacy Policy",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandBlue,
                    modifier = Modifier.clickable(onClick = onTermsClick),
                )
            }
            Spacer(Modifier.height(Spacing.xxl))
        }
    }
}

@Composable
private fun SecurityPill() {
    Surface(
        shape = RoundedCornerShape(Radius.pill),
        color = ChipBlue,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            LockIcon(tint = BrandBlue, size = 16.dp)
            Text(
                text = "Your information is secure",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandBlue,
            )
        }
    }
}

@Composable
private fun PhonePrefix() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IndiaFlag()
        Spacer(Modifier.width(8.dp))
        Text(
            text = "+91",
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(24.dp)
                .background(OutlineGrey),
        )
    }
}

/** Drawn, not an emoji: emoji flags are unreliable across OEM fonts. */
@Composable
private fun IndiaFlag(modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .size(width = 22.dp, height = 15.dp)
            .clip(RoundedCornerShape(2.dp)),
    ) {
        val band = size.height / 3f
        drawRect(color = Color(0xFFFF9933), size = Size(size.width, band))
        drawRect(
            color = Color.White,
            topLeft = Offset(0f, band),
            size = Size(size.width, band),
        )
        drawRect(
            color = Color(0xFF138808),
            topLeft = Offset(0f, band * 2),
            size = Size(size.width, band),
        )
        drawCircle(
            color = Color(0xFF000080),
            radius = band * 0.30f,
            center = Offset(size.width / 2f, size.height / 2f),
            style = Stroke(width = 0.8.dp.toPx()),
        )
    }
}

/** Wallet + receipt mark from mockup 1, simplified to primitives. */
@Composable
private fun BrandBadge() {
    Surface(
        modifier = Modifier.size(104.dp),
        shape = CircleShape,
        color = ChipBlue,
    ) {
        Canvas(Modifier.fillMaxSize().padding(22.dp)) {
            val w = size.width
            val h = size.height

            // Receipt behind the wallet.
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.28f, h * 0.02f),
                size = Size(w * 0.44f, h * 0.55f),
                cornerRadius = CornerRadius(w * 0.05f),
            )
            listOf(0.16f, 0.27f, 0.38f).forEach { y ->
                drawLine(
                    color = BrandBlue,
                    start = Offset(w * 0.36f, h * y),
                    end = Offset(w * (if (y == 0.38f) 0.52f else 0.64f), h * y),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Wallet body.
            drawRoundRect(
                color = BrandBlue,
                topLeft = Offset(w * 0.02f, h * 0.42f),
                size = Size(w * 0.96f, h * 0.54f),
                cornerRadius = CornerRadius(w * 0.12f),
            )
            // Clasp.
            drawCircle(
                color = Color.White,
                radius = w * 0.055f,
                center = Offset(w * 0.78f, h * 0.69f),
            )
        }
    }
}

@Composable
private fun appFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BrandBlue,
    unfocusedBorderColor = OutlineGrey,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    errorContainerColor = Color.White,
    cursorColor = BrandBlue,
)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun LoginScreenPreview() {
    ExpenseManagerTheme {
        LoginScreen(onAuthenticated = {}, onTermsClick = {})
    }
}
