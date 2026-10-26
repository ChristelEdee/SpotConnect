package com.example.spotconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.spotconnect.ui.theme.SpotConnectTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpotConnectTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Greeting(
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Greeting(
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(title = { Text("SpotConnect") })
        },
//        bottomBar = {
//            //navbar setup
//            NavigationBar {
//                AppRoute.entries.forEach { route ->
//                    NavigationBarItem(
//                        selected = currentRoute == route,
//                        onClick = {
//                            navController.navigate(route.label) {
//                                //One version of every page in stack
//                                launchSingleTop = true
//                                // Restore state when reselecting a previously selected item
//                                restoreState = true
//                            }
//                        },
//                        //Icon naming
//                        icon = { Text(route.label.uppercase().take(1)) },
//                        label = { Text(route.label) }
//                    )
//                }
//            }
//        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "Login",
            modifier = Modifier.padding(innerPadding)
        ) {
            //Home screen
            composable("Login") {
                LoginScreen()
            }
//            //Social screen
//            composable(AppRoute.SOCIAL.label) {
//                SocialScreen(user = mainViewModel.selectedUser.value)
//            }
//            //History screen
//            composable(AppRoute.HISTORY.label) {
//                HistoryScreen(
//                    users = mainViewModel.usersList,
//                    onNavigateToSocial = { selectedUser ->
//                        // Select the user tapped from the History list
//                        mainViewModel.selectUser(selectedUser)
//
//                        // Navigate to Social and ensure bottom bar syncs up properly
//                        navController.navigate(AppRoute.SOCIAL.label) {
//                            popUpTo(navController.graph.startDestinationId) {
//                                saveState = true
//                            }
//                            launchSingleTop = true
//                            restoreState = true
//                        }
//                    }
//                )
//            }
//            //Profile screen (info page)
//            composable(AppRoute.PROFILE.label) { ProfileScreen() }
        }
    }
}
