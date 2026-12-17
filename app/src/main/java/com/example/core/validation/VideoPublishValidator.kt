package com.example.core.validation

import com.example.domain.model.VideoEditSpec

data class HashtagValidationResult(
  val hashtags: List<String>,
  val validationResult: ValidationResult,
)

/**
 * Pure Kotlin validators for Part 6 video editing bounds, captions (max 500 chars),
 * hashtags (max 5 tags), and publishing readiness.
 */
object VideoPublishValidator {
  const val MAX_TITLE_LENGTH = 100
  const val MAX_TITLE_WORDS = 5
  const val MAX_CAPTION_LENGTH = 500
  const val MAX_HASHTAGS = 6
  const val MIN_TRIM_DURATION_MS = 500L
  private val HASHTAG_BODY_REGEX = Regex("^[a-zA-Z0-9_]{1,30}$")
  private val ALLOWED_ROTATIONS = setOf(0, 90, 180, 270)

  fun countWords(rawTitle: String): Int =
    rawTitle.trim().split(Regex("\\s+")).count { it.isNotBlank() }

  fun remainingTitleWords(rawTitle: String): Int =
    (MAX_TITLE_WORDS - countWords(rawTitle)).coerceAtLeast(0)

  fun validateTitle(rawTitle: String): ValidationResult {
    val title = rawTitle.trim()
    val words = countWords(title)
    return when {
      words > MAX_TITLE_WORDS ->
        ValidationResult.Invalid("Title must be $MAX_TITLE_WORDS words or fewer ($words/$MAX_TITLE_WORDS).")
      title.length > MAX_TITLE_LENGTH ->
        ValidationResult.Invalid("Title must be $MAX_TITLE_LENGTH characters or fewer.")
      else -> ValidationResult.Valid
    }
  }

  fun validateCaption(rawCaption: String): ValidationResult {
    val caption = rawCaption.trim()
    return when {
      caption.length > MAX_CAPTION_LENGTH ->
        ValidationResult.Invalid("Caption must be $MAX_CAPTION_LENGTH characters or fewer.")
      else -> ValidationResult.Valid
    }
  }

  fun remainingCaptionCharacters(rawCaption: String): Int =
    (MAX_CAPTION_LENGTH - rawCaption.length).coerceAtLeast(0)

  fun parseAndValidateHashtags(rawInput: String): HashtagValidationResult {
    val tokens =
      rawInput
        .split(Regex("[\\s,]+"))
        .map { it.trim().removePrefix("#") }
        .filter { it.isNotEmpty() }

    if (tokens.isEmpty()) {
      return HashtagValidationResult(emptyList(), ValidationResult.Valid)
    }

    val deduplicated = mutableListOf<String>()
    val seenLower = mutableSetOf<String>()
    for (token in tokens) {
      if (!HASHTAG_BODY_REGEX.matches(token)) {
        return HashtagValidationResult(
          hashtags = deduplicated,
          validationResult =
            ValidationResult.Invalid(
              "Hashtag #$token can only use letters, numbers, and underscores (max 30 chars).",
            ),
        )
      }
      val normalized = token.lowercase()
      if (seenLower.add(normalized)) {
        deduplicated.add(normalized)
      }
    }

    if (deduplicated.size > MAX_HASHTAGS) {
      return HashtagValidationResult(
        hashtags = deduplicated.take(MAX_HASHTAGS),
        validationResult = ValidationResult.Invalid("Maximum $MAX_HASHTAGS hashtags allowed."),
      )
    }

    return HashtagValidationResult(deduplicated, ValidationResult.Valid)
  }

  fun validateVideoForPublish(
    sourceUri: String,
    durationMs: Long,
    editSpec: VideoEditSpec,
    isMediaMissing: Boolean,
  ): ValidationResult {
    if (sourceUri.isBlank()) {
      return ValidationResult.Invalid("Select or record a video before publishing.")
    }
    if (isMediaMissing) {
      return ValidationResult.Invalid("Source video file is missing or inaccessible.")
    }
    if (durationMs < MIN_TRIM_DURATION_MS) {
      return ValidationResult.Invalid("Video duration must be at least 0.5 seconds.")
    }
    val effectiveEnd = if (editSpec.trimEndMs > 0L) editSpec.trimEndMs else durationMs
    if (editSpec.trimStartMs < 0L || effectiveEnd > durationMs || effectiveEnd - editSpec.trimStartMs < MIN_TRIM_DURATION_MS) {
      return ValidationResult.Invalid("Trimmed segment must be at least 0.5 seconds within video bounds.")
    }
    if (editSpec.rotationDegrees !in ALLOWED_ROTATIONS) {
      return ValidationResult.Invalid("Rotation must be 0, 90, 180, or 270 degrees.")
    }
    if (editSpec.playbackSpeed !in 0.25f..3.0f) {
      return ValidationResult.Invalid("Playback speed must be between 0.25x and 3.0x.")
    }
    return ValidationResult.Valid
  }
}
