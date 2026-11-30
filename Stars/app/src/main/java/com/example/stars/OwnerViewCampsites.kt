package com.example.stars

/**
 * helper composables to do with the owner viewing their own campsites from the owners tab
 */


import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

/**
 * Displays screen for the [currentUser] to view their owned campsites
 */
@Composable
fun OwnerViewCampsites(navController: NavController,
                       campsiteRepository: CampsiteRepository,
                       imageRepository: ImageRepository,
                       currentUser: UserProfile
){
    var search by remember { mutableStateOf("") }
    var campsites by remember { mutableStateOf<List<Campsite>>(emptyList())}
    var myCampsites by remember { mutableStateOf<List<Campsite>>(emptyList())}
    // false until loaded, so the screen shows a loading circle instead of "No campsites found"
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        campsites = campsiteRepository.getAll()

        val myCampsitesBuild: ArrayList<Campsite> = arrayListOf()
        for (campsite in campsites){
            if (campsite.ownerId == currentUser.id){
                myCampsitesBuild.add(campsite)
            }
        }
        myCampsites = myCampsitesBuild
        loaded = true
    }



    Column(
        modifier = Modifier
            .fillMaxSize()
        ,//.navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header
        ScreenHeader(
            navController = navController,
            title = "MY CAMPSITES"
        )

        // Content
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!loaded) {
                LoadingCircle()
            } else if (myCampsites.isEmpty()) {
                Text("No campsites found", color = StarsColors.OnBackground)
            } else {
                // List of campsites
                LazyColumn {
                    itemsIndexed(myCampsites) { index, campsite ->

                        CampsiteRow(
                            campsite = campsite,
                            color = StarsColors.Accent1,
                            onClick = {navController.navigate("campsite/${Uri.encode(campsite.id)}")},
                            imageRepository = imageRepository
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                    }
                }
            }
        }
    }
}