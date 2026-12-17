package com.example.core.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File

data class RecordedVoiceClip(
  val uriString: String,
  val durationMs: Long,
  val displayName: String,
)

/**
 * Lightweight, lifecycle-safe MediaRecorder + MediaPlayer helper for ZORVEX voice notes,
 * video voiceovers, and voice comments. Gracefully degrades if device hardware lacks an audio input.
 */
class VoiceAudioRecorder(
  private val appContext: Context,
) {
  private var recorder: MediaRecorder? = null
  private var recordingFile: File? = null
  private var startedAtMs: Long = 0L

  fun startRecording(subdir: String = "zorvex_voice"): Result<Unit> =
    runCatching {
      stopAndDiscard()
      val dir = File(appContext.filesDir, subdir).apply { mkdirs() }
      val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
      val rec =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          MediaRecorder(appContext)
        } else {
          @Suppress("DEPRECATION")
          MediaRecorder()
        }
      rec.apply {
        setAudioSource(MediaRecorder.AudioSource.MIC)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        setAudioEncodingBitRate(96_000)
        setAudioSamplingRate(44_100)
        setOutputFile(file.absolutePath)
        prepare()
        start()
      }
      recorder = rec
      recordingFile = file
      startedAtMs = System.currentTimeMillis()
    }.onFailure {
      runCatching { recorder?.release() }
      recorder = null
      recordingFile?.delete()
      recordingFile = null
    }

  fun stopRecording(): Result<RecordedVoiceClip> {
    var capturedFile: File? = null
    return runCatching {
      val rec = checkNotNull(recorder) { "No active audio recording." }
      val file = checkNotNull(recordingFile) { "Missing voice recording output file." }
      capturedFile = file
      recorder = null
      recordingFile = null
      runCatching { rec.stop() }
      runCatching { rec.release() }
      val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(500L)
      check(file.exists() && file.length() > 0L) { "Recorded voice clip was empty." }
      RecordedVoiceClip(
        uriString = Uri.fromFile(file).toString(),
        durationMs = elapsedMs,
        displayName = file.name,
      )
    }.onFailure {
      runCatching { capturedFile?.delete() }
    }
  }

  fun stopAndDiscard() {
    val rec = recorder
    recorder = null
    val file = recordingFile
    recordingFile = null
    if (rec != null) {
      runCatching { rec.stop() }
      runCatching { rec.release() }
    }
    file?.delete()
  }
}

class VoiceAudioPlayer(
  private val appContext: Context,
) {
  private var player: MediaPlayer? = null
  var activeUri: String? = null
    private set

  fun togglePlay(
    uriString: String,
    volume: Float = 1f,
    onStateChanged: (playingUri: String?) -> Unit,
  ) {
    if (activeUri == uriString && player?.isPlaying == true) {
      stop()
      onStateChanged(null)
      return
    }
    stop()
    try {
      val mp =
        MediaPlayer().apply {
          setDataSource(appContext, Uri.parse(uriString))
          setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
          setOnCompletionListener {
            stop()
            onStateChanged(null)
          }
          prepare()
          start()
        }
      player = mp
      activeUri = uriString
      onStateChanged(uriString)
    } catch (_: Throwable) {
      stop()
      onStateChanged(null)
    }
  }

  fun stop() {
    runCatching { player?.stop() }
    runCatching { player?.release() }
    player = null
    activeUri = null
  }
}
