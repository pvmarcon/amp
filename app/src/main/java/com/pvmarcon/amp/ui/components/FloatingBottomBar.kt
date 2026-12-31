package com.pvmarcon.amp.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.pvmarcon.amp.R
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors

enum class AmpNavDestination(
    val id: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        id = "home",
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    DISCOVER(
        id = "discover",
        labelRes = R.string.nav_discover,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore
    ),
    LIBRARY(
        id = "library",
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic
    ),
    SEARCH(
        id = "search",
        labelRes = R.string.nav_tab_search,
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search
    )
}

/**
 * Floating translucent functional-layer bottom navigation bar (Início, Descobrir, Biblioteca, Busca)
 * with solid dark fallback on Android < 12 or when reduced transparency is requested.
 */
@Composable
fun FloatingBottomBar(
    currentDestination: AmpNavDestination,
    onSelectDestination: (AmpNavDestination) -> Unit,
    modifier: Modifier = Modifier,
    reduceTransparency: Boolean = false
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val useGlass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !reduceTransparency
    val containerColor = if (useGlass) AmpColors.GlassRegular else AmpColors.Surface1

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 12.dp,
                    shape = AmpRadii.LargeShape,
                    clip = false
                )
                .clip(AmpRadii.LargeShape)
                .background(containerColor)
                .border(
                    width = 1.dp,
                    color = AmpColors.GlassBorder,
                    shape = AmpRadii.LargeShape
                )
                .padding(horizontal = AmpSpacing.Xs, vertical = AmpSpacing.Xxs),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmpNavDestination.entries.forEach { destination ->
                val isSelected = destination == currentDestination
                val tint = if (isSelected) dynamicColors.accent else AmpColors.TextSecondary
                val interactionSource = remember(destination.id) { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(
                            minWidth = AmpSpacing.TouchTargetMin,
                            minHeight = AmpSpacing.TouchTargetMin
                        )
                        .clip(AmpRadii.MediumShape)
                        .semantics(mergeDescendants = true) {
                            selected = isSelected
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectDestination(destination) }
                        )
                        .padding(vertical = 6.dp)
                        .testTag("nav_tab_${destination.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = stringResource(destination.labelRes),
                        style = AmpTextStyles.Caption1.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
