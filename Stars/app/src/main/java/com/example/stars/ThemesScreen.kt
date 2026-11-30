/*
Composables for users to select their app theme
 */
package com.example.stars

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.stars.ui.theme.ThemePresets
import kotlinx.coroutines.launch

/**
 * Lets the [currentUser] pick a color theme, and their choice is saved in [userRepository]
 */
@Composable
fun ThemesScreen(navController: NavController, currentUser: UserProfile, userRepository: UserRepository) {
    val scope = rememberCoroutineScope()

    // same shape for every theme button
    val buttonShape = RoundedCornerShape(
        topStart = 5.dp,
        topEnd = 5.dp,
        bottomStart = 5.dp,
        bottomEnd = 15.dp
    )

    // start the picker from the users saved custom color
    val savedHsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(Color(currentUser.customColor).toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(savedHsv[0]) }
    var saturation by remember { mutableFloatStateOf(savedHsv[1]) }
    var lightBackground by remember { mutableStateOf(currentUser.customLight) }
    val customSelected = StarsColors.palette.name == ThemePresets.CUSTOM

    // recolors the app right away, used while dragging
    fun applyCustom() {
        StarsColors.palette = ThemePresets.custom(Color.hsv(hue, saturation, 1f), lightBackground)
    }

    // saves the custom color to firestore
    fun saveCustom() {
        currentUser.theme = ThemePresets.CUSTOM
        currentUser.customColor = Color.hsv(hue, saturation, 1f).toArgb().toLong() and 0xFFFFFFFFL
        currentUser.customLight = lightBackground
        scope.launch { userRepository.addOrUpdate(currentUser) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StarsColors.Background)
            .navigationBarsPadding()
    ) {
        ScreenHeader(navController = navController, title = "Themes")

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (preset in ThemePresets.all) {
                val selected = StarsColors.palette.name == preset.name

                Button(
                    onClick = {
                        StarsColors.palette = preset
                        currentUser.theme = preset.name
                        scope.launch { userRepository.addOrUpdate(currentUser) } //save
                    },
                    modifier = Modifier.size(width = 300.dp, height = 50.dp),
                    shape = buttonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) StarsColors.Highlight else StarsColors.Accent1,
                        contentColor = if (selected) StarsColors.OnHighlight else StarsColors.OnAccent
                    )
                ) {
                    Text(
                        text = if (selected) "✓ ${preset.name}" else preset.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // custom theme, picking it opens the color picker below it
            Button(
                onClick = {
                    applyCustom()
                    saveCustom()
                },
                modifier = Modifier.size(width = 300.dp, height = 50.dp).testTag("Custom theme"),
                shape = buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (customSelected) StarsColors.Highlight else StarsColors.Accent1,
                    contentColor = if (customSelected) StarsColors.OnHighlight else StarsColors.OnAccent
                )
            ) {
                Text(
                    text = if (customSelected) "✓ Custom" else "Custom",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (customSelected) {
                CustomColorPicker(
                    hue = hue,
                    saturation = saturation,
                    lightBackground = lightBackground,
                    onHueChange = { hue = it; applyCustom() },
                    onSaturationChange = { saturation = it; applyCustom() },
                    onLightBackgroundChange = { lightBackground = it; applyCustom(); saveCustom() },
                    onDone = { saveCustom() }
                )
            }
        }
    }
}

/**
 * [hue] and [saturation] sliders and a [lightBackground] switch and a strip previewing the Custom theme colors
 * @param onHueChange callback when hue changes from default
 * @param onSaturationChange callback when saturation changes
 * @param onLightBackgroundChange callback when background mode changes
 * @param onDone callback on confirmation of colour
 */
@Composable
fun CustomColorPicker(
    hue: Float,
    saturation: Float,
    lightBackground: Boolean,
    onHueChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onLightBackgroundChange: (Boolean) -> Unit,
    onDone: () -> Unit
) {
    val preview = ThemePresets.custom(Color.hsv(hue, saturation, 1f), lightBackground)

    Column(
        modifier = Modifier
            .width(300.dp)
            .background(StarsColors.Surface, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Colour", color = StarsColors.OnSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        GradientSlider(
            value = hue,
            onValueChange = onHueChange,
            onValueChangeFinished = onDone,
            range = 0f..360f,
            gradient = List(7) { Color.hsv(it * 60f, 1f, 1f) }, // red, yellow, green, cyan, blue, magenta, red
            testTag = "Hue slider"
        )

        Text("Intensity", color = StarsColors.OnSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        GradientSlider(
            value = saturation,
            onValueChange = onSaturationChange,
            onValueChangeFinished = onDone,
            range = 0f..1f,
            gradient = listOf(Color.hsv(hue, 0f, 1f), Color.hsv(hue, 1f, 1f)),
            testTag = "Intensity slider"
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Light background",
                color = StarsColors.OnSurface,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = lightBackground,
                onCheckedChange = onLightBackgroundChange,
                modifier = Modifier.testTag("Light background")
            )
        }
    }
}

/**
 * A slider with a color gradient behind it
 * @param value default value
 * @param onValueChange callback when value changes
 * @param onValueChangeFinished callback when user confirms value
 * @param range set of possible values
 * @param gradient set of colours to display
 * @param testTag for debug purposes
 */
@Composable
private fun GradientSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    range: ClosedFloatingPointRange<Float>,
    gradient: List<Color>,
    testTag: String
) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.horizontalGradient(gradient))
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = StarsColors.OnSurface,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth().testTag(testTag)
        )
    }
}