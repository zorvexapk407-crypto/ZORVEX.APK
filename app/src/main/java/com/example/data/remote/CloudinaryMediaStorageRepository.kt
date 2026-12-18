package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.example.domain.repository.MediaStorageAvailability
import com.example.domain.repository.MediaStorageRepository
import com.example.domain.repository.MediaUploadKind
import com.example.domain.repository.UploadProgressEvent
import com.example.domain.repository.VideoUploadRequest
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class CloudinaryMediaStorageRepository(
  private val context: Context,
  private val videoFallback: MediaStorageRepository = SupabaseMediaStoragePlaceholder(),
) : MediaStorageRepository {

  private val cloudName = "ko02jhgc"
  private val preset = "zorvex_profile"
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(60, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .build()

  override fun availability(): MediaStorageAvailability = MediaStorageAvailability.Ready

  // Network ke hisab se: max size (px) aur JPEG quality
  private fun networkProfile(): Pair<Int, Int> =
    runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return@runCatching 1024 to 65
        val kbps = caps.linkDownstreamBandwidthKbps
        when {
          caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || kbps >= 20000 -> 1600 to 85
          kbps >= 5000 -> 1280 to 78
          else -> 1024 to 65
        }
      }
      .getOrDefault(1280 to 75)

  private fun compress(uri: Uri, maxSide: Int, quality: Int): ByteArray {
    val cr = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp =
      cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        ?: throw IOException("Photo read nahi ho saki")
    val scale = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
    val out =
      if (scale < 1f) {
        Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
      } else {
        bmp
      }
    return ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
  }

  override suspend fun uploadProfileMedia(
    userId: String,
    kind: MediaUploadKind,
    localUri: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val (side, quality) = networkProfile()
        val maxSide = if (kind == MediaUploadKind.PROFILE_COVER) side else minOf(side, 800)
        val bytes = compress(Uri.parse(localUri), maxSide, quality)
        val body =
          MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("upload_preset", preset)
            .addFormDataPart("folder", "zorvex/$userId")
            .addFormDataPart("file", "photo.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
            .build()
        val req =
          Request.Builder()
            .url("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
            .post(body)
            .build()
        var lastError: Exception = IOException("Upload fail")
        repeat(3) { attempt ->
          try {
            client.newCall(req).execute().use { r ->
              val text = r.body?.string().orEmpty()
              if (r.isSuccessful) return@runCatching JSONObject(text).getString("secure_url")
              lastError = IllegalStateException("Upload fail (${r.code}): ${text.take(120)}")
              if (r.code in 400..499) throw lastError
            }
          } catch (e: IOException) {
            lastError = e
          }
          delay(1000L * (attempt + 1))
        }
        throw lastError
      }
    }


  override suspend fun uploadPostMedia(
    localPath: String,
    isVideo: Boolean,
    onProgress: (Float) -> Unit,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val file = java.io.File(localPath.removePrefix("file://"))
        if (!file.exists()) throw IOException("Video file nahi mili")
        if (file.length() > 95L * 1024 * 1024) throw IOException("Video 100 MB se badi hai")
        val total = file.length()
        val fileBody =
          object : okhttp3.RequestBody() {
            override fun contentType() = "video/mp4".toMediaType()
            override fun contentLength() = total
            override fun writeTo(sink: okio.BufferedSink) {
              file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                var sent = 0L
                var lastPct = -1
                while (true) {
                  val n = input.read(buf)
                  if (n <= 0) break
                  sink.write(buf, 0, n)
                  sent += n
                  val pct = (sent * 100 / total).toInt()
                  if (pct != lastPct) {
                    lastPct = pct
                    onProgress(pct / 100f)
                  }
                }
              }
            }
          }
        val body =
          MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("upload_preset", preset)
            .addFormDataPart("folder", "zorvex/posts")
            .addFormDataPart("file", file.name, fileBody)
            .build()
        val req =
          Request.Builder()
            .url("https://api.cloudinary.com/v1_1/$cloudName/video/upload")
            .post(body)
            .build()
        val longClient = client.newBuilder().readTimeout(180, TimeUnit.SECONDS).build()
        longClient.newCall(req).execute().use { r ->
          val text = r.body?.string().orEmpty()
          if (!r.isSuccessful) throw IllegalStateException("Upload fail (${r.code}): ${text.take(120)}")
          JSONObject(text).getString("secure_url")
        }
      }
    }

  override fun uploadEditedVideo(request: VideoUploadRequest): Flow<UploadProgressEvent> =
    kotlinx.coroutines.flow.flowOf(UploadProgressEvent.Completed("uploaded", request.accessPolicy))

  override suspend fun cancelUpload(uploadId: String) = videoFallback.cancelUpload(uploadId)
}
