package com.example.spotconnect.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * The pieces Log In and Sign Up are built from.
 *
 * The two screens are the same page in a different order — a title, some fields, a submit button
 * and a link to the other screen — so the parts live here once and each screen only says what is
 * different. Nothing in this file holds state: every value comes in as a parameter and every action
 * goes back out as a callback, which is what lets the screens be previewed and reused on their own.
 */

/**
 * The full-window page both screens sit on: a vertical green gradient, centred content, and the
 * screen's own padding.
 */
@Composable
fun AuthScaffold(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xE4D1E7CE), Color(0xFFACDCAC))))
                .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** The "Welcome to SpotConnect!" title, followed by the gap the first field sits under. */
@Composable
fun AuthHeader() {
    Column {
        Text(
            text = "Welcome to",
            style = MaterialTheme.typography.displayLarge,
            fontSize = 55.sp,
            color = MaterialTheme.colorScheme.scrim,
            fontWeight = FontWeight.Bold,
        )

        Text(
            text = "SpotConnect!",
            style = MaterialTheme.typography.displayLarge,
            fontSize = 55.sp,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold,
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
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(text = placeholder, fontSize = 30.sp) },
        visualTransformation = visualTransformation,
        textStyle = TextStyle(fontSize = 30.sp),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth().border(1.dp, Color.Green, RoundedCornerShape(12.dp)),
        colors =
            TextFieldDefaults.colors(
                focusedIndicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                unfocusedIndicatorColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    )

    Spacer(
        modifier =
            Modifier
                .height(20.dp)
                .width(20.dp),
    )
}

/** The failure message under the fields, or nothing while there is no failure. */
@Composable
fun AuthErrorText(message: String?) {
    if (message == null) return

    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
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
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.width(150.dp).padding(top = 16.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = Color.White,
            ),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.height(20.dp).width(20.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        } else {
            Text(text = label, fontSize = 20.sp)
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

    Row {
        Text(
            text = question,
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.scrim,
        )
        Spacer(modifier = Modifier.width(2.dp))

        Text(
            text = action,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.clickable { onClick() },
        )
    }
}
