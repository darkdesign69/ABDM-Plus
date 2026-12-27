package com.abdownloadmanager.resources.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

val ABDMIcons.AppIcon: ImageVector
    get() {
        _AppIcon?.let { return it }
        return ImageVector.Builder(
            name = "AppIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 108f,
            viewportHeight = 108f,
        ).apply {
            addPath(addPathNodes("M0,0 H108 V108 H0 Z"), fill = SolidColor(Color(0xFF191A20)))
            addPath(addPathNodes("M40,57 H34 A10,10 0,0 1,34 37 H39 A15,15 0,0 1,69 37 H74 A10,10 0,0 1,74 57 H68"), stroke = SolidColor(Color(0xFFA9ABBA)), strokeLineWidth = 6f)
            addPath(addPathNodes("M51,39 H57 V50 H65 L54,62 L43,50 H51 Z"), fill = SolidColor(Color(0xFFE8E9F0)))
            addPath(addPathNodes("M35,67 H48 L53,71 H73 L70,83 H38 Z"), fill = SolidColor(Color(0xFFE8E9F0)))
        }.build().also { _AppIcon = it }
    }

private var _AppIcon: ImageVector? = null
