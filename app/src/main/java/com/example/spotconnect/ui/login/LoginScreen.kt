package com.example.spotconnect.ui.login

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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun LogInScreen(
    modifier: Modifier = Modifier,
    onLoginClick: () -> Unit = {},
    onSignUpClick: () -> Unit = {},
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var loginError by rememberSaveable { mutableStateOf<String?>(null) }
    var isLoggingIn by rememberSaveable { mutableStateOf(false) }
    val auth = Firebase.auth
    val context = LocalContext.current
    val userRepository = remember(context) { (context.applicationContext as SpotConnectApp).users }
    val scope = rememberCoroutineScope()

    LogInScreen(
        modifier = modifier,
        email = email,
        password = password,
        loginError = loginError,
        isLoggingIn = isLoggingIn,
        setEmail = {
            email = it
        },
        setPassword = { password = it },
        onLogin = {
            loginError = null
            isLoggingIn = true
            auth
                .signInWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val user = auth.currentUser
                        scope.launch {
                            // Accounts created before profiles existed get one the first time they log in.
                            if (user != null) {
                                userRepository.ensureProfile(user.uid, user.displayName, user.email)
                            }
                            isLoggingIn = false
                            onLoginClick()
                        }
                    } else {
                        isLoggingIn = false
                        loginError = task.exception?.message ?: "Login failed"
                    }
                }
        },
        onSignUp = onSignUpClick,
    )
}

@Composable
fun LogInScreen(
    modifier: Modifier = Modifier,
    email: String,
    password: String,
    loginError: String?,
    isLoggingIn: Boolean,
    setEmail: (String) -> Unit,
    setPassword: (String) -> Unit,
    onLogin: () -> Unit,
    onSignUp: () -> Unit,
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

        LoginEmailField(email, setEmail)
        PasswordField(password, setPassword)
        if (loginError != null) {
            Text(
                text = loginError,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        LogInButton(email, password, isLoggingIn, onLogin)
        SignUpOption(onSignUp)
    }
}

@Composable
fun Header() {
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

@Composable
fun LoginEmailField(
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
fun PasswordField(
    password: String,
    setPassword: (String) -> Unit,
) {
    TextField(
        value = password,
        onValueChange = setPassword,
        placeholder = { Text(text = "enter password...", fontSize = 30.sp) },
        visualTransformation = PasswordVisualTransformation(),
        textStyle = TextStyle(fontSize = 30.sp),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Color.Green, RoundedCornerShape(12.dp)),
        colors =
            TextFieldDefaults.colors(
                focusedIndicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                unfocusedIndicatorColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    )
}

@Composable
fun SignUpOption(onSignUp: () -> Unit) {
    Spacer(
        modifier =
            Modifier
                .height(15.dp)
                .width(15.dp),
    )

    Row {
        Text(text = "No account?", style = MaterialTheme.typography.bodyLarge, fontSize = 20.sp, color = MaterialTheme.colorScheme.scrim)
        Spacer(modifier = Modifier.width(2.dp))

        Text(
            text = "Sign Up!",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.clickable { onSignUp() },
        )
    }
}

@Composable
fun LogInButton(
    username: String,
    password: String,
    isLoggingIn: Boolean,
    onLogin: () -> Unit,
) {
    Button(
        onClick = onLogin,
        enabled = username.isNotBlank() && password.isNotBlank() && !isLoggingIn,
        modifier = Modifier.width(150.dp).padding(top = 16.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = Color.White,
            ),
    ) {
        if (isLoggingIn) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.height(20.dp).width(20.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        } else {
            Text(text = "Log In", fontSize = 20.sp)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun LoginScreenPreview() {
    SpotConnectTheme {
        LogInScreen(
            email = "",
            password = "",
            loginError = null,
            isLoggingIn = false,
            setEmail = {},
            setPassword = {},
            onLogin = {},
            onSignUp = {},
        )
    }
}
