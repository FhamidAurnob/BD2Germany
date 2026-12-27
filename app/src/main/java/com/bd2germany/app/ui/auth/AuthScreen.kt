package com.bd2germany.app.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bd2germany.app.ui.components.PrimaryButton
import com.bd2germany.app.ui.components.findActivity
import com.bd2germany.app.ui.theme.BD2GermanyTheme
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.Good
import com.bd2germany.app.ui.theme.Info
import com.bd2germany.app.ui.theme.Ink
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.MutedOnNavy
import com.bd2germany.app.ui.theme.Navy
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.RedOnNavy
import com.bd2germany.app.ui.theme.Warn

@Composable
fun AuthScreen(
    onSignedIn: () -> Unit,
    viewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.signedIn) { if (state.signedIn) onSignedIn() }

    AuthContent(
        state = state,
        onModeChange = viewModel::setMode,
        onNameChange = viewModel::onNameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onConfirmChange = viewModel::onConfirmChange,
        onTogglePassword = viewModel::togglePasswordVisible,
        onSubmit = viewModel::submit,
        onGoogle = { context.findActivity()?.let(viewModel::continueWithGoogle) },
        onForgot = viewModel::forgotPassword,
        onGuest = viewModel::continueAsGuest,
    )
}

@Composable
internal fun AuthContent(
    state: AuthUiState,
    onModeChange: (AuthMode) -> Unit,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onGoogle: () -> Unit,
    onForgot: () -> Unit,
    onGuest: () -> Unit,
) {
    val isRegister = state.mode == AuthMode.Register
    val focus = LocalFocusManager.current

    // Card slides up once when the screen opens
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RouteHeader()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(36.dp))
            HeaderText(isRegister)
            Spacer(Modifier.height(28.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = enter.value.coerceIn(0f, 1f)
                        translationY = (1f - enter.value) * 120.dp.toPx()
                    }
                    .shadow(24.dp, RoundedCornerShape(12.dp), ambientColor = Ink.copy(alpha = 0.25f), spotColor = Ink.copy(alpha = 0.25f)),
            ) {
                Column(Modifier.padding(22.dp)) {
                    ModeSwitcher(state.mode, onModeChange)
                    Spacer(Modifier.height(22.dp))

                    AnimatedVisibility(
                        visible = isRegister,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            BrandTextField(
                                value = state.name,
                                onValueChange = onNameChange,
                                label = "Full name",
                                icon = Icons.Outlined.Person,
                                error = state.nameError,
                                imeAction = ImeAction.Next,
                                onImeAction = { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) },
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                    }

                    BrandTextField(
                        value = state.email,
                        onValueChange = onEmailChange,
                        label = "Email address",
                        icon = Icons.Outlined.Mail,
                        error = state.emailError,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        onImeAction = { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) },
                    )
                    Spacer(Modifier.height(14.dp))
                    BrandTextField(
                        value = state.password,
                        onValueChange = onPasswordChange,
                        label = "Password",
                        icon = Icons.Outlined.Lock,
                        error = state.passwordError,
                        keyboardType = KeyboardType.Password,
                        isPassword = true,
                        passwordVisible = state.passwordVisible,
                        onTogglePassword = onTogglePassword,
                        imeAction = if (isRegister) ImeAction.Next else ImeAction.Done,
                        onImeAction = {
                            if (isRegister) focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                            else { focus.clearFocus(); onSubmit() }
                        },
                    )

                    AnimatedVisibility(
                        visible = isRegister,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                            PasswordStrength(state.passwordStrength)
                            Spacer(Modifier.height(14.dp))
                            BrandTextField(
                                value = state.confirmPassword,
                                onValueChange = onConfirmChange,
                                label = "Confirm password",
                                icon = Icons.Outlined.Lock,
                                error = state.confirmError,
                                keyboardType = KeyboardType.Password,
                                isPassword = true,
                                passwordVisible = state.passwordVisible,
                                onTogglePassword = onTogglePassword,
                                imeAction = ImeAction.Done,
                                onImeAction = { focus.clearFocus(); onSubmit() },
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = state.generalError != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        ErrorBanner(state.generalError.orEmpty())
                    }
                    state.notice?.let {
                        Text(it, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 16.dp))
                    }
                    if (!isRegister) {
                        TextButton(onClick = { focus.clearFocus(); onForgot() }, modifier = Modifier.align(Alignment.End)) {
                            Text("Forgot password?", color = Primary)
                        }
                    }

                    Spacer(Modifier.height(if (isRegister) 24.dp else 8.dp))
                    PrimaryButton(
                        text = if (isRegister) "Create my account" else "Log in",
                        loading = state.isLoading,
                        onClick = { focus.clearFocus(); onSubmit() },
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { focus.clearFocus(); onGoogle() },
                        enabled = !state.isLoading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text("Continue with Google", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge) }
                    Text(
                        "What you saved on this phone is added to your account and synced with the BD2Germany website. Google Firebase stores it in Frankfurt.",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (isRegister) "Already have an account?" else "New to BD2Germany?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                        )
                        TextButton(onClick = { onModeChange(if (isRegister) AuthMode.Login else AuthMode.Register) }) {
                            Text(if (isRegister) "Log in" else "Register", fontWeight = FontWeight.Bold, color = Primary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            TextButton(
                onClick = onGuest,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Explore as a guest", color = InkMuted, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(
                Modifier
                    .navigationBarsPadding()
                    .height(24.dp),
            )
        }
    }
}

/** Navy header with the route from the logo: Bangladesh to Germany. */
@Composable
private fun RouteHeader() {
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(330.dp)
            .background(Navy),
    ) {
        val start = Offset(size.width * 0.58f, size.height * 0.30f)
        val end = Offset(size.width * 0.90f, size.height * 0.17f)
        val route = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(size.width * 0.78f, start.y, size.width * 0.70f, end.y, end.x, end.y)
        }
        drawPath(route, Color.White.copy(alpha = 0.35f), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(Color.White.copy(alpha = 0.6f), radius = 5.dp.toPx(), center = start, style = Stroke(2.5.dp.toPx()))
        drawCircle(RedOnNavy, radius = 7.dp.toPx(), center = end)
    }
}

@Composable
private fun HeaderText(isRegister: Boolean) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.School, contentDescription = null, tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Text("BD2Germany", color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(22.dp))
        AnimatedContent(
            targetState = isRegister,
            transitionSpec = {
                (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
            },
            label = "header-text",
        ) { register ->
            Column {
                Text(
                    if (register) "Start your journey" else "Willkommen zurück!",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (register) "Create a free account to keep your plans on every device."
                    else "Welcome back. Log in to continue planning your studies in Germany.",
                    color = MutedOnNavy,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** Two-option pill switch with a sliding highlight. */
@Composable
private fun ModeSwitcher(mode: AuthMode, onModeChange: (AuthMode) -> Unit) {
    val target = if (mode == AuthMode.Login) 0f else 1f
    val position by animateFloatAsState(target, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow), label = "switch")

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(4.dp),
    ) {
        val half = maxWidth / 2
        Box(
            Modifier
                .offset(x = half * position)
                .width(half)
                .fillMaxHeight()
                .shadow(4.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface),
        )
        Row(Modifier.fillMaxSize()) {
            AuthMode.entries.forEach { m ->
                val selected = m == mode
                val color by animateColorAsState(if (selected) Ink else InkMuted, label = "switch-text")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onModeChange(m) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (m == AuthMode.Login) "Log in" else "Register",
                        color = color,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    error: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {},
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = onTogglePassword) {
                    Icon(
                        if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                    )
                }
            }
        } else null,
        isError = error != null,
        supportingText = if (error != null) { { Text(error) } } else null,
        singleLine = true,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Primary,
            unfocusedBorderColor = Outline,
            focusedLeadingIconColor = Primary,
            focusedLabelColor = Primary,
            cursorColor = Primary,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.background,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PasswordStrength(strength: Int) {
    val labels = listOf("", "Weak", "Fair", "Good", "Strong")
    val colors = listOf(Outline, Danger, Warn, Info, Good)
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(4) { i ->
                val c by animateColorAsState(if (i < strength) colors[strength] else Outline, label = "strength-$i")
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(c),
                )
            }
        }
        if (strength > 0) {
            Spacer(Modifier.height(4.dp))
            Text("Password strength: ${labels[strength]}", style = MaterialTheme.typography.labelMedium, color = InkMuted)
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Row(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Danger.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = Danger)
        Spacer(Modifier.width(10.dp))
        Text(message, color = Danger, style = MaterialTheme.typography.bodyMedium)
    }
}

@Preview(showBackground = true)
@Composable
private fun AuthPreview() {
    BD2GermanyTheme {
        AuthContent(AuthUiState(mode = AuthMode.Register, password = "Hallo123"), {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}
