package com.example.spotconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.spotconnect.screens.LogInScreen
import com.example.spotconnect.ui.theme.SpotConnectTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpotConnectTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    LogInScreen(
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}

// @Composable
// fun Greeting(
//    name: String,
//    modifier: Modifier = Modifier,
// ) {
//    Text(
//        text = "Hello $name!",
//        modifier = modifier,
//    )
// }
//
// @Preview(showBackground = true)
// @Composable
// fun GreetingPreview() {
//    SpotConnectTheme {
//        Greeting("Android")
//    }
// }
