package com.example.spotconnect.ui.login

import androidx.activity.compose.rememberLauncherForActivityResult
<<<<<<< HEAD
<<<<<<< HEAD
import androidx.activity.result.contract.ActivityResultContracts
=======
>>>>>>> b2f35fe (Implemented the permissions + updated a bit of the navigation between login and sign up screen)
=======
import androidx.activity.result.contract.ActivityResultContracts
>>>>>>> 2d0fdca (Applied the ktln check and format.)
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
<<<<<<< HEAD
<<<<<<< HEAD
import com.example.spotconnect.requiredPermissions
=======
import androidx.activity.result.contract.ActivityResultContracts
import com.example.spotconnect.requiredPermissions
import androidx.compose.foundation.clickable
>>>>>>> b2f35fe (Implemented the permissions + updated a bit of the navigation between login and sign up screen)
=======
import com.example.spotconnect.requiredPermissions
>>>>>>> 2d0fdca (Applied the ktln check and format.)

@Composable
fun SignUpScreen(
    modifier: Modifier = Modifier,
    onSignUpClick: () -> Unit = {},
    onLogInClick: () -> Unit = {},
) {
    var email by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }

<<<<<<< HEAD
<<<<<<< HEAD
    // Permissions handling
=======
    //Permissions handling
>>>>>>> b2f35fe (Implemented the permissions + updated a bit of the navigation between login and sign up screen)
=======
    // Permissions handling
>>>>>>> 2d0fdca (Applied the ktln check and format.)
    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { _ ->
            // Continue whether the user granted or denied; the app should still work without them
            onSignUpClick()
        }

<<<<<<< HEAD
<<<<<<< HEAD
=======

>>>>>>> b2f35fe (Implemented the permissions + updated a bit of the navigation between login and sign up screen)
=======
>>>>>>> 2d0fdca (Applied the ktln check and format.)
    SignUpScreen(
        email,
        username,
        password,
        setEmail = { email = it },
        setUsername = { username = it },
        setPassword = { password = it },
        onSignUp = {
            // TODO: create the account here
            val perms = requiredPermissions()
            if (perms.isNotEmpty()) permissionLauncher.launch(perms) else onSignUpClick()
        },
<<<<<<< HEAD
<<<<<<< HEAD
        onLogInClick = onLogInClick,
=======
        onLoginClick = onLoginClick
>>>>>>> b2f35fe (Implemented the permissions + updated a bit of the navigation between login and sign up screen)
=======
        onLoginClick = onLogInClick,
>>>>>>> 89f6304 (Resolved merge errors)
    )
}

@Composable
fun SignUpScreen(
    email: String,
    username: String,
    password: String,
    setEmail: (String) -> Unit,
    setUsername: (String) -> Unit,
    setPassword: (String) -> Unit,
    onSignUp: () -> Unit,
    onLogInClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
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
        SignUpButton(email, username, password, onSignUp)
        LogInOption(onLogInClick)
    }
}

@Composable
fun EmailField(
    username: String,
    setUsername: (String) -> Unit,
) {
    TextField(
        value = username,
        onValueChange = setUsername,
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
fun SignUpButton(
    email: String,
    username: String,
    password: String,
    onSignUp: () -> Unit,
) {
    Button(
        onClick = onSignUp,
        enabled = email.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
        modifier = Modifier.width(150.dp).padding(top = 16.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = Color.White,
            ),
    ) {
        Text(text = "Sign Up", fontSize = 20.sp)
    }
}

@Composable
fun LogInOption(onLogInClick: () -> Unit) {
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
            modifier = Modifier.clickable { onLogInClick() },
        )
    }
}
<<<<<<< HEAD
<<<<<<< HEAD
=======

>>>>>>> b2f35fe (Implemented the permissions + updated a bit of the navigation between login and sign up screen)
=======
>>>>>>> 2d0fdca (Applied the ktln check and format.)
