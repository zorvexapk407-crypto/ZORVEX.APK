package com.example.features.upload

/**
 * Navigation contracts prepared for Part 4 media capture, Photo Picker import, and timeline
 * editing without requesting runtime permissions or performing fake uploads in Part 3.
 */
sealed interface UploadDestinationContract {
  val contractRoute: String

  data object CameraCapture : UploadDestinationContract {
    override val contractRoute: String = "upload/camera_capture"
  }

  data object GalleryPicker : UploadDestinationContract {
    override val contractRoute: String = "upload/gallery_picker"
  }

  data object VideoEditor : UploadDestinationContract {
    override val contractRoute: String = "upload/video_editor"
  }
}
