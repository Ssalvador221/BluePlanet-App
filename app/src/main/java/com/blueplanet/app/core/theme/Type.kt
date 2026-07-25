package com.blueplanet.app.core.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.blueplanet.app.R

val BluePlanetFontFamily = FontFamily(Font(R.font.abeezee))

val BluePlanetTypography = Typography(
    headlineMedium = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 28.sp),
    titleLarge = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 22.sp),
    bodyLarge = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 14.sp),
    labelLarge = TextStyle(fontFamily = BluePlanetFontFamily, fontSize = 14.sp),
)
