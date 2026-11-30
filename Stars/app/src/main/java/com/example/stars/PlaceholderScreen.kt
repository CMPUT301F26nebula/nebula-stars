/*
Composables for a proxy screen
 */
package com.example.stars

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController

/**
 * A generic proxy screen with no data
 * @param navController
 */
@Composable
fun PlaceholderScreen(title: String = "", navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StarsColors.Background)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header
        ScreenHeader(
            navController = navController,
            title = title
        )

        StarsBackground {
        }
    }
}

@Preview
@Composable
fun PlaceholderScreenPreview() {
    PlaceholderScreen("Placeholder", rememberNavController())
}