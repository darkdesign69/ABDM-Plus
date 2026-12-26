package com.abdownloadmanager.resources.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.abdownloadmanager.resources.ABDMIcons

val ABDMIcons.AppIcon: ImageVector
    get() {
        if (_AppIcon != null) {
            return _AppIcon!!
        }
        _AppIcon = ImageVector.Builder(
            name = "AppIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 72f,
            viewportHeight = 72f,
        ).apply {
            // own dark tile so the mark is readable on light themes too
            path(fill = SolidColor(Color(0xFF08302B))) {
                moveTo(16f, 0f)
                lineTo(56f, 0f)
                quadTo(72f, 0f, 72f, 16f)
                lineTo(72f, 56f)
                quadTo(72f, 72f, 56f, 72f)
                lineTo(16f, 72f)
                quadTo(0f, 72f, 0f, 56f)
                lineTo(0f, 16f)
                quadTo(0f, 0f, 16f, 0f)
                close()
            }
            path(fill = SolidColor(Color(0xFF3DF2B0))) {
                moveTo(20f, 12f)
                lineTo(32f, 12f)
                lineTo(32f, 30f)
                lineTo(42f, 30f)
                lineTo(26f, 48f)
                lineTo(10f, 30f)
                lineTo(20f, 30f)
                close()
            }
            path(fill = SolidColor(Color(0xFFFFFFFF))) {
                moveTo(14f, 48f)
                lineTo(20f, 48f)
                lineTo(20f, 54f)
                lineTo(52f, 54f)
                lineTo(52f, 48f)
                lineTo(58f, 48f)
                lineTo(58f, 60f)
                lineTo(14f, 60f)
                close()
            }
            path(fill = SolidColor(Color(0xFFFFB020))) {
                moveTo(50f, 14f)
                lineTo(57f, 14f)
                lineTo(57f, 22f)
                lineTo(65f, 22f)
                lineTo(65f, 29f)
                lineTo(57f, 29f)
                lineTo(57f, 37f)
                lineTo(50f, 37f)
                lineTo(50f, 29f)
                lineTo(42f, 29f)
                lineTo(42f, 22f)
                lineTo(50f, 22f)
                close()
            }
        }.build()
        return _AppIcon!!
    }

private var _AppIcon: ImageVector? = null
