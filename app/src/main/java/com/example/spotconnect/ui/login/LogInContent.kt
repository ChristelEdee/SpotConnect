package com.example.spotconnect.ui.login

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.LogInUiState

/**
 * The sign-in form, drawn from [state] alone.
 *
 * This is the stateless half of the screen: every value is a parameter and every action a callback,
 * so a preview, a screenshot test or a future redesign works against it without a ViewModel,
 * Firebase or a navigation stack. [LogInScreen] supplies the state and the actions.
 *
 * @param onEmailChange reports edits to the email field.
 * @param onPasswordChange reports edits to the password field.
 * @param onLogin runs the sign-in; the button disables itself while [LogInUiState.canSubmit] is
 * false.
 * @param onSignUp opens the sign-up screen.
 */
@Composable
fun LogInContent(
    state: LogInUiState,
    modifier: Modifier = Modifier,
    onEmailChange: (String) -> Unit = {},
    onPasswordChange: (String) -> Unit = {},
    onLogin: () -> Unit = {},
    onSignUp: () -> Unit = {},
) {
    AuthScaffold(modifier) {
        AuthHeader()

        EmailField(state.email, onEmailChange)
        PasswordField(state.password, onPasswordChange)
        AuthErrorText(state.error)
        AuthSubmitButton(
            label = "Log In",
            isLoading = state.isLoggingIn,
            enabled = state.canSubmit,
            onClick = onLogin,
        )
        AuthSwitchPrompt(question = "No account?", action = "Sign Up!", onClick = onSignUp)
    }
}

@Preview(showBackground = true)
@Composable
private fun LogInContentPreview() {
    SpotConnectTheme {
        LogInContent(state = LogInUiState())
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LogInContentDarkPreview() {
    SpotConnectTheme {
        LogInContent(state = LogInUiState())
    }
}

@Preview(showBackground = true)
@Composable
private fun LogInContentErrorPreview() {
    SpotConnectTheme {
        LogInContent(
            state =
                LogInUiState(
                    email = "alex@example.com",
                    password = "hunter2",
                    error = "The password is invalid or the user does not have a password.",
                ),
        )
    }
}
