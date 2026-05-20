package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.*
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Edge-to-Edge display mode
        enableEdgeToEdge()
        
        setContent {
            MyApplicationTheme {
                val factory = remember { MainViewModelFactory(applicationContext) }
                val viewModel: MainViewModel = viewModel(factory = factory)
                
                val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        // Only show navigation bar on main tabs (not active full screen chat)
                        if (currentScreen != "chat") {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 8.dp
                            ) {
                                NavigationBarItem(
                                    selected = currentScreen == "explore",
                                    onClick = { viewModel.navigateTo("explore") },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Default.CompassCalibration,
                                            contentDescription = "Explore"
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "Companions",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_explore")
                                )

                                NavigationBarItem(
                                    selected = currentScreen == "skills",
                                    onClick = { viewModel.navigateTo("skills") },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Default.ListAlt,
                                            contentDescription = "Skills"
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "Portfolios",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_skills")
                                )

                                NavigationBarItem(
                                    selected = currentScreen == "profile",
                                    onClick = { viewModel.navigateTo("profile") },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = "Profile"
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "Profile",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_profile")
                                )

                                NavigationBarItem(
                                    selected = currentScreen == "settings",
                                    onClick = { viewModel.navigateTo("settings") },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Settings"
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "Orchestra",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_settings")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    when (currentScreen) {
                        "explore" -> {
                            ExploreScreen(
                                viewModel = viewModel,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "skills" -> {
                            SkillsScreen(
                                viewModel = viewModel,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "profile" -> {
                            ProfileScreen(
                                viewModel = viewModel,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "settings" -> {
                            SettingsScreen(
                                viewModel = viewModel,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        "chat" -> {
                            ChatScreen(
                                viewModel = viewModel,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }
    }
}
