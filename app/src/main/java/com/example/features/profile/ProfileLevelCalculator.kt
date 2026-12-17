package com.example.features.profile

import androidx.compose.ui.graphics.Color
import com.example.domain.model.PublicUserProfile
import com.example.ui.theme.FlagBlueBright
import com.example.ui.theme.FlagBluePrimary
import com.example.ui.theme.FlagCrimson
import com.example.ui.theme.FlagGold
import com.example.ui.theme.FlagGreen
import com.example.ui.theme.FlagRedDeep
import com.example.ui.theme.FlagRedPrimary
import com.example.ui.theme.FlagSaffron
import com.example.ui.theme.FlagSlate
import com.example.ui.theme.FlagWhite
import com.example.ui.theme.OverlayAmber
import com.example.ui.theme.OverlayMint
import com.example.ui.theme.ZorvexChromeLight
import com.example.ui.theme.ZorvexCrimson
import com.example.ui.theme.ZorvexCyan
import com.example.ui.theme.ZorvexSuccess
import com.example.ui.theme.ZorvexViolet
import java.util.Locale
import kotlin.math.absoluteValue
import kotlin.math.min

enum class LevelSymbolKind {
  SPARK,
  SIGNAL_WAVE,
  PRISM_DIAMOND,
  CHROME_SHIELD,
  APEX_STAR,
  VORTEX_SPIRAL,
  ECLIPSE_CRESCENT,
  COBALT_CROWN,
  CELESTIAL_NOVA,
  SOVEREIGN_INFINITY,
}

data class ProfileLevelTier(
  val level: Int,
  val title: String,
  val minFollowers: Long,
  val minLikes: Long,
  val symbolKind: LevelSymbolKind,
  val accentColor: Color,
)

data class ProfileLevelProgress(
  val currentLevel: Int,
  val currentTitle: String,
  val symbolKind: LevelSymbolKind,
  val accentColor: Color,
  val nextLevel: Int?,
  val nextFollowersTarget: Long,
  val nextLikesTarget: Long,
  val followersCount: Long,
  val likesCount: Long,
  val followerProgress: Float,
  val likesProgress: Float,
  val overallProgress: Float,
) {
  val followersRemaining: Long
    get() = (nextFollowersTarget - followersCount).coerceAtLeast(0L)

  val likesRemaining: Long
    get() = (nextLikesTarget - likesCount).coerceAtLeast(0L)
}

/**
 * Computes profile level (1..10) and unique symbol milestone progress strictly from authoritative
 * backend stats. Levels 1..3 retain original baseline thresholds while expanding to 10 total tiers.
 */
object ProfileLevelCalculator {

  val tiers: List<ProfileLevelTier> =
    listOf(
      ProfileLevelTier(1, "Initiate", 0L, 0L, LevelSymbolKind.SPARK, ZorvexCyan),
      ProfileLevelTier(2, "Rising Signal", 100L, 1_000L, LevelSymbolKind.SIGNAL_WAVE, ZorvexSuccess),
      ProfileLevelTier(3, "Prism Creator", 1_000L, 10_000L, LevelSymbolKind.PRISM_DIAMOND, ZorvexViolet),
      ProfileLevelTier(4, "Chrome Vanguard", 10_000L, 100_000L, LevelSymbolKind.CHROME_SHIELD, ZorvexChromeLight),
      ProfileLevelTier(5, "Apex Icon", 100_000L, 1_000_000L, LevelSymbolKind.APEX_STAR, OverlayAmber),
      ProfileLevelTier(6, "Vortex Star", 250_000L, 2_500_000L, LevelSymbolKind.VORTEX_SPIRAL, ZorvexCrimson),
      ProfileLevelTier(7, "Eclipse Warden", 500_000L, 5_000_000L, LevelSymbolKind.ECLIPSE_CRESCENT, OverlayMint),
      ProfileLevelTier(8, "Cobalt Monarch", 1_000_000L, 10_000_000L, LevelSymbolKind.COBALT_CROWN, FlagBlueBright),
      ProfileLevelTier(9, "Celestial Nova", 2_500_000L, 25_000_000L, LevelSymbolKind.CELESTIAL_NOVA, ZorvexCyan),
      ProfileLevelTier(10, "Sovereign Infinity", 5_000_000L, 50_000_000L, LevelSymbolKind.SOVEREIGN_INFINITY, ZorvexViolet),
    )

  fun tierForLevel(level: Int): ProfileLevelTier =
    tiers.firstOrNull { it.level == level } ?: tiers.first()

  fun evaluate(profile: PublicUserProfile): ProfileLevelProgress =
    evaluate(followersCount = profile.followersCount, likesCount = profile.likesCount)

  fun evaluate(followersCount: Long, likesCount: Long): ProfileLevelProgress {
    val safeFollowers = followersCount.coerceAtLeast(0L)
    val safeLikes = likesCount.coerceAtLeast(0L)

    var achievedIndex = 0
    for (i in tiers.indices) {
      val tier = tiers[i]
      if (safeFollowers >= tier.minFollowers && safeLikes >= tier.minLikes) {
        achievedIndex = i
      } else {
        break
      }
    }

    val currentTier = tiers[achievedIndex]
    val nextTier = tiers.getOrNull(achievedIndex + 1)
    if (nextTier == null) {
      return ProfileLevelProgress(
        currentLevel = currentTier.level,
        currentTitle = currentTier.title,
        symbolKind = currentTier.symbolKind,
        accentColor = currentTier.accentColor,
        nextLevel = null,
        nextFollowersTarget = currentTier.minFollowers,
        nextLikesTarget = currentTier.minLikes,
        followersCount = safeFollowers,
        likesCount = safeLikes,
        followerProgress = 1f,
        likesProgress = 1f,
        overallProgress = 1f,
      )
    }

    val followerProg =
      min(1f, safeFollowers.toFloat() / nextTier.minFollowers.coerceAtLeast(1L).toFloat())
    val likesProg =
      min(1f, safeLikes.toFloat() / nextTier.minLikes.coerceAtLeast(1L).toFloat())
    val overall = ((followerProg + likesProg) / 2f).coerceIn(0f, 1f)

    return ProfileLevelProgress(
      currentLevel = currentTier.level,
      currentTitle = currentTier.title,
      symbolKind = currentTier.symbolKind,
      accentColor = currentTier.accentColor,
      nextLevel = nextTier.level,
      nextFollowersTarget = nextTier.minFollowers,
      nextLikesTarget = nextTier.minLikes,
      followersCount = safeFollowers,
      likesCount = safeLikes,
      followerProgress = followerProg,
      likesProgress = likesProg,
      overallProgress = overall,
    )
  }
}

data class CountryOption(
  val code: String,
  val label: String,
  val flagAccents: List<Color>,
  val flagEmoji: String = countryFlagEmoji(code),
)

fun countryFlagEmoji(isoCode: String): String {
  val clean = isoCode.trim().uppercase(Locale.US)
  if (clean.length != 2 || clean.any { it !in 'A'..'Z' }) return "🌐"
  val first = 0x1F1E6 + (clean[0] - 'A')
  val second = 0x1F1E6 + (clean[1] - 'A')
  return String(Character.toChars(first)) + String(Character.toChars(second))
}

/**
 * Provides all ISO-3166 country selections with flag emojis and flag-inspired accent palettes for
 * profile regions. Selecting a country NEVER grants verification.
 */
object CountryThemeRegistry {
  val featuredCountries: List<CountryOption> =
    listOf(
      CountryOption("PK", "Pakistan", listOf(FlagGreen, FlagWhite, FlagGreen)),
      CountryOption("US", "United States", listOf(FlagBlueBright, FlagWhite, FlagRedPrimary)),
      CountryOption("GB", "United Kingdom", listOf(FlagBluePrimary, FlagWhite, FlagRedDeep)),
      CountryOption("AE", "United Arab Emirates", listOf(FlagRedPrimary, FlagGreen, FlagWhite)),
      CountryOption("SA", "Saudi Arabia", listOf(FlagGreen, FlagWhite, FlagGreen)),
      CountryOption("CA", "Canada", listOf(FlagRedPrimary, FlagWhite, FlagRedPrimary)),
      CountryOption("JP", "Japan", listOf(FlagWhite, FlagCrimson, FlagWhite)),
      CountryOption("DE", "Germany", listOf(FlagSlate, FlagRedDeep, FlagGold)),
      CountryOption("FR", "France", listOf(FlagBluePrimary, FlagWhite, FlagRedPrimary)),
      CountryOption("KR", "South Korea", listOf(FlagBluePrimary, FlagRedPrimary, FlagWhite)),
      CountryOption("BR", "Brazil", listOf(FlagGreen, FlagGold, FlagBluePrimary)),
      CountryOption("IN", "India", listOf(FlagSaffron, FlagWhite, FlagGreen)),
      CountryOption("NG", "Nigeria", listOf(FlagGreen, FlagWhite, FlagGreen)),
    )

  private val accentSwatches =
    listOf(
      FlagBlueBright,
      FlagGreen,
      FlagCrimson,
      FlagGold,
      FlagWhite,
      FlagSaffron,
      FlagBluePrimary,
      FlagRedDeep,
      FlagSlate,
    )

  val supportedCountries: List<CountryOption> by lazy {
    val featuredCodes = featuredCountries.map { it.code }.toSet()
    val extraCountries =
      Locale.getISOCountries()
        .asSequence()
        .map { code -> code.uppercase(Locale.US) }
        .filter { code -> code.length == 2 && code !in featuredCodes }
        .map { code ->
          val display = Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH).ifBlank { code }
          val hash = code.hashCode().absoluteValue
          val palette =
            listOf(
              accentSwatches[hash % accentSwatches.size],
              accentSwatches[(hash / 3) % accentSwatches.size],
              accentSwatches[(hash / 7) % accentSwatches.size],
            )
          CountryOption(
            code = code,
            label = display,
            flagAccents = palette,
            flagEmoji = countryFlagEmoji(code),
          )
        }
        .sortedBy { it.label }
        .toList()
    featuredCountries + extraCountries
  }

  fun findByCode(code: String): CountryOption? {
    val clean = code.trim().uppercase(Locale.US)
    if (clean.length != 2) return null
    return supportedCountries.firstOrNull { it.code.equals(clean, ignoreCase = true) }
  }
}
