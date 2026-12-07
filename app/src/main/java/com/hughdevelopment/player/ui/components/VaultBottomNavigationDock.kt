package com.hughdevelopment.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hughdevelopment.player.ui.theme.LocalVaultTheme
import com.hughdevelopment.player.ui.theme.SpecularGlassRimTop
import com.hughdevelopment.player.ui.theme.VaultFontCategory
import com.hughdevelopment.player.ui.viewmodel.AppScreen

private data class DockDestination(
    val screen: AppScreen,
    val label: String,
    val icon: ImageVector
)

/**
 * VaultBottomNavigationDock // Dock Inferior M3 Ergonômico Ancorado na Zona do Polegar
 *
 * Implements Topic 4:
 * - Anchored in the ergonomic thumb zone at the base of the screen
 * - Seamless fluid coupling with the MiniPlayer directly above
 * - Responsive M3 navigation destinations: Library, Folders, Downloads, Pantheon Store, Settings
 * - Neo-glassmorphic translucency with theme-adaptive active pill glow and haptic feedback
 */
@Composable
fun VaultBottomNavigationDock(
    currentScreen: AppScreen,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalVaultTheme.current

    val destinations = remember {
        listOf(
            DockDestination(AppScreen.LIBRARY, "BIBLIOTECA", Icons.AutoMirrored.Filled.QueueMusic),
            DockDestination(AppScreen.FOLDERS, "PASTAS", Icons.Default.Folder),
            DockDestination(AppScreen.DOWNLOADS, "DOWNLOADS", Icons.Outlined.CloudDownload),
            DockDestination(AppScreen.THEME_STORE, "PANTHEON", Icons.Default.Palette),
            DockDestination(AppScreen.SETTINGS, "AJUSTES", Icons.Default.Settings)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .neoGlassCard(
                cornerRadius = if (theme.isBrutalistSharp) 0.dp else 20.dp,
                backgroundColor = theme.surfaceColor.copy(alpha = 0.94f),
                borderWidth = 1.dp,
                topRimColor = SpecularGlassRimTop,
                bottomRimColor = theme.cardBorderColor.copy(alpha = 0.35f)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (dest in destinations) {
                DockItem(
                    dest = dest,
                    isSelected = currentScreen == dest.screen,
                    onNavigate = onNavigate
                )
            }
        }
    }
}

@Composable
private fun RowScope.DockItem(
    dest: DockDestination,
    isSelected: Boolean,
    onNavigate: (AppScreen) -> Unit
) {
    val theme = LocalVaultTheme.current
    val haptic = LocalHapticFeedback.current

    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.15f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "DockIconScale"
    )

    val tintColor by animateColorAsState(
        targetValue = if (isSelected) theme.primaryAccent else theme.textMuted.copy(alpha = 0.65f),
        label = "DockTintColor"
    )

    val pillBgColor by animateColorAsState(
        targetValue = if (isSelected) theme.primaryAccent.copy(alpha = 0.16f) else Color.Transparent,
        label = "DockPillBg"
    )

    val pillBorderColor by animateColorAsState(
        targetValue = if (isSelected) theme.primaryAccent.copy(alpha = 0.45f) else Color.Transparent,
        label = "DockPillBorder"
    )

    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (!isSelected) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNavigate(dest.screen)
                }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Active Pill Container
        Box(
            modifier = Modifier
                .height(28.dp)
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(pillBgColor)
                .border(0.8.dp, pillBorderColor, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = dest.icon,
                contentDescription = dest.label,
                tint = tintColor,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        val labelFontFamily = when (theme.fontCategory) {
            VaultFontCategory.SERIF -> FontFamily.Serif
            VaultFontCategory.SANS_SERIF -> FontFamily.SansSerif
            VaultFontCategory.MONOSPACE -> FontFamily.Monospace
        }

        Text(
            text = dest.label,
            color = tintColor,
            fontSize = 8.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontFamily = labelFontFamily,
            letterSpacing = 0.5.sp,
            maxLines = 1
        )
    }
}
