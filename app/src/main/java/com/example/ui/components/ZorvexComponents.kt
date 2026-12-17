package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.ZorvexThemeTokens
import kotlin.math.abs

@Composable
fun ZorvexGlassButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  accentColor: Color? = null,
) {
  val colors = ZorvexThemeTokens.colors
  val activeAccent = accentColor ?: colors.cyanGlow
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.minimumInteractiveComponentSize(),
    shape = RoundedCornerShape(14.dp),
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = activeAccent,
        contentColor = if (colors.isDark) colors.obsidianBackdrop else MaterialTheme.colorScheme.onPrimary,
      ),
  ) {
    if (icon != null) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(text = text, style = MaterialTheme.typography.titleSmall)
  }
}

@Composable
fun ZorvexGlassOutlinedButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  accentColor: Color? = null,
) {
  val colors = ZorvexThemeTokens.colors
  val activeAccent = accentColor ?: colors.violetGlow
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.minimumInteractiveComponentSize(),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.55f)),
    colors =
      ButtonDefaults.outlinedButtonColors(
        containerColor = colors.glassFill.copy(alpha = 0.5f),
        contentColor = activeAccent,
      ),
  ) {
    if (icon != null) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(text = text, style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
fun ZorvexSearchField(
  query: String,
  onQueryChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  onSearchSubmit: () -> Unit = {},
  fieldTag: String = "zorvex_search_field",
  clearTag: String = "zorvex_search_clear",
) {
  val colors = ZorvexThemeTokens.colors
  OutlinedTextField(
    value = query,
    onValueChange = onQueryChange,
    placeholder = {
      Text(
        text = placeholder,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    leadingIcon = {
      Icon(
        imageVector = Icons.Filled.Search,
        contentDescription = stringResource(id = R.string.cd_search_icon),
        tint = colors.violetGlow,
      )
    },
    trailingIcon = {
      if (query.isNotEmpty()) {
        IconButton(
          onClick = { onQueryChange("") },
          modifier = Modifier.minimumInteractiveComponentSize().testTag(clearTag),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(id = R.string.cd_clear_search),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    singleLine = true,
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
    shape = RoundedCornerShape(20.dp),
    colors =
      OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.violetSoft.copy(alpha = if (colors.isDark) 0.35f else 0.14f),
        unfocusedContainerColor = colors.violetSoft.copy(alpha = if (colors.isDark) 0.22f else 0.09f),
        focusedBorderColor = colors.violetGlow,
        unfocusedBorderColor = colors.violetGlow.copy(alpha = 0.4f),
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
      ),
    modifier = modifier.fillMaxWidth().testTag(fieldTag),
  )
}

@Composable
fun ZorvexAvatar(
  displayName: String,
  username: String,
  imageUrl: String = "",
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val initials =
    rememberInitials(displayName = displayName, username = username)
  val paletteOptions =
    listOf(
      listOf(colors.cyanGlow, colors.violetGlow),
      listOf(colors.violetGlow, colors.crimsonGlow),
      listOf(colors.crimsonGlow, colors.cyanGlow),
    )
  val gradientColors = paletteOptions[abs((username.ifBlank { displayName }).hashCode()) % paletteOptions.size]

  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(Brush.linearGradient(gradientColors))
        .border(1.5.dp, colors.glassHighlight, CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initials,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = if (colors.isDark) colors.obsidianBackdrop else MaterialTheme.colorScheme.onPrimary,
    )
    if (imageUrl.isNotBlank()) {
      AsyncImage(
        model = imageUrl,
        contentDescription = stringResource(id = R.string.cd_user_avatar, displayName.ifBlank { username }),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape),
      )
    }
  }
}

private fun rememberInitials(displayName: String, username: String): String {
  val source = displayName.trim().ifBlank { username.trim().removePrefix("@") }
  if (source.isBlank()) return "Z"
  val parts = source.split(Regex("\\s+")).filter { it.isNotBlank() }
  return if (parts.size >= 2) {
    "${parts.first().first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
  } else {
    source.take(2).uppercase()
  }
}

@Composable
fun ZorvexSectionHeading(
  title: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onActionClick: (() -> Unit)? = null,
) {
  val colors = ZorvexThemeTokens.colors
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    if (actionLabel != null && onActionClick != null) {
      Text(
        text = actionLabel,
        style = MaterialTheme.typography.labelLarge,
        color = colors.cyanGlow,
        modifier =
          Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onActionClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
      )
    }
  }
}

@Composable
fun ZorvexLoadingState(
  message: String,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  Column(
    modifier = modifier.fillMaxWidth().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    CircularProgressIndicator(color = colors.cyanGlow)
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
fun ZorvexEmptyState(
  title: String,
  subtitle: String,
  icon: ImageVector = Icons.Filled.Inbox,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(modifier = modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = colors.violetGlow,
        modifier = Modifier.size(36.dp),
      )
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
fun ZorvexErrorState(
  message: String,
  onRetry: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(modifier = modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(
        imageVector = Icons.Filled.ErrorOutline,
        contentDescription = null,
        tint = colors.crimsonGlow,
        modifier = Modifier.size(34.dp),
      )
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      if (onRetry != null) {
        Spacer(modifier = Modifier.height(14.dp))
        ZorvexGlassOutlinedButton(
          text = stringResource(id = R.string.action_retry),
          onClick = onRetry,
          accentColor = colors.crimsonGlow,
        )
      }
    }
  }
}
