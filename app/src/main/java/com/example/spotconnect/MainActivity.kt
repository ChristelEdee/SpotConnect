package com.example.spotconnect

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
import com.example.spotconnect.ui.login.LogInScreen
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.spotconnect.ui.history.HistoryScreen
import com.example.spotconnect.ui.home.HomeScreen
import com.example.spotconnect.ui.login.LogInScreen
import com.example.spotconnect.ui.theme.SpotConnectTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
            MainScreen()
        }
    }
}

sealed class BottomNavItem(
    val route: String,
    val label: String,
) {
    data object ScreenA : BottomNavItem("screen_a", "Screen A")

    data object ScreenB : BottomNavItem("screen_b", "Screen B")

    data object History : BottomNavItem("history", "History")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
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
                        BottomNavItem.ScreenA,
                        BottomNavItem.ScreenB,
                        BottomNavItem.History,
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
            startDestination = BottomNavItem.ScreenA.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(BottomNavItem.ScreenA.route) { DummyScreen(BottomNavItem.ScreenA.label) }
            composable(BottomNavItem.ScreenB.route) { DummyScreen(BottomNavItem.ScreenB.label) }
            composable(BottomNavItem.History.route) { HistoryScreen() }
        }
    }
}

@Composable
fun DummyScreen(name: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = name, style = MaterialTheme.typography.headlineLarge)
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
            MainScreen()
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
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
        }
    }
}

@Composable
fun DummyScreen(name: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = name, style = MaterialTheme.typography.headlineLarge)
    }
}
