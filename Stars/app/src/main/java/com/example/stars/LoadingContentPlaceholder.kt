/*
Proxies for content not yet loaded
 */
package com.example.stars

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/*
function created from claude prompt: "can you add a loading circle to all pages for before they are loaded."
claude opus 5.5 2026-11-29
https://claude.ai/code/cshk_01V7kgqrBGU1Kmunw7sHP8m4BmNPwQGWcbBsx2o5ZFaa6i
 */
/**
 * Fills the enclosing space and shows a spinning loading circle in the middle.
 * Use it while a screen's data is still being fetched.
 *
 * @param modifier defaults to filling the available space
 */
@Composable
fun LoadingCircle(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = StarsColors.OnBackground)
    }
}

/**
 * Fills the enclosing space and shows the loading circle.
 * (Kept under its old name so existing screens that used the "Loading..." text get the circle.)
 */
@Composable
fun LoadingText() {
    LoadingCircle()
}
