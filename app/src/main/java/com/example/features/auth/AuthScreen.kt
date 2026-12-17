package com.example.features.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.data.auth.CredentialManagerHelper
import com.example.data.auth.GoogleCredentialOutcome
import com.example.domain.model.AuthAccountSnapshot
import com.example.domain.model.UserSessionState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ChromeWordmark
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.ZorvexThemeTokens
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
  viewModel: AuthViewModel,
  modifier: Modifier = Modifier,
) {
  val formState by viewModel.formState.collectAsStateWithLifecycle()
  val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
  val sessionError by viewModel.sessionError.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val launchGoogleSignIn: () -> Unit = {
    viewModel.onGoogleSignInStarted()
    scope.launch {
      when (val outcome = CredentialManagerHelper.launchInteractiveSignIn(context)) {
        is GoogleCredentialOutcome.TokenReceived -> viewModel.onGoogleIdTokenReceived(outcome.idToken)
        GoogleCredentialOutcome.Cancelled -> viewModel.onGoogleSignInCancelled()
        GoogleCredentialOutcome.NoSavedCredential -> viewModel.onGoogleSignInCancelled()
        is GoogleCredentialOutcome.Failed -> viewModel.onGoogleSignInFailed(outcome.message)
      }
    }
  }

  AuthScreenContent(
    formState = formState,
    sessionState = sessionState,
    sessionError = sessionError,
    onDisplayNameChanged = viewModel::onDisplayNameChanged,
    onUsernameChanged = viewModel::onUsernameChanged,
    onBioChanged = viewModel::onBioChanged,
    onCountryCodeChanged = viewModel::onCountryCodeChanged,
    onGoogleSignInClick = launchGoogleSignIn,
    onCheckUsername = viewModel::checkUsernameAvailability,
    onCompleteRegistration = { account -> viewModel.completeProfileRegistration(account) },
    onSignOut = {
      viewModel.signOut { CredentialManagerHelper.clearCredentialStateSafely(context) }
    },
    modifier = modifier,
  )
}

@Composable
fun AuthScreenContent(
  formState: AuthFormState,
  sessionState: UserSessionState,
  sessionError: String?,
  onDisplayNameChanged: (String) -> Unit,
  onUsernameChanged: (String) -> Unit,
  onBioChanged: (String) -> Unit,
  onCountryCodeChanged: (String) -> Unit,
  onGoogleSignInClick: () -> Unit,
  onCheckUsername: () -> Unit,
  onCompleteRegistration: (AuthAccountSnapshot) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val scrollState = rememberScrollState()
  var visible by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) { visible = true }

  AtmosphericBackdrop(modifier = modifier.testTag("auth_screen")) {
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

        Column(
          modifier =
            Modifier.fillMaxSize()
              .widthIn(max = metrics.maxContentWidth)
              .verticalScroll(scrollState)
              .padding(horizontal = metrics.horizontalPadding, vertical = 14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          AnimatedVisibility(
            visible = visible,
            enter =
              fadeIn(tween(420)) +
                scaleIn(
                  initialScale = 0.90f,
                  animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                ),
          ) {
            ChromeWordmark(compactMode = true)
          }

          Spacer(modifier = Modifier.height(12.dp))

          val effectiveError = formState.errorBanner ?: sessionError
          if (effectiveError != null) {
            AuthBanner(
              message = effectiveError,
              isError = true,
              modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).testTag("auth_error_banner"),
            )
          }
          if (formState.infoBanner != null) {
            AuthBanner(
              message = formState.infoBanner,
              isError = false,
              modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).testTag("auth_info_banner"),
            )
          }

          AnimatedVisibility(
            visible = visible,
            enter =
              fadeIn(tween(520, delayMillis = 90)) +
                slideInVertically(tween(520, delayMillis = 90)) { it / 6 },
          ) {
            when (sessionState) {
              is UserSessionState.NeedsRegistration -> {
                CompleteRegistrationCard(
                  account = sessionState.account,
                  formState = formState,
                  onDisplayNameChanged = onDisplayNameChanged,
                  onUsernameChanged = onUsernameChanged,
                  onBioChanged = onBioChanged,
                  onCountryCodeChanged = onCountryCodeChanged,
                  onCheckUsername = onCheckUsername,
                  onCompleteRegistration = { onCompleteRegistration(sessionState.account) },
                  onSignOut = onSignOut,
                )
              }

              UserSessionState.Restoring -> {
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                  ) {
                    CircularProgressIndicator(color = colors.cyanGlow)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                      text = "Restoring encrypted Gmail session…",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              else -> {
                GmailOnlySignInCard(
                  isSubmitting = formState.isSubmitting,
                  onGoogleSignInClick = onGoogleSignInClick,
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GmailOnlySignInCard(
  isSubmitting: Boolean,
  onGoogleSignInClick: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val transition = rememberInfiniteTransition(label = "gmail_auth_card")
  val orbitAngle by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing)),
      label = "gmail_orbit_angle",
    )
  val pulseScale by
    transition.animateFloat(
      initialValue = 0.94f,
      targetValue = 1.08f,
      animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "gmail_pulse_scale",
    )
  val borderGlowAlpha by
    transition.animateFloat(
      initialValue = 0.45f,
      targetValue = 0.92f,
      animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "gmail_border_glow",
    )

  LiquidGlassSurface(
    shape = RoundedCornerShape(28.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(
          width = 1.5.dp,
          brush =
            Brush.linearGradient(
              listOf(
                colors.cyanGlow.copy(alpha = borderGlowAlpha),
                colors.violetGlow.copy(alpha = borderGlowAlpha * 0.85f),
                colors.crimsonGlow.copy(alpha = borderGlowAlpha * 0.7f),
              ),
            ),
          shape = RoundedCornerShape(28.dp),
        )
        .testTag("auth_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Compact Animated Gmail Orbital Crest + Verified Pill
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
          Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(colors.cyanSoft.copy(alpha = 0.28f))
            .border(1.dp, colors.cyanGlow.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        Box(
          modifier = Modifier.size(32.dp),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
              brush =
                Brush.sweepGradient(
                  listOf(
                    colors.cyanGlow,
                    colors.violetGlow,
                    colors.crimsonGlow,
                    colors.chromeLight,
                    colors.cyanGlow,
                  ),
                ),
              startAngle = orbitAngle,
              sweepAngle = 270f,
              useCenter = false,
              style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
            )
          }
          Box(
            modifier =
              Modifier.size(22.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(colors.glassFill.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Mail,
              contentDescription = null,
              tint = colors.chromeLight,
              modifier = Modifier.size(13.dp),
            )
          }
        }
        Icon(
          imageVector = Icons.Filled.VerifiedUser,
          contentDescription = null,
          tint = colors.cyanGlow,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = stringResource(id = R.string.auth_gmail_badge),
          style = MaterialTheme.typography.labelSmall,
          color = colors.cyanGlow,
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = stringResource(id = R.string.auth_title_login),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = stringResource(id = R.string.auth_subtitle_login),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(14.dp))

      GoogleSignInButton(
        label = stringResource(id = R.string.auth_google_sign_in),
        isLoading = isSubmitting,
        onClick = onGoogleSignInClick,
      )

      Spacer(modifier = Modifier.height(12.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AuthFeatureChip(label = "Instant Gmail Sync", accent = colors.cyanGlow)
        AuthFeatureChip(label = "Zero Passwords", accent = colors.violetGlow)
        AuthFeatureChip(label = "Verified Identity", accent = colors.crimsonGlow)
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Shield,
          contentDescription = null,
          tint = colors.textMuted,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = stringResource(id = R.string.auth_gmail_security_note),
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun AuthFeatureChip(label: String, accent: Color) {
  val colors = ZorvexThemeTokens.colors
  Box(
    modifier =
      Modifier
        .clip(RoundedCornerShape(100.dp))
        .background(colors.obsidianBackdrop.copy(alpha = 0.45f))
        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
        .padding(horizontal = 10.dp, vertical = 5.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun CompleteRegistrationCard(
  account: AuthAccountSnapshot,
  formState: AuthFormState,
  onDisplayNameChanged: (String) -> Unit,
  onUsernameChanged: (String) -> Unit,
  onBioChanged: (String) -> Unit,
  onCountryCodeChanged: (String) -> Unit,
  onCheckUsername: () -> Unit,
  onCompleteRegistration: () -> Unit,
  onSignOut: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors

  LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("complete_registration_card")) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(id = R.string.auth_title_complete_profile),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = stringResource(id = R.string.auth_subtitle_complete_profile),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = account.email,
        style = MaterialTheme.typography.labelLarge,
        color = colors.cyanGlow,
      )

      Spacer(modifier = Modifier.height(18.dp))

      ZorvexAuthTextField(
        value = formState.displayName,
        onValueChange = onDisplayNameChanged,
        label = stringResource(id = R.string.auth_display_name_label),
        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
        error = formState.displayNameError,
        modifier = Modifier.fillMaxWidth().testTag("registration_display_name_input"),
      )

      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ZorvexAuthTextField(
          value = formState.username,
          onValueChange = onUsernameChanged,
          label = stringResource(id = R.string.auth_username_label),
          leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
          trailingIcon = {
            if (formState.usernameAvailability == UsernameAvailabilityState.AVAILABLE) {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.statusSuccess)
            }
          },
          error = formState.usernameError,
          modifier = Modifier.weight(1f).testTag("registration_username_input"),
        )
        OutlinedButton(
          onClick = onCheckUsername,
          enabled = !formState.isSubmitting &&
            formState.usernameAvailability != UsernameAvailabilityState.CHECKING,
          modifier =
            Modifier.padding(top = 6.dp)
              .minimumInteractiveComponentSize()
              .testTag("check_username_button"),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.violetGlow),
        ) {
          if (formState.usernameAvailability == UsernameAvailabilityState.CHECKING) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          } else {
            Text(text = stringResource(id = R.string.auth_check_username_action))
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      ZorvexAuthTextField(
        value = formState.bio,
        onValueChange = onBioChanged,
        label = stringResource(id = R.string.auth_bio_label),
        error = formState.bioError,
        modifier = Modifier.fillMaxWidth().testTag("registration_bio_input"),
      )

      Spacer(modifier = Modifier.height(12.dp))

      ZorvexAuthTextField(
        value = formState.countryCode,
        onValueChange = onCountryCodeChanged,
        label = stringResource(id = R.string.auth_country_label),
        leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
        error = formState.countryCodeError,
        imeAction = ImeAction.Done,
        modifier = Modifier.fillMaxWidth().testTag("registration_country_input"),
      )

      Spacer(modifier = Modifier.height(20.dp))

      Button(
        onClick = onCompleteRegistration,
        enabled = !formState.isSubmitting,
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("complete_registration_button"),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = colors.cyanGlow,
            contentColor = colors.obsidianBackdrop,
          ),
      ) {
        if (formState.isSubmitting) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = colors.obsidianBackdrop,
            strokeWidth = 2.dp,
          )
        } else {
          Text(text = stringResource(id = R.string.auth_create_profile_action))
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      TextButton(
        onClick = onSignOut,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("registration_sign_out_button"),
      ) {
        Text(
          text = stringResource(id = R.string.auth_sign_out_action),
          color = colors.crimsonGlow,
        )
      }
    }
  }
}

@Composable
fun GoogleSignInButton(
  label: String,
  isLoading: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val transition = rememberInfiniteTransition(label = "gmail_button_sheen")
  val sheenX by
    transition.animateFloat(
      initialValue = -160f,
      targetValue = 760f,
      animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
      label = "sheen_x",
    )
  val buttonScale by
    transition.animateFloat(
      initialValue = 1f,
      targetValue = 1.02f,
      animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
      label = "button_breathe",
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer {
          scaleX = if (isLoading) 1f else buttonScale
          scaleY = if (isLoading) 1f else buttonScale
        }
        .minimumInteractiveComponentSize()
        .height(54.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(
          Brush.horizontalGradient(
            listOf(colors.cyanGlow, colors.chromeLight, colors.violetGlow),
          ),
        )
        .border(1.5.dp, colors.chromeLight.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
        .clickable(enabled = !isLoading, onClick = onClick)
        .testTag("google_sign_in_button"),
    contentAlignment = Alignment.Center,
  ) {
    // Sweeping glossy sheen highlight
    if (!isLoading) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
          brush =
            Brush.linearGradient(
              colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
              start = Offset(sheenX, 0f),
              end = Offset(sheenX + 140f, size.height),
            ),
        )
      }
    }

    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(22.dp),
        color = colors.obsidianBackdrop,
        strokeWidth = 2.5.dp,
      )
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
      ) {
        Box(
          modifier =
            Modifier.size(28.dp)
              .clip(CircleShape)
              .background(colors.obsidianBackdrop),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "G",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.chromeLight,
          )
        }
        Text(
          text = label,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = colors.obsidianBackdrop,
        )
      }
    }
  }
}

@Composable
private fun ZorvexAuthTextField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  leadingIcon: @Composable (() -> Unit)? = null,
  trailingIcon: @Composable (() -> Unit)? = null,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  error: String? = null,
  keyboardType: KeyboardType = KeyboardType.Text,
  imeAction: ImeAction = ImeAction.Next,
) {
  val colors = ZorvexThemeTokens.colors
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
    visualTransformation = visualTransformation,
    isError = error != null,
    supportingText = error?.let { msg -> { Text(text = msg) } },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
    shape = RoundedCornerShape(14.dp),
    colors =
      OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.cyanGlow,
        unfocusedBorderColor = colors.hairlineBorder,
        errorBorderColor = colors.crimsonGlow,
        focusedLabelColor = colors.cyanGlow,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
      ),
    modifier = modifier,
  )
}

@Composable
private fun AuthBanner(
  message: String,
  isError: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val accent = if (isError) colors.crimsonGlow else colors.violetGlow
  val background = if (isError) colors.crimsonSoft else colors.violetSoft

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(14.dp))
        .background(background)
        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
      contentDescription = null,
      tint = accent,
    )
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
