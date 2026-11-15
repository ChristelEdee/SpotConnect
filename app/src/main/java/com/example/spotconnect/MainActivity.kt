package com.example.spotconnect

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.spotconnect.ui.history.HistoryScreen
import com.example.spotconnect.ui.home.HomeScreen
import com.example.spotconnect.ui.login.LogInScreen
import com.example.spotconnect.ui.profile.ProfileScreen
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Keep the local cache in step with the cloud while the app is open.
        (application as SpotConnectApp).sync.start()

        setContent {
            SpotConnectTheme {
                RootNavigation()
            }
        }
    }
}

@Composable
fun RootNavigation() {
    val rootNavController = rememberNavController()
    NavHost(navController = rootNavController, startDestination = "Login") {
        composable("Login") {
            LogInScreen(
                onLoginClick = {
                    rootNavController.navigate("Main") {
                        popUpTo("Login") { inclusive = true }
                    }
                },
                onSignUpClick = {
                    rootNavController.navigate("SignUp")
                },
            )
        }
        composable("SignUp") {
            com.example.spotconnect.ui.login.SignUpScreen(
                onSignUpClick = {
                    rootNavController.navigate("Main") {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onLoginClick = {
                    rootNavController.popBackStack()
                },
            )
        }
        composable("Main") {
            MainScreen(
                onLogout = {
                    Firebase.auth.signOut()
                    rootNavController.navigate("Login") {
                        // Remove the signed-in navigation tree, including saved bottom tabs.
                        popUpTo(rootNavController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}

sealed class BottomNavItem(
    val route: String,
    val label: String,
) {
    data object Home : BottomNavItem("home", "Home")

    data object Social : BottomNavItem("social", "Social")

    data object History : BottomNavItem("history", "History")

    data object Profile : BottomNavItem("profile", "Profile")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onLogout: () -> Unit) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(title = { Text("SpotConnect") })
        },
        bottomBar = {
            NavigationBar {
                val items =
                    listOf(
                        BottomNavItem.Home,
                        BottomNavItem.Social,
                        BottomNavItem.History,
                        BottomNavItem.Profile,
                    )
                items.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.startDestinationId) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(item.label.take(1)) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavItem.Home.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(BottomNavItem.Home.route) { HomeScreen() }
            // Placeholder until the Social screen (issue #11) is built.
            composable(BottomNavItem.Social.route) { DummyScreen(BottomNavItem.Social.label) }
            composable(BottomNavItem.History.route) { HistoryScreen() }
            composable(BottomNavItem.Profile.route) { ProfileScreen(onLogout = onLogout) }
        }
    }
}

@Composable
fun DummyScreen(name: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = name, style = MaterialTheme.typography.headlineLarge)
    }
}

/*
 * Builds the list of runtime permissions to request, based on the device's Android version.
 *
 * - Location permissions
 * - Android 12+ (API 31): Bluetooth permissions (scan, connect, advertise)
 * - Android 13+ (API 33): notification permission
 *
 * On older versions these are either granted at install time or not required,
 * so the list may be empty.
 *
 * Returns the permissions to pass to the permission launcher
 */
fun requiredPermissions(): Array<String> {
    val perms =
        mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { // Android 12+
        perms += Manifest.permission.BLUETOOTH_SCAN
        perms += Manifest.permission.BLUETOOTH_CONNECT
        perms += Manifest.permission.BLUETOOTH_ADVERTISE
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // Android 13+
        perms += Manifest.permission.POST_NOTIFICATIONS
    }
    return perms.toTypedArray()
}
