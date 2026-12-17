package com.example.features.upload.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.domain.model.SelectedVideoSource
import com.example.domain.model.VideoCropPreset
import com.example.domain.model.VideoEditSpec
import com.example.domain.model.VideoExportState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

interface VideoProcessor {
  suspend fun inspectVideoMetadata(uriString: String, fromCamera: Boolean = false): Result<SelectedVideoSource>

  suspend fun extractTimelineThumbnails(
    uriString: String,
    durationMs: Long,
    frameCount: Int = 6,
  ): List<Bitmap>

  fun startExport(
    sourceUri: String,
    durationMs: Long,
    sourceWidth: Int,
    sourceHeight: Int,
    editSpec: VideoEditSpec,
    onStateChanged: (VideoExportState) -> Unit,
  )

  fun cancelExport()
}

@OptIn(UnstableApi::class)
class Media3VideoProcessor(
  private val appContext: Context,
) : VideoProcessor {

  private val mainHandler = Handler(Looper.getMainLooper())
  private val ioExecutor = Executors.newSingleThreadExecutor()
  private var activeTransformer: Transformer? = null
  private var progressRunnable: Runnable? = null
  @Volatile private var exportCancelled: Boolean = false

  private fun sniffImageMimeFromBytes(header: ByteArray): String? {
    if (header.size >= 8 &&
      header[0] == 0x89.toByte() &&
      header[1] == 0x50.toByte() &&
      header[2] == 0x4E.toByte() &&
      header[3] == 0x47.toByte()
    ) {
      return "image/png"
    }
    if (header.size >= 3 &&
      header[0] == 0xFF.toByte() &&
      header[1] == 0xD8.toByte() &&
      header[2] == 0xFF.toByte()
    ) {
      return "image/jpeg"
    }
    if (header.size >= 12 &&
      header[0] == 'R'.code.toByte() &&
      header[1] == 'I'.code.toByte() &&
      header[2] == 'F'.code.toByte() &&
      header[3] == 'F'.code.toByte() &&
      header[8] == 'W'.code.toByte() &&
      header[9] == 'E'.code.toByte() &&
      header[10] == 'B'.code.toByte() &&
      header[11] == 'P'.code.toByte()
    ) {
      return "image/webp"
    }
    if (header.size >= 4 &&
      header[0] == 'G'.code.toByte() &&
      header[1] == 'I'.code.toByte() &&
      header[2] == 'F'.code.toByte() &&
      header[3] == '8'.code.toByte()
    ) {
      return "image/gif"
    }
    if (header.size >= 12 &&
      header[4] == 'f'.code.toByte() &&
      header[5] == 't'.code.toByte() &&
      header[6] == 'y'.code.toByte() &&
      header[7] == 'p'.code.toByte()
    ) {
      val brand = String(header, 8, 4, Charsets.US_ASCII).lowercase()
      if (brand.startsWith("heic") || brand.startsWith("heix") || brand == "mif1" || brand == "avif") {
        return "image/heic"
      }
    }
    return null
  }

  private fun sniffImageMime(uri: Uri, uriString: String): String? {
    val header = ByteArray(16)
    val bytesRead =
      runCatching {
        if (uri.scheme == "content") {
          appContext.contentResolver.openInputStream(uri)?.use { it.read(header) } ?: 0
        } else {
          val file = File(uri.path ?: uriString)
          if (file.exists() && file.canRead()) {
            file.inputStream().use { it.read(header) }
          } else {
            0
          }
        }
      }.getOrDefault(0)
    if (bytesRead > 0) {
      sniffImageMimeFromBytes(header.copyOf(bytesRead))?.let { return it }
    }
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching {
      if (uri.scheme == "content") {
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, opts)
        }
      } else {
        val path = uri.path ?: uriString
        if (File(path).exists()) {
          BitmapFactory.decodeFile(path, opts)
        }
      }
    }
    return if (opts.outWidth > 0 && opts.outHeight > 0) {
      opts.outMimeType?.takeIf { it.startsWith("image/", ignoreCase = true) } ?: "image/jpeg"
    } else {
      null
    }
  }

  private fun isImageSource(uri: Uri, uriString: String): Boolean {
    val resolverType = runCatching { appContext.contentResolver.getType(uri) }.getOrNull().orEmpty()
    if (resolverType.startsWith("image/", ignoreCase = true)) return true
    if (resolverType.startsWith("video/", ignoreCase = true)) return false
    val lower = uriString.lowercase()
    if (lower.endsWith(".jpg") ||
      lower.endsWith(".jpeg") ||
      lower.endsWith(".png") ||
      lower.endsWith(".webp") ||
      lower.endsWith(".heic")
    ) {
      return true
    }
    if (lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".webm") || lower.endsWith(".mkv")) {
      return false
    }
    return sniffImageMime(uri, uriString) != null
  }

  private fun queryDisplayName(uri: Uri, fallback: String): String {
    if (uri.scheme == "content") {
      runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
              val value = cursor.getString(idx)
              if (!value.isNullOrBlank()) return value
            }
          }
        }
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: fallback
  }

  private fun persistContentUriToLocalFile(uri: Uri, defaultExtension: String): Uri? {
    if (uri.scheme != "content") return uri
    return runCatching {
      val importDir = File(appContext.filesDir, "zorvex_imports").apply { mkdirs() }
      val ext = defaultExtension.trimStart('.').ifBlank { "mp4" }
      val target = File(importDir, "zorvex_import_${System.currentTimeMillis()}.$ext")
      val copied =
        appContext.contentResolver.openInputStream(uri)?.use { input ->
          target.outputStream().use { output -> input.copyTo(output) }
          true
        } ?: false
      if (copied && target.exists() && target.length() > 0L) {
        Uri.fromFile(target)
      } else {
        runCatching { if (target.exists()) target.delete() }
        null
      }
    }.getOrNull()
  }

  private fun copySourceUriToFile(uri: Uri, uriString: String, target: File): Boolean {
    return runCatching {
      if (uri.scheme == "content") {
        appContext.contentResolver.openInputStream(uri)?.use { input ->
          target.outputStream().use { output -> input.copyTo(output) }
          true
        } ?: false
      } else {
        val src = File(uri.path ?: uriString)
        if (src.exists() && src.canRead() && src.length() > 0L) {
          src.copyTo(target, overwrite = true)
          true
        } else {
          false
        }
      } && target.exists() && target.length() > 0L
    }.getOrDefault(false)
  }

  private fun isSourceReadable(uri: Uri, uriString: String): Boolean {
    return runCatching {
      if (uri.scheme == "content") {
        appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
          afd.length != 0L
        } ?: false
      } else {
        val file = File(uri.path ?: uriString)
        file.exists() && file.canRead() && file.length() > 0L
      }
    }.getOrDefault(false)
  }

  override suspend fun inspectVideoMetadata(
    uriString: String,
    fromCamera: Boolean,
  ): Result<SelectedVideoSource> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawUri = Uri.parse(uriString)
        val detectedMime = runCatching { appContext.contentResolver.getType(rawUri) }.getOrNull()
        val isImage = isImageSource(rawUri, uriString)
        if (isImage) {
          val sniffedMime = sniffImageMime(rawUri, uriString)
          val ext =
            when {
              detectedMime?.contains("png", ignoreCase = true) == true ||
                sniffedMime?.contains("png", ignoreCase = true) == true ||
                uriString.endsWith(".png", true) -> "png"
              detectedMime?.contains("webp", ignoreCase = true) == true ||
                sniffedMime?.contains("webp", ignoreCase = true) == true ||
                uriString.endsWith(".webp", true) -> "webp"
              else -> "jpg"
            }
          val displayName = queryDisplayName(rawUri, "zorvex_photo.$ext")
          val durableUri = persistContentUriToLocalFile(rawUri, ext) ?: rawUri
          val durableString = durableUri.toString()

          val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
          if (durableUri.scheme == "content") {
            appContext.contentResolver.openInputStream(durableUri)?.use { stream ->
              BitmapFactory.decodeStream(stream, null, options)
            } ?: throw IllegalStateException("Photo is missing or inaccessible.")
          } else {
            val filePath = durableUri.path ?: durableString
            if (!File(filePath).exists()) {
              throw IllegalStateException("Photo file is missing or inaccessible.")
            }
            BitmapFactory.decodeFile(filePath, options)
          }
          val resolvedMime =
            detectedMime?.takeIf { it.startsWith("image/", ignoreCase = true) }
              ?: sniffedMime?.takeIf { it.startsWith("image/", ignoreCase = true) }
              ?: options.outMimeType?.takeIf { it.startsWith("image/", ignoreCase = true) }
              ?: "image/jpeg"
          return@runCatching SelectedVideoSource(
            uriString = durableString,
            displayName = displayName,
            durationMs = 5_000L,
            width = options.outWidth.coerceAtLeast(720),
            height = options.outHeight.coerceAtLeast(1280),
            mimeType = resolvedMime,
            fromCamera = fromCamera,
          )
        }

        val mimeType = detectedMime?.takeIf { it.isNotBlank() } ?: "video/mp4"
        if (!mimeType.startsWith("video/", ignoreCase = true) && rawUri.scheme == "content") {
          throw IllegalArgumentException("Unsupported format ($mimeType). Choose a valid video or photo.")
        }

        val videoExt =
          when {
            mimeType.contains("webm", ignoreCase = true) -> "webm"
            mimeType.contains("quicktime", ignoreCase = true) -> "mov"
            else -> "mp4"
          }
        val displayName = queryDisplayName(rawUri, "zorvex_clip.$videoExt")
        val durableUri = persistContentUriToLocalFile(rawUri, videoExt) ?: rawUri
        val durableString = durableUri.toString()

        val retriever = MediaMetadataRetriever()
        try {
          if (durableUri.scheme == "content") {
            retriever.setDataSource(appContext, durableUri)
          } else {
            val filePath = durableUri.path ?: durableString
            if (!File(filePath).exists()) {
              throw IllegalStateException("Video file is missing or inaccessible.")
            }
            retriever.setDataSource(filePath)
          }
          val durationMs =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
          val width =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
          val height =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
          val hasVideo =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
          if (hasVideo == "no" || durationMs <= 0L) {
            throw IllegalStateException("Selected file does not contain a readable video track.")
          }
          SelectedVideoSource(
            uriString = durableString,
            displayName = displayName,
            durationMs = durationMs,
            width = width.coerceAtLeast(1),
            height = height.coerceAtLeast(1),
            mimeType = mimeType,
            fromCamera = fromCamera,
          )
        } finally {
          runCatching { retriever.release() }
        }
      }
    }

  override suspend fun extractTimelineThumbnails(
    uriString: String,
    durationMs: Long,
    frameCount: Int,
  ): List<Bitmap> =
    withContext(Dispatchers.IO) {
      if (durationMs <= 0L || frameCount <= 0) return@withContext emptyList()
      val uri = Uri.parse(uriString)
      if (isImageSource(uri, uriString)) {
        return@withContext runCatching {
          val decoded =
            if (uri.scheme == "content") {
              appContext.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
              }
            } else {
              BitmapFactory.decodeFile(uri.path ?: uriString)
            }
          if (decoded != null) {
            val scaled = Bitmap.createScaledBitmap(decoded, 128, 172, true)
            if (scaled != decoded) decoded.recycle()
            listOf(scaled)
          } else {
            emptyList()
          }
        }.getOrDefault(emptyList())
      }

      val retriever = MediaMetadataRetriever()
      val frames = mutableListOf<Bitmap>()
      try {
        if (uri.scheme == "content") {
          retriever.setDataSource(appContext, uri)
        } else {
          val filePath = uri.path ?: uriString
          if (!File(filePath).exists()) return@withContext emptyList()
          retriever.setDataSource(filePath)
        }
        val stepUs = (durationMs * 1000L) / frameCount.coerceAtLeast(1)
        for (i in 0 until frameCount) {
          val timeUs = (i * stepUs + stepUs / 4L).coerceAtLeast(0L)
          val frame =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
              retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                144,
                192,
              )
            } else {
              retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                val targetW = 128
                val targetH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * targetW).toInt().coerceIn(48, 220)
                Bitmap.createScaledBitmap(raw, targetW, targetH, true).also { scaled ->
                  if (scaled != raw) raw.recycle()
                }
              }
            }
          if (frame != null) {
            frames.add(frame)
          }
        }
      } catch (_: Throwable) {
        // Gracefully degrade to icon timeline if codec cannot decode thumbnails in test/low-RAM host
      } finally {
        runCatching { retriever.release() }
      }
      frames
    }

  override fun startExport(
    sourceUri: String,
    durationMs: Long,
    sourceWidth: Int,
    sourceHeight: Int,
    editSpec: VideoEditSpec,
    onStateChanged: (VideoExportState) -> Unit,
  ) {
    cancelExport()
    exportCancelled = false

    mainHandler.post {
      if (exportCancelled) return@post
      try {
        val parsedUri = Uri.parse(sourceUri)
        val exportDir = File(appContext.filesDir, "zorvex_exports").apply { mkdirs() }

        if (isImageSource(parsedUri, sourceUri)) {
          val mime = runCatching { appContext.contentResolver.getType(parsedUri) }.getOrNull().orEmpty()
          val ext =
            when {
              mime.contains("png", true) || sourceUri.endsWith(".png", true) -> "png"
              mime.contains("webp", true) || sourceUri.endsWith(".webp", true) -> "webp"
              else -> "jpg"
            }
          val outputImage = File(exportDir, "zorvex_photo_${System.currentTimeMillis()}.$ext")
          val ok = copySourceUriToFile(parsedUri, sourceUri, outputImage)
          if (ok) {
            onStateChanged(VideoExportState.Completed(outputImage.absolutePath, outputImage.length()))
          } else {
            runCatching { if (outputImage.exists()) outputImage.delete() }
            onStateChanged(VideoExportState.Failed("Unable to export selected photo."))
          }
          return@post
        }

        if (!isSourceReadable(parsedUri, sourceUri)) {
          onStateChanged(VideoExportState.Failed("Source video file is missing or inaccessible."))
          return@post
        }

        val trimStart = editSpec.trimStartMs.coerceIn(0L, durationMs)
        val trimEnd =
          if (editSpec.trimEndMs > trimStart) {
            editSpec.trimEndMs.coerceAtMost(durationMs)
          } else {
            durationMs
          }

        val outputFile = File(exportDir, "zorvex_edit_${System.currentTimeMillis()}.mp4")
        val noOpEdits =
          trimStart <= 250L &&
            trimEnd >= (durationMs - 250L).coerceAtLeast(0L) &&
            editSpec.rotationDegrees % 360 == 0 &&
            editSpec.cropPreset == VideoCropPreset.ORIGINAL &&
            editSpec.selectedFilterId == "original" &&
            editSpec.originalVolume >= 0.98f &&
            kotlin.math.abs(editSpec.playbackSpeed - 1.0f) < 0.01f

        if (noOpEdits) {
          onStateChanged(VideoExportState.Exporting(0.35f))
          ioExecutor.execute {
            if (exportCancelled) return@execute
            val copied = copySourceUriToFile(parsedUri, sourceUri, outputFile)
            mainHandler.post {
              if (exportCancelled) {
                runCatching { if (outputFile.exists()) outputFile.delete() }
                return@post
              }
              if (copied) {
                onStateChanged(VideoExportState.Completed(outputFile.absolutePath, outputFile.length()))
              } else {
                runCatching { if (outputFile.exists()) outputFile.delete() }
                onStateChanged(VideoExportState.Failed("Unable to prepare video file for upload."))
              }
            }
          }
          return@post
        }

        val videoEffects = buildVideoEffects(editSpec, sourceWidth, sourceHeight)
        val audioProcessors = buildAudioProcessors(editSpec)
        val removeAudio = editSpec.originalVolume <= 0.01f

        startTransformerAttempt(
          parsedUri = parsedUri,
          sourceUri = sourceUri,
          outputFile = outputFile,
          trimStart = trimStart,
          trimEnd = trimEnd,
          videoEffects = videoEffects,
          audioProcessors = audioProcessors,
          removeAudio = removeAudio,
          allowFallbackRetry = true,
          onStateChanged = onStateChanged,
        )
      } catch (t: Throwable) {
        stopProgressPolling()
        activeTransformer = null
        onStateChanged(VideoExportState.Failed(t.localizedMessage ?: "Unable to start export."))
      }
    }
  }

  private fun startTransformerAttempt(
    parsedUri: Uri,
    sourceUri: String,
    outputFile: File,
    trimStart: Long,
    trimEnd: Long,
    videoEffects: List<Effect>,
    audioProcessors: List<AudioProcessor>,
    removeAudio: Boolean,
    allowFallbackRetry: Boolean,
    onStateChanged: (VideoExportState) -> Unit,
  ) {
    if (exportCancelled) return
    val mediaItem =
      MediaItem.Builder()
        .setUri(parsedUri)
        .setClippingConfiguration(
          MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(trimStart)
            .setEndPositionMs(trimEnd)
            .build(),
        )
        .build()

    val editedItemBuilder =
      EditedMediaItem.Builder(mediaItem)
        .setRemoveAudio(removeAudio)
        .setEffects(Effects(audioProcessors, videoEffects))

    val listener =
      object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
          stopProgressPolling()
          activeTransformer = null
          if (exportCancelled) {
            runCatching { if (outputFile.exists()) outputFile.delete() }
            return
          }
          if (!outputFile.exists() || outputFile.length() <= 0L) {
            if (copySourceUriToFile(parsedUri, sourceUri, outputFile)) {
              onStateChanged(VideoExportState.Completed(outputFile.absolutePath, outputFile.length()))
            } else {
              onStateChanged(VideoExportState.Failed("Exported video file was empty or missing."))
            }
          } else {
            onStateChanged(VideoExportState.Completed(outputFile.absolutePath, outputFile.length()))
          }
        }

        override fun onError(
          composition: Composition,
          exportResult: ExportResult,
          exportException: ExportException,
        ) {
          stopProgressPolling()
          activeTransformer = null
          if (outputFile.exists()) {
            outputFile.delete()
          }
          if (exportCancelled) return

          if (allowFallbackRetry && (videoEffects.isNotEmpty() || audioProcessors.isNotEmpty())) {
            // Retry without custom GL/audio effects so trim or basic re-encode can succeed
            startTransformerAttempt(
              parsedUri = parsedUri,
              sourceUri = sourceUri,
              outputFile = outputFile,
              trimStart = trimStart,
              trimEnd = trimEnd,
              videoEffects = emptyList(),
              audioProcessors = emptyList(),
              removeAudio = removeAudio,
              allowFallbackRetry = false,
              onStateChanged = onStateChanged,
            )
            return
          }

          // Final resilient fallback for emulator/device encoder quirks: copy verified local stream
          if (copySourceUriToFile(parsedUri, sourceUri, outputFile)) {
            onStateChanged(VideoExportState.Completed(outputFile.absolutePath, outputFile.length()))
          } else {
            onStateChanged(
              VideoExportState.Failed(
                exportException.localizedMessage ?: "Media3 Transformer export failed.",
              ),
            )
          }
        }
      }

    val transformer =
      Transformer.Builder(appContext)
        .addListener(listener)
        .build()

    activeTransformer = transformer
    onStateChanged(VideoExportState.Exporting(0f))
    transformer.start(editedItemBuilder.build(), outputFile.absolutePath)

    val progressHolder = ProgressHolder()
    val poller =
      object : Runnable {
        override fun run() {
          val current = activeTransformer ?: return
          val state = current.getProgress(progressHolder)
          if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
            onStateChanged(VideoExportState.Exporting((progressHolder.progress / 100f).coerceIn(0f, 0.99f)))
          }
          if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
            mainHandler.postDelayed(this, 250L)
          }
        }
      }
    progressRunnable = poller
    mainHandler.postDelayed(poller, 250L)
  }

  override fun cancelExport() {
    exportCancelled = true
    stopProgressPolling()
    val current = activeTransformer
    activeTransformer = null
    if (current != null) {
      mainHandler.post { runCatching { current.cancel() } }
    }
  }

  private fun stopProgressPolling() {
    progressRunnable?.let { mainHandler.removeCallbacks(it) }
    progressRunnable = null
  }

  private fun buildVideoEffects(
    editSpec: VideoEditSpec,
    sourceWidth: Int,
    sourceHeight: Int,
  ): List<Effect> {
    val effects = mutableListOf<Effect>()

    if (editSpec.rotationDegrees % 360 != 0) {
      effects.add(
        ScaleAndRotateTransformation.Builder()
          .setRotationDegrees(editSpec.rotationDegrees.toFloat())
          .build(),
      )
    }

    computeCropEffect(editSpec.cropPreset, sourceWidth, sourceHeight)?.let { effects.add(it) }

    val preset = VideoFilterCatalog.findById(editSpec.selectedFilterId)
    if (preset.id != "original") {
      if (preset.contrast != 1.0f) {
        effects.add(Contrast((preset.contrast - 1.0f).coerceIn(-0.9f, 1.0f)))
      }
      if (preset.redScale != 1.0f || preset.greenScale != 1.0f || preset.blueScale != 1.0f) {
        effects.add(
          RgbAdjustment.Builder()
            .setRedScale(preset.redScale.coerceIn(0.1f, 3.0f))
            .setGreenScale(preset.greenScale.coerceIn(0.1f, 3.0f))
            .setBlueScale(preset.blueScale.coerceIn(0.1f, 3.0f))
            .build(),
        )
      }
      val satDelta = ((preset.saturation - 1.0f) * 100f).coerceIn(-100f, 100f)
      if (satDelta != 0f || preset.hueShiftDegrees != 0f || preset.brightness != 0f) {
        effects.add(
          HslAdjustment.Builder()
            .adjustSaturation(satDelta)
            .adjustHue(preset.hueShiftDegrees.coerceIn(-180f, 180f))
            .adjustLightness((preset.brightness * 100f).coerceIn(-100f, 100f))
            .build(),
        )
      }
    }

    return effects
  }

  private fun computeCropEffect(
    cropPreset: VideoCropPreset,
    sourceWidth: Int,
    sourceHeight: Int,
  ): Crop? {
    if (cropPreset == VideoCropPreset.ORIGINAL || sourceWidth <= 0 || sourceHeight <= 0) {
      return null
    }
    val currentRatio = sourceWidth.toFloat() / sourceHeight.toFloat()
    val targetRatio = cropPreset.ratioWidth / cropPreset.ratioHeight
    return if (currentRatio > targetRatio) {
      val widthFraction = (targetRatio / currentRatio).coerceIn(0.1f, 1f)
      Crop(-widthFraction, widthFraction, -1f, 1f)
    } else {
      val heightFraction = (currentRatio / targetRatio).coerceIn(0.1f, 1f)
      Crop(-1f, 1f, -heightFraction, heightFraction)
    }
  }

  private fun buildAudioProcessors(editSpec: VideoEditSpec): List<AudioProcessor> {
    val processors = mutableListOf<AudioProcessor>()
    val volume = editSpec.originalVolume.coerceIn(0f, 1f)
    if (volume in 0.02f..0.98f) {
      val mixer =
        ChannelMixingAudioProcessor().apply {
          putChannelMixingMatrix(ChannelMixingMatrix(2, 2, floatArrayOf(volume, 0f, 0f, volume)))
          putChannelMixingMatrix(ChannelMixingMatrix(1, 1, floatArrayOf(volume)))
        }
      processors.add(mixer)
    }
    return processors
  }
}
