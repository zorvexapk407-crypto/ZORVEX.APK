package com.example.data.local.drafts

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.PublishAudience
import com.example.domain.model.StickerOverlayItem
import com.example.domain.model.TextOverlayItem
import com.example.domain.model.VideoCropPreset
import com.example.domain.model.VideoDraft
import com.example.domain.model.VideoEditSpec
import com.example.domain.model.VideoTransitionType
import com.example.domain.model.VideoVisualEffect
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "video_drafts")
data class VideoDraftEntity(
  @PrimaryKey val draftId: String,
  val ownerUid: String,
  val sourceUri: String,
  val sourceDisplayName: String,
  val durationMs: Long,
  val width: Int,
  val height: Int,
  val mimeType: String,
  val exportedOutputPath: String,
  val editSpecJson: String,
  val title: String,
  val caption: String,
  val hashtagsJson: String,
  val audienceWire: String,
  val allowComments: Boolean,
  val allowDuetRemix: Boolean,
  val isAiGenerated: Boolean,
  val createdAtEpochMs: Long,
  val updatedAtEpochMs: Long,
)

object VideoDraftMapper {

  fun toEntity(draft: VideoDraft): VideoDraftEntity =
    VideoDraftEntity(
      draftId = draft.draftId,
      ownerUid = draft.ownerUid,
      sourceUri = draft.sourceUri,
      sourceDisplayName = draft.sourceDisplayName,
      durationMs = draft.durationMs,
      width = draft.width,
      height = draft.height,
      mimeType = draft.mimeType,
      exportedOutputPath = draft.exportedOutputPath,
      editSpecJson = encodeEditSpec(draft.editSpec, draft),
      title = draft.title,
      caption = draft.caption,
      hashtagsJson = JSONArray(draft.hashtags).toString(),
      audienceWire = draft.audience.wireValue,
      allowComments = draft.allowComments,
      allowDuetRemix = draft.allowDuetRemix,
      isAiGenerated = draft.isAiGenerated,
      createdAtEpochMs = draft.createdAtEpochMs,
      updatedAtEpochMs = draft.updatedAtEpochMs,
    )

  fun toDomain(entity: VideoDraftEntity, isMediaMissing: Boolean): VideoDraft {
    val obj = runCatching { JSONObject(entity.editSpecJson) }.getOrNull()
    return VideoDraft(
      draftId = entity.draftId,
      ownerUid = entity.ownerUid,
      sourceUri = entity.sourceUri,
      sourceDisplayName = entity.sourceDisplayName,
      durationMs = entity.durationMs,
      width = entity.width,
      height = entity.height,
      mimeType = entity.mimeType,
      exportedOutputPath = entity.exportedOutputPath,
      editSpec = decodeEditSpec(entity.editSpecJson, entity.durationMs),
      title = entity.title,
      caption = entity.caption,
      hashtags = decodeHashtags(entity.hashtagsJson),
      audience = PublishAudience.fromWire(entity.audienceWire),
      allowComments = entity.allowComments,
      allowDuetRemix = entity.allowDuetRemix,
      isAiGenerated = entity.isAiGenerated,
      coverImageUri = obj?.optString("coverImageUri", "").orEmpty(),
      locationName = obj?.optString("locationName", "").orEmpty(),
      videoLanguage = obj?.optString("videoLanguage", "English").orEmpty().ifBlank { "English" },
      contentDisclosure = obj?.optBoolean("contentDisclosure", false) ?: false,
      autoCheckCopyright = obj?.optBoolean("autoCheckCopyright", false) ?: false,
      allowVisualSearch = obj?.optBoolean("allowVisualSearch", true) ?: true,
      allowHighQualityUpload = obj?.optBoolean("allowHighQualityUpload", true) ?: true,
      postAsTemplate = obj?.optBoolean("postAsTemplate", false) ?: false,
      ageRestricted = obj?.optBoolean("ageRestricted", false) ?: false,
      createdAtEpochMs = entity.createdAtEpochMs,
      updatedAtEpochMs = entity.updatedAtEpochMs,
      isMediaMissing = isMediaMissing,
    )
  }

  fun encodeEditSpec(spec: VideoEditSpec, draft: VideoDraft? = null): String {
    val textArray = JSONArray()
    spec.textOverlays.forEach { item ->
      textArray.put(
        JSONObject().apply {
          put("id", item.id)
          put("text", item.text)
          put("colorArgb", item.colorArgb)
          put("xFraction", item.xFraction.toDouble())
          put("yFraction", item.yFraction.toDouble())
          put("scale", item.scale.toDouble())
        },
      )
    }

    val stickerArray = JSONArray()
    spec.stickerOverlays.forEach { item ->
      stickerArray.put(
        JSONObject().apply {
          put("id", item.id)
          put("stickerId", item.stickerId)
          put("xFraction", item.xFraction.toDouble())
          put("yFraction", item.yFraction.toDouble())
          put("scale", item.scale.toDouble())
        },
      )
    }

    return JSONObject()
      .apply {
        put("trimStartMs", spec.trimStartMs)
        put("trimEndMs", spec.trimEndMs)
        put("cropPreset", spec.cropPreset.name)
        put("rotationDegrees", spec.rotationDegrees)
        put("playbackSpeed", spec.playbackSpeed.toDouble())
        put("selectedFilterId", spec.selectedFilterId)
        put("visualEffect", spec.visualEffect.name)
        put("transitionType", spec.transitionType.name)
        put("musicTrackId", spec.musicTrackId)
        put("musicTrackTitle", spec.musicTrackTitle)
        put("originalVolume", spec.originalVolume.toDouble())
        put("addedMusicVolume", spec.addedMusicVolume.toDouble())
        put("voiceoverUri", spec.voiceoverUri)
        put("voiceoverVolume", spec.voiceoverVolume.toDouble())
        put("textOverlays", textArray)
        put("stickerOverlays", stickerArray)
        if (draft != null) {
          put("coverImageUri", draft.coverImageUri)
          put("locationName", draft.locationName)
          put("videoLanguage", draft.videoLanguage)
          put("contentDisclosure", draft.contentDisclosure)
          put("autoCheckCopyright", draft.autoCheckCopyright)
          put("allowVisualSearch", draft.allowVisualSearch)
          put("allowHighQualityUpload", draft.allowHighQualityUpload)
          put("postAsTemplate", draft.postAsTemplate)
          put("ageRestricted", draft.ageRestricted)
        }
      }
      .toString()
  }

  fun decodeEditSpec(rawJson: String, fallbackDurationMs: Long): VideoEditSpec {
    return runCatching {
      val obj = JSONObject(rawJson)
      val textArray = obj.optJSONArray("textOverlays") ?: JSONArray()
      val textOverlays =
        (0 until textArray.length()).mapNotNull { idx ->
          val item = textArray.optJSONObject(idx) ?: return@mapNotNull null
          TextOverlayItem(
            id = item.optString("id"),
            text = item.optString("text"),
            colorArgb = item.optLong("colorArgb", 0xFFFFFFFFL),
            xFraction = item.optDouble("xFraction", 0.5).toFloat(),
            yFraction = item.optDouble("yFraction", 0.5).toFloat(),
            scale = item.optDouble("scale", 1.0).toFloat(),
          )
        }
      val stickerArray = obj.optJSONArray("stickerOverlays") ?: JSONArray()
      val stickerOverlays =
        (0 until stickerArray.length()).mapNotNull { idx ->
          val item = stickerArray.optJSONObject(idx) ?: return@mapNotNull null
          StickerOverlayItem(
            id = item.optString("id"),
            stickerId = item.optString("stickerId"),
            xFraction = item.optDouble("xFraction", 0.5).toFloat(),
            yFraction = item.optDouble("yFraction", 0.35).toFloat(),
            scale = item.optDouble("scale", 1.0).toFloat(),
          )
        }
      VideoEditSpec(
        trimStartMs = obj.optLong("trimStartMs", 0L),
        trimEndMs = obj.optLong("trimEndMs", fallbackDurationMs),
        cropPreset =
          runCatching { VideoCropPreset.valueOf(obj.optString("cropPreset")) }
            .getOrDefault(VideoCropPreset.ORIGINAL),
        rotationDegrees = obj.optInt("rotationDegrees", 0),
        playbackSpeed = obj.optDouble("playbackSpeed", 1.0).toFloat(),
        selectedFilterId = obj.optString("selectedFilterId", "original"),
        visualEffect =
          runCatching { VideoVisualEffect.valueOf(obj.optString("visualEffect")) }
            .getOrDefault(VideoVisualEffect.NONE),
        transitionType =
          runCatching { VideoTransitionType.valueOf(obj.optString("transitionType")) }
            .getOrDefault(VideoTransitionType.NONE),
        musicTrackId = obj.optString("musicTrackId", "none"),
        musicTrackTitle = obj.optString("musicTrackTitle", "No Added Track"),
        originalVolume = obj.optDouble("originalVolume", 1.0).toFloat(),
        addedMusicVolume = obj.optDouble("addedMusicVolume", 0.65).toFloat(),
        voiceoverUri = obj.optString("voiceoverUri", ""),
        voiceoverVolume = obj.optDouble("voiceoverVolume", 0.85).toFloat(),
        textOverlays = textOverlays,
        stickerOverlays = stickerOverlays,
      )
    }.getOrDefault(VideoEditSpec(trimStartMs = 0L, trimEndMs = fallbackDurationMs))
  }

  private fun decodeHashtags(rawJson: String): List<String> =
    runCatching {
      val arr = JSONArray(rawJson)
      (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
    }.getOrDefault(emptyList())
}
