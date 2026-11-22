package com.example.spotconnect.ui.login

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.SignUpUiState

/**
 * The sign-up form, drawn from [state] alone.
 *
 * This is the stateless half of the screen: every value is a parameter and every action a callback,
 * so it can be previewed or reused without a ViewModel, Firebase or an Activity for the permission
 * request. [SignUpScreen] supplies the state and the actions.
 *
 * @param onEmailChange reports edits to the email field.
 * @param onUsernameChange reports edits to the username field.
 * @param onPasswordChange reports edits to the password field.
 * @param onSignUp creates the account; the button disables itself while [SignUpUiState.canSubmit]
 * is false.
 * @param onLogin returns to the sign-in screen.
 */
@Composable
fun SignUpContent(
    state: SignUpUiState,
    modifier: Modifier = Modifier,
    onEmailChange: (String) -> Unit = {},
    onUsernameChange: (String) -> Unit = {},
    onPasswordChange: (String) -> Unit = {},
    onSignUp: () -> Unit = {},
    onLogin: () -> Unit = {},
) {
    AuthScaffold(modifier) {
        AuthHeader()

        EmailField(state.email, onEmailChange)
        UsernameField(state.username, onUsernameChange)
        PasswordField(state.password, onPasswordChange)
        AuthErrorText(state.error)
        AuthSubmitButton(
            label = "Sign Up",
            isLoading = state.isSigningUp,
            enabled = state.canSubmit,
            onClick = onSignUp,
        )
        AuthSwitchPrompt(question = "Already have an account?", action = "Log in!", onClick = onLogin)
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun SignUpContentPreview() {
    SpotConnectTheme {
        SignUpContent(state = SignUpUiState())
    }
}

@Preview(showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SignUpContentDarkPreview() {
    SpotConnectTheme {
        SignUpContent(state = SignUpUiState())
    }
}

@Preview(showBackground = true)
@Composable
private fun SignUpContentErrorPreview() {
    SpotConnectTheme {
        SignUpContent(
            state =
                SignUpUiState(
                    email = "alex@example.com",
                    username = "alex",
                    password = "hunter2",
                    error = "That username is already taken.",
                ),
        )
    }
}
