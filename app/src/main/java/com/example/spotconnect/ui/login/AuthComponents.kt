package com.example.spotconnect.ui.login

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spotconnect.R

/*
 * The pieces Log In and Sign Up are built from.
 *
 * The two screens are the same page in a different order — a title, some fields, a submit button
 * and a link to the other screen — so the parts live here once and each screen only says what is
 * different. Nothing in this file holds state: every value comes in as a parameter and every action
 * goes back out as a callback, which is what lets the screens be previewed and reused on their own.
 */

/** The mock-up's typeface. Jersey 15 only ships Regular 400, so nothing here asks for bold. */
internal val JerseyFontFamily = FontFamily(Font(R.font.jersey15_regular))

/**
 * The full-window page both screens sit on: the halftone backdrop, safe insets and the screen's own
 * padding. It scrolls only when the keyboard or a short screen needs the room.
 */
@Composable
fun AuthScaffold(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AuthBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/*
 * The intro plays once for the app process, so rotating the phone or moving to Sign Up does not
 * replay it. Previews never animate.
 */
private object AuthIntroState {
    var hasPlayed = false
}

/**
 * The "Welcome to SpotConnect!" title.
 *
 * It drops in from above and squashes once on the first auth screen of the process, then settles.
 */
@Composable
fun AuthHeader() {
    val inspection = LocalInspectionMode.current
    val shouldAnimate =
        remember {
            if (inspection || AuthIntroState.hasPlayed) {
                false
            } else {
                AuthIntroState.hasPlayed = true
                true
            }
        }
    val drop = remember { Animatable(if (shouldAnimate) 0f else 1f) }
    val squash = remember { Animatable(0f) }
    val dropDistance = with(LocalDensity.current) { 380.dp.toPx() }

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        drop.animateTo(1f, tween(durationMillis = 450, easing = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)))
        squash.animateTo(1f, tween(durationMillis = 90))
        squash.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
    }

    val titleStyle = MaterialTheme.typography.displayLarge.copy(fontFamily = JerseyFontFamily)

    Column(
        modifier =
            Modifier.graphicsLayer {
                translationY = -(1f - drop.value) * dropDistance
                scaleX = 1f + 0.08f * squash.value
                scaleY = 1f - 0.14f * squash.value
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
    ) {
        Text(
            text = "Welcome to",
            style = titleStyle,
            fontSize = 55.sp,
            lineHeight = 56.sp,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Normal,
        )

        Text(
            text = "SpotConnect!",
            style = titleStyle,
            fontSize = 55.sp,
            lineHeight = 56.sp,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Normal,
        )
    }

    Spacer(
        modifier =
            Modifier
                .height(60.dp)
                .width(60.dp),
    )
}

/** The email field, shared by both screens. */
@Composable
fun EmailField(
    email: String,
    setEmail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AuthTextField(
        value = email,
        onValueChange = setEmail,
        placeholder = "enter email...",
        modifier = modifier,
    )
}

/** The password field, shared by both screens; its text is masked. */
@Composable
fun PasswordField(
    password: String,
    setPassword: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AuthTextField(
        value = password,
        onValueChange = setPassword,
        placeholder = "enter password...",
        modifier = modifier,
        visualTransformation = PasswordVisualTransformation(),
    )
}

/** The username field, used only by Sign Up. */
@Composable
fun UsernameField(
    username: String,
    setUsername: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AuthTextField(
        value = username,
        onValueChange = setUsername,
        placeholder = "enter username...",
        modifier = modifier,
    )
}

/**
 * One bordered field in the sign-in style.
 *
 * Email, password and username differ only in their placeholder and whether the text is masked, so
 * they share this body and the styled wrappers above; a new field costs one wrapper, not a copy of
 * the styling.
 */
@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val fill =
        Brush.verticalGradient(
            listOf(
                colors.primaryContainer,
                lerp(colors.primaryContainer, colors.surface, 0.28f),
            ),
        )

    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                modifier = Modifier.fillMaxWidth(),
                fontFamily = JerseyFontFamily,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
                color = colors.onSurfaceVariant,
            )
        },
        visualTransformation = visualTransformation,
        textStyle =
            TextStyle(
                fontFamily = JerseyFontFamily,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
                color = colors.onPrimaryContainer,
            ),
        singleLine = true,
        shape = shape,
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(fill, shape)
                .border(1.dp, colors.primary, shape),
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                errorContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                errorIndicatorColor = Color.Transparent,
                cursorColor = colors.primary,
                focusedTextColor = colors.onPrimaryContainer,
                unfocusedTextColor = colors.onPrimaryContainer,
                focusedPlaceholderColor = colors.onSurfaceVariant,
                unfocusedPlaceholderColor = colors.onSurfaceVariant,
            ),
    )

    Spacer(modifier = Modifier.height(20.dp))
}

/** The failure message under the fields, or nothing while there is no failure. */
@Composable
fun AuthErrorText(message: String?) {
    if (message == null) return

    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        fontFamily = JerseyFontFamily,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/**
 * The main action of an auth screen.
 *
 * While [isLoading] the button shows a spinner instead of its label, and [enabled] is the screen's
 * own rule for when the action may run, so neither screen has to repeat the button's styling.
 */
@Composable
fun AuthSubmitButton(
    label: String,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        modifier = Modifier.padding(top = 16.dp).width(150.dp).height(48.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                disabledContainerColor = colors.secondaryContainer,
                disabledContentColor = colors.onSecondaryContainer,
            ),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.height(20.dp).width(20.dp),
                color = colors.onSecondaryContainer,
                strokeWidth = 2.dp,
            )
        } else {
            Text(
                text = label,
                fontFamily = JerseyFontFamily,
                fontSize = 20.sp,
            )
        }
    }
}

/**
 * The line that moves the user to the other auth screen, such as "No account? Sign Up!".
 *
 * [question] is plain text and [action] is the tappable part, so Log In and Sign Up share the line
 * and only swap the words.
 */
@Composable
fun AuthSwitchPrompt(
    question: String,
    action: String,
    onClick: () -> Unit,
) {
    Spacer(
        modifier =
            Modifier
                .height(15.dp)
                .width(15.dp),
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = question,
            fontFamily = JerseyFontFamily,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.width(4.dp))

        Text(
            text = action,
            fontFamily = JerseyFontFamily,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        )
    }
}
