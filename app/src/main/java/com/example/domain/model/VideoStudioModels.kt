package com.example.domain.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.OverlayAmber
import com.example.ui.theme.OverlayCrimson
import com.example.ui.theme.OverlayCyan
import com.example.ui.theme.OverlayMint
import com.example.ui.theme.OverlayObsidian
import com.example.ui.theme.OverlayViolet
import com.example.ui.theme.OverlayWhite
import java.util.UUID

enum class CameraFacing {
  BACK,
  FRONT,
}

enum class CameraFlashMode(val label: String) {
  OFF("Off"),
  ON("On"),
  AUTO("Auto"),
  TORCH("Torch"),
}

data class CameraResolutionOption(
  val id: String,
  val label: String,
)

enum class VideoCropPreset(val label: String, val ratioWidth: Float, val ratioHeight: Float) {
  ORIGINAL("Original", 0f, 0f),
  VERTICAL_9_16("9:16", 9f, 16f),
  PORTRAIT_4_5("4:5", 4f, 5f),
  SQUARE_1_1("1:1", 1f, 1f),
  CINEMA_16_9("16:9", 16f, 9f),
}

enum class VideoVisualEffect(val label: String, val summary: String) {
  NONE("None", "Clean source frame"),
  PULSE_GLOW("Pulse Glow", "Soft cyan/violet aura shimmer"),
  VIGNETTE_DEPTH("Vignette", "Cinematic darkened edge falloff"),
  CHROMATIC_EDGE("Chrome Edge", "Prism frame border refraction"),
  NEON_SHIMMER("Neon Bloom", "Specular highlight luminescence"),
  LETTERBOX_CINEMA("Cinema Bars", "2.39:1 anodized dark framing"),
}

enum class VideoTransitionType(val label: String) {
  NONE("Cut"),
  FADE_IN_OUT("Fade"),
  CYBER_FLASH("Cyan Flash"),
  SMOOTH_SLIDE("Slide"),
  CHROME_DISSOLVE("Dissolve"),
}

data class BuiltInSticker(
  val id: String,
  val label: String,
  val glyph: String,
  val accentColor: Color,
)

object BuiltInStickerCatalog {
  val stickers: List<BuiltInSticker> =
    listOf(
      BuiltInSticker("zx_prism", "ZORVEX Prism", "◆", OverlayCyan),
      BuiltInSticker("zx_live", "LIVE SIGNAL", "● REC", OverlayCrimson),
      BuiltInSticker("zx_beyond", "BEYOND", "✦ BEYOND", OverlayViolet),
      BuiltInSticker("zx_chrome", "CHROME 06", "◈ 06", OverlayWhite),
      BuiltInSticker("zx_bolt", "HYPER BOLT", "⚡", OverlayAmber),
      BuiltInSticker("zx_pulse", "CYBER PULSE", "〰", OverlayMint),
      BuiltInSticker("zx_star", "APEX STAR", "★", OverlayCyan),
      BuiltInSticker("zx_sound", "SONIC", "♫", OverlayViolet),
      BuiltInSticker("zx_flame", "IGNITE", "▲ HEAT", OverlayCrimson),
      BuiltInSticker("zx_verified", "ORIGIN", "❖", OverlayWhite),
    )

  fun findById(id: String): BuiltInSticker? = stickers.firstOrNull { it.id == id }
}

data class BuiltInMusicTrack(
  val id: String,
  val title: String,
  val mood: String,
  val bpm: Int,
)

object BuiltInMusicCatalog {
  val tracks: List<BuiltInMusicTrack> =
    listOf(
      BuiltInMusicTrack("none", "No Added Track", "Original audio only", 0),
      BuiltInMusicTrack("obsidian_drive", "Obsidian Drive", "Synthwave Foundation", 118),
      BuiltInMusicTrack("liquid_chrome", "Liquid Chrome", "Ambient Electronic", 96),
      BuiltInMusicTrack("cyan_horizon", "Cyan Horizon", "Upbeat Future Bass", 126),
      BuiltInMusicTrack("velvet_pulse", "Velvet Pulse", "Minimal Lo-Fi", 88),
    )
}

object TextOverlayPalette {
  val options: List<Color> =
    listOf(
      OverlayWhite,
      OverlayCyan,
      OverlayViolet,
      OverlayCrimson,
      OverlayAmber,
      OverlayMint,
      OverlayObsidian,
    )
}

data class TextOverlayItem(
  val id: String = UUID.randomUUID().toString(),
  val text: String,
  val colorArgb: Long,
  val xFraction: Float = 0.5f,
  val yFraction: Float = 0.5f,
  val scale: Float = 1.0f,
)

data class StickerOverlayItem(
  val id: String = UUID.randomUUID().toString(),
  val stickerId: String,
  val xFraction: Float = 0.5f,
  val yFraction: Float = 0.35f,
  val scale: Float = 1.0f,
)

data class VideoEditSpec(
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = 0L,
  val cropPreset: VideoCropPreset = VideoCropPreset.ORIGINAL,
  val rotationDegrees: Int = 0,
  val playbackSpeed: Float = 1.0f,
  val selectedFilterId: String = "original",
  val visualEffect: VideoVisualEffect = VideoVisualEffect.NONE,
  val transitionType: VideoTransitionType = VideoTransitionType.NONE,
  val musicTrackId: String = "none",
  val musicTrackTitle: String = "No Added Track",
  val originalVolume: Float = 1.0f,
  val addedMusicVolume: Float = 0.65f,
  val voiceoverUri: String = "",
  val voiceoverVolume: Float = 0.85f,
  val textOverlays: List<TextOverlayItem> = emptyList(),
  val stickerOverlays: List<StickerOverlayItem> = emptyList(),
)

enum class PublishAudience(val wireValue: String, val label: String) {
  PUBLIC("public", "Public"),
  FOLLOWERS("followers", "Followers"),
  PRIVATE("private", "Private");

  companion object {
    fun fromWire(raw: String?): PublishAudience =
      entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PUBLIC
  }
}

data class SelectedVideoSource(
  val uriString: String,
  val displayName: String,
  val durationMs: Long,
  val width: Int,
  val height: Int,
  val mimeType: String,
  val fromCamera: Boolean = false,
)

data class VideoDraft(
  val draftId: String = UUID.randomUUID().toString(),
  val ownerUid: String,
  val sourceUri: String,
  val sourceDisplayName: String,
  val durationMs: Long,
  val width: Int,
  val height: Int,
  val mimeType: String,
  val exportedOutputPath: String = "",
  val editSpec: VideoEditSpec = VideoEditSpec(trimStartMs = 0L, trimEndMs = durationMs),
  val title: String = "",
  val caption: String = "",
  val hashtags: List<String> = emptyList(),
  val audience: PublishAudience = PublishAudience.PUBLIC,
  val allowComments: Boolean = true,
  val allowDuetRemix: Boolean = true,
  val isAiGenerated: Boolean = false,
  val coverImageUri: String = "",
  val locationName: String = "",
  val videoLanguage: String = "English",
  val contentDisclosure: Boolean = false,
  val autoCheckCopyright: Boolean = false,
  val allowVisualSearch: Boolean = true,
  val allowHighQualityUpload: Boolean = true,
  val postAsTemplate: Boolean = false,
  val ageRestricted: Boolean = false,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
  val isMediaMissing: Boolean = false,
) {
  val isPhotoDraft: Boolean
    get() = mimeType.startsWith("image/", ignoreCase = true)
}

sealed interface VideoExportState {
  data object Idle : VideoExportState

  data class Exporting(val progressFraction: Float) : VideoExportState

  data class Completed(val outputPath: String, val fileSizeBytes: Long) : VideoExportState

  data object Cancelled : VideoExportState

  data class Failed(val message: String) : VideoExportState
}

enum class PublishPipelineStage {
  VALIDATION,
  EXPORT,
  UPLOAD_PREPARATION,
  UPLOAD,
  BACKEND_SYNC,
}

sealed interface VideoPublishPipelineState {
  data object Idle : VideoPublishPipelineState

  data object Validating : VideoPublishPipelineState

  data class Exporting(val progressFraction: Float) : VideoPublishPipelineState

  data object PreparingUpload : VideoPublishPipelineState

  data class Uploading(val progressFraction: Float) : VideoPublishPipelineState

  data class PendingBackend(val draftId: String, val message: String) : VideoPublishPipelineState

  data class Published(val remotePostId: String) : VideoPublishPipelineState

  data class Failed(
    val stage: PublishPipelineStage,
    val message: String,
    val retryable: Boolean = true,
  ) : VideoPublishPipelineState
}
