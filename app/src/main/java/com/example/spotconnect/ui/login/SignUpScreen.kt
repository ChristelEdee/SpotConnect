package com.example.spotconnect.ui.login

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.local.ProfileResult
import com.example.spotconnect.requiredPermissions
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.launch

@Composable
fun SignUpScreen(
    modifier: Modifier = Modifier,
    onSignUpClick: () -> Unit = {},
    onLoginClick: () -> Unit = {},
) {
    var email by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var signUpError by rememberSaveable { mutableStateOf<String?>(null) }
    var isSigningUp by rememberSaveable { mutableStateOf(false) }

    val auth = Firebase.auth
    val context = LocalContext.current
    val userRepository = remember(context) { (context.applicationContext as SpotConnectApp).users }
    val scope = rememberCoroutineScope()

    // Permissions handling
    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { _ ->
            // Continue whether the user granted or denied; the app should still work without them
            onSignUpClick()
        }

    SignUpScreen(
        modifier = modifier,
        email = email,
        username = username,
        password = password,
        signUpError = signUpError,
        isSigningUp = isSigningUp,
        setEmail = { email = it },
        setUsername = { username = it },
        setPassword = { password = it },
        onSignUp = {
            signUpError = null
            isSigningUp = true
            scope.launch {
                val wantedUsername = username.trim()

                // Check the username before the account exists, so a taken name doesn't leave an
                // account behind without a profile.
                if (userRepository.isUsernameTaken(wantedUsername)) {
                    isSigningUp = false
                    signUpError = "That username is already taken."
                    return@launch
                }

                auth
                    .createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val user = auth.currentUser
                            if (user == null) {
                                isSigningUp = false
                                signUpError = "Sign up failed"
                                return@addOnCompleteListener
                            }

                            val profileUpdates =
                                userProfileChangeRequest {
                                    displayName = wantedUsername
                                }
                            user.updateProfile(profileUpdates)

                            scope.launch {
                                val result = userRepository.createProfile(user.uid, wantedUsername, wantedUsername)
                                isSigningUp = false
                                when (result) {
                                    is ProfileResult.Created -> {
                                        val perms = requiredPermissions()
                                        if (perms.isNotEmpty()) {
                                            permissionLauncher.launch(perms)
                                        } else {
                                            onSignUpClick()
                                        }
                                    }

                                    ProfileResult.UsernameTaken ->
                                        signUpError = "That username is already taken."

                                    ProfileResult.UsernameInvalid ->
                                        signUpError = "Use letters or numbers in your username."

                                    // The account exists, but the username was never claimed. Logging in
                                    // again finishes the profile.
                                    ProfileResult.Unavailable ->
                                        signUpError = "Couldn't check that username. Log in again to finish setting up."
                                }
                            }
                        } else {
                            isSigningUp = false
                            signUpError = task.exception?.message ?: "Sign up failed"
                        }
                    }
            }
        },
        onLoginClick = onLoginClick,
    )
}

@Composable
fun SignUpScreen(
    modifier: Modifier = Modifier,
    email: String,
    username: String,
    password: String,
    signUpError: String?,
    isSigningUp: Boolean,
    setEmail: (String) -> Unit,
    setUsername: (String) -> Unit,
    setPassword: (String) -> Unit,
    onSignUp: () -> Unit,
    onLoginClick: () -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xE4D1E7CE), Color(0xFFACDCAC))))
                .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Header()

        EmailField(email, setEmail)
        UsernameField(username, setUsername)
        PasswordField(password, setPassword)

        if (signUpError != null) {
            Text(
                text = signUpError,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        SignUpButton(email, username, password, isSigningUp, onSignUp)
        LogInOption(onLoginClick)
    }
}

@Composable
fun EmailField(
    email: String,
    setEmail: (String) -> Unit,
) {
    TextField(
        value = email,
        onValueChange = setEmail,
        placeholder = { Text(text = "enter email...", fontSize = 30.sp) },
        textStyle = TextStyle(fontSize = 30.sp),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Color.Green, RoundedCornerShape(12.dp)),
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

@Composable
fun UsernameField(
    username: String,
    setUsername: (String) -> Unit,
) {
    TextField(
        value = username,
        onValueChange = setUsername,
        placeholder = { Text(text = "enter username...", fontSize = 30.sp) },
        textStyle = TextStyle(fontSize = 30.sp),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Color.Green, RoundedCornerShape(12.dp)),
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

@Composable
fun SignUpButton(
    email: String,
    username: String,
    password: String,
    isSigningUp: Boolean,
    onSignUp: () -> Unit,
) {
    Button(
        onClick = onSignUp,
        enabled = email.isNotBlank() && username.isNotBlank() && password.isNotBlank() && !isSigningUp,
        modifier = Modifier.width(150.dp).padding(top = 16.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = Color.White,
            ),
    ) {
        if (isSigningUp) {
            CircularProgressIndicator(
                modifier = Modifier.height(20.dp).width(20.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        } else {
            Text(text = "Sign Up", fontSize = 20.sp)
        }
    }
}

@Composable
fun LogInOption(onLoginClick: () -> Unit) {
    Spacer(
        modifier =
            Modifier
                .height(15.dp)
                .width(15.dp),
    )

    Row {
        Text(
            text = "Already have an account?",
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.scrim,
        )
        Spacer(modifier = Modifier.width(2.dp))

        Text(
            text = "Log in!",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.clickable { onLoginClick() },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SignUpScreenPreview() {
    SpotConnectTheme {
        SignUpScreen(
            email = "",
            username = "",
            password = "",
            signUpError = null,
            isSigningUp = false,
            setEmail = {},
            setUsername = {},
            setPassword = {},
            onSignUp = {},
            onLoginClick = {},
        )
    }
}
