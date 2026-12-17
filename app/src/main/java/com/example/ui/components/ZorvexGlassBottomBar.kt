package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.navigation.ZorvexDestination
import com.example.ui.theme.ZorvexThemeTokens

data class ZorvexNavTabMeta(
  val destination: ZorvexDestination,
  val labelRes: Int,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
  val testTag: String,
)

private val zorvexNavTabs =
  listOf(
    ZorvexNavTabMeta(
      destination = ZorvexDestination.Home,
      labelRes = R.string.nav_home,
      activeIcon = Icons.Filled.Home,
      inactiveIcon = Icons.Outlined.Home,
      testTag = "nav_tab_home",
    ),
    ZorvexNavTabMeta(
      destination = ZorvexDestination.Discover,
      labelRes = R.string.nav_discover,
      activeIcon = Icons.Filled.Explore,
      inactiveIcon = Icons.Outlined.Explore,
      testTag = "nav_tab_discover",
    ),
    ZorvexNavTabMeta(
      destination = ZorvexDestination.Upload,
      labelRes = R.string.nav_upload,
      activeIcon = Icons.Filled.Add,
      inactiveIcon = Icons.Filled.Add,
      testTag = "nav_tab_upload",
    ),
    ZorvexNavTabMeta(
      destination = ZorvexDestination.Inbox,
      labelRes = R.string.nav_inbox,
      activeIcon = Icons.Filled.ChatBubble,
      inactiveIcon = Icons.Outlined.ChatBubbleOutline,
      testTag = "nav_tab_inbox",
    ),
    ZorvexNavTabMeta(
      destination = ZorvexDestination.Profile,
      labelRes = R.string.nav_profile,
      activeIcon = Icons.Filled.Person,
      inactiveIcon = Icons.Outlined.PersonOutline,
      testTag = "nav_tab_profile",
    ),
  )

@Composable
private fun accentBrushForTab(destination: ZorvexDestination): List<Color> {
  val colors = ZorvexThemeTokens.colors
  return when (destination) {
    ZorvexDestination.Home -> listOf(colors.cyanGlow, colors.violetGlow)
    ZorvexDestination.Discover -> listOf(colors.violetGlow, colors.cyanGlow)
    ZorvexDestination.Upload -> listOf(colors.cyanGlow, colors.violetGlow, colors.crimsonGlow)
    ZorvexDestination.Inbox -> listOf(colors.violetGlow, colors.crimsonGlow)
    ZorvexDestination.Profile -> listOf(colors.crimsonGlow, colors.cyanGlow)
    else -> listOf(colors.cyanGlow, colors.violetGlow)
  }
}

@Composable
private fun primaryAccentForTab(destination: ZorvexDestination): Color {
  val colors = ZorvexThemeTokens.colors
  return when (destination) {
    ZorvexDestination.Home -> colors.cyanGlow
    ZorvexDestination.Discover -> colors.violetGlow
    ZorvexDestination.Upload -> colors.crimsonGlow
    ZorvexDestination.Inbox -> colors.violetGlow
    ZorvexDestination.Profile -> colors.cyanGlow
    else -> colors.cyanGlow
  }
}

@Composable
fun ZorvexGlassBottomBar(
  currentRoute: String?,
  onSelectDestination: (ZorvexDestination) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 14.dp, vertical = 10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = Color.Transparent,
      border =
        BorderStroke(
          width = 1.dp,
          brush =
            Brush.horizontalGradient(
              listOf(
                colors.glassHighlight,
                colors.violetSoft.copy(alpha = 0.65f),
                colors.cyanSoft.copy(alpha = 0.65f),
                colors.glassHighlight,
              ),
            ),
        ),
      shadowElevation = if (colors.isDark) 16.dp else 8.dp,
      modifier = Modifier.fillMaxWidth().testTag("zorvex_bottom_bar"),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(
                  colors.glassFill.copy(alpha = if (colors.isDark) 0.90f else 0.95f),
                  colors.deepVoid.copy(alpha = if (colors.isDark) 0.94f else 0.88f),
                ),
              ),
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        zorvexNavTabs.forEach { tab ->
          val selected = currentRoute == tab.destination.route
          ZorvexBottomBarItem(
            tab = tab,
            selected = selected,
            onClick = { onSelectDestination(tab.destination) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun ZorvexBottomBarItem(
  tab: ZorvexNavTabMeta,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val label = stringResource(id = tab.labelRes)
  val isUpload = tab.destination == ZorvexDestination.Upload
  val accentColors = accentBrushForTab(tab.destination)
  val activeColor = primaryAccentForTab(tab.destination)

  val iconScale by
    animateFloatAsState(
      targetValue = if (selected) 1.08f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "tab_icon_scale",
    )
  val labelColor by
    animateColorAsState(
      targetValue = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
      label = "tab_label_color",
    )

  Column(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(18.dp))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Tab,
          onClick = onClick,
        )
        .padding(vertical = 4.dp)
        .testTag(tab.testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    val pillModifier =
      if (isUpload) {
        Modifier.size(width = 48.dp, height = 34.dp)
          .scale(iconScale)
          .shadow(elevation = if (selected) 10.dp else 4.dp, shape = RoundedCornerShape(14.dp), ambientColor = activeColor)
          .clip(RoundedCornerShape(14.dp))
          .background(Brush.linearGradient(accentColors))
          .border(1.dp, colors.glassHighlight, RoundedCornerShape(14.dp))
      } else {
        Modifier.size(width = 44.dp, height = 32.dp)
          .scale(iconScale)
          .clip(RoundedCornerShape(14.dp))
          .background(
            if (selected) {
              Brush.linearGradient(accentColors.map { it.copy(alpha = if (colors.isDark) 0.28f else 0.16f) })
            } else {
              Brush.linearGradient(
                listOf(
                  colors.glassFill.copy(alpha = 0.24f),
                  colors.glassFill.copy(alpha = 0.12f),
                ),
              )
            },
          )
          .border(
            width = if (selected) 1.2.dp else 0.75.dp,
            color = if (selected) activeColor.copy(alpha = 0.75f) else colors.hairlineBorder,
            shape = RoundedCornerShape(14.dp),
          )
      }

    Box(modifier = pillModifier, contentAlignment = Alignment.Center) {
      Icon(
        imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
        contentDescription = label,
        tint =
          when {
            isUpload -> if (colors.isDark) colors.obsidianBackdrop else MaterialTheme.colorScheme.onPrimary
            selected -> activeColor
            else -> MaterialTheme.colorScheme.onSurfaceVariant
          },
        modifier = Modifier.size(20.dp),
      )
    }

    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = labelColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (selected) {
      Spacer(modifier = Modifier.height(2.dp))
      Box(
        modifier =
          Modifier.size(width = 16.dp, height = 2.5.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(accentColors)),
      )
    } else {
      Spacer(modifier = Modifier.height(4.5.dp))
    }
  }
}

@Composable
fun ZorvexNavigationRail(
  currentRoute: String?,
  onSelectDestination: (ZorvexDestination) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = Color.Transparent,
    border = BorderStroke(1.dp, colors.hairlineBorder),
    modifier = modifier.fillMaxHeight().width(88.dp).padding(vertical = 16.dp, horizontal = 8.dp).testTag("zorvex_navigation_rail"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxHeight()
          .background(colors.glassFill.copy(alpha = if (colors.isDark) 0.88f else 0.94f))
          .padding(vertical = 14.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceEvenly,
    ) {
      zorvexNavTabs.forEach { tab ->
        ZorvexBottomBarItem(
          tab = tab,
          selected = currentRoute == tab.destination.route,
          onClick = { onSelectDestination(tab.destination) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}
