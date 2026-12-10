package com.personalos.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val PersonalOsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),   // Inputs & buttons
    medium = RoundedCornerShape(16.dp),  // Standard cards
    large = RoundedCornerShape(16.dp),   // Feature cards / sheets
    extraLarge = RoundedCornerShape(24.dp)
)

val PillShape = RoundedCornerShape(999.dp)