package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.Asset
import com.example.ui.AssetViewModel
import com.example.ui.screens.AssetDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GmailSyncScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        val navController = rememberNavController()
        val viewModel: AssetViewModel = viewModel()
        
        // Track currently selected asset for detail preview in standard navigation state
        var currentSelectedAsset by remember { mutableStateOf<Asset?>(null) }

        NavHost(
          navController = navController,
          startDestination = "dashboard",
          modifier = Modifier.fillMaxSize()
        ) {
          composable("dashboard") {
            DashboardScreen(
              viewModel = viewModel,
              onSelectAsset = { asset ->
                currentSelectedAsset = asset
                navController.navigate("detail")
              },
              onNavigateToScan = {
                navController.navigate("scan")
              },
              onNavigateToGmail = {
                navController.navigate("gmail_sync")
              }
            )
          }

          composable("scan") {
            ScanScreen(
              viewModel = viewModel,
              onNavigateBack = {
                navController.popBackStack()
              },
              onSuccessVault = {
                navController.popBackStack()
              }
            )
          }

          composable("gmail_sync") {
            GmailSyncScreen(
              viewModel = viewModel,
              onNavigateBack = {
                navController.popBackStack()
              }
            )
          }

          composable("detail") {
            currentSelectedAsset?.let { asset ->
              // Get the newest state of the elected asset to reflect family sharing or updates
              val assetsList by viewModel.assets.collectAsState()
              val liveAsset = assetsList.find { it.id == asset.id } ?: asset

              AssetDetailScreen(
                viewModel = viewModel,
                asset = liveAsset,
                onNavigateBack = {
                  navController.popBackStack()
                }
              )
            } ?: LaunchedEffect(Unit) {
              navController.popBackStack()
            }
          }
        }
      }
    }
  }
}
