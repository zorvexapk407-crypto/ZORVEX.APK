package com.example.features.upload.editor

import androidx.compose.ui.graphics.ColorMatrix

data class ZorvexFilterPreset(
  val id: String,
  val name: String,
  val family: String,
  val contrast: Float = 1.0f,
  val brightness: Float = 0.0f,
  val saturation: Float = 1.0f,
  val redScale: Float = 1.0f,
  val greenScale: Float = 1.0f,
  val blueScale: Float = 1.0f,
  val hueShiftDegrees: Float = 0f,
) {
  /**
   * Builds a live 4x5 Compose ColorMatrix so every filter renders a real, visible preview effect
   * synchronized with the Media3 OpenGL export pipeline.
   */
  fun toComposeColorMatrix(): ColorMatrix {
    val satMatrix = ColorMatrix().apply { setToSaturation(saturation) }
    val c = contrast
    val b = brightness * 255f
    val translate = (1f - c) * 127.5f + b
    val toneValues =
      floatArrayOf(
        c * redScale, 0f, 0f, 0f, translate,
        0f, c * greenScale, 0f, 0f, translate,
        0f, 0f, c * blueScale, 0f, translate,
        0f, 0f, 0f, 1f, 0f,
      )
    val toneMatrix = ColorMatrix(toneValues)
    satMatrix.timesAssign(toneMatrix)
    if (hueShiftDegrees != 0f) {
      satMatrix.timesAssign(ColorMatrix().apply { setToRotateRed(hueShiftDegrees * 0.25f) })
    }
    return satMatrix
  }
}

/**
 * 44 distinct ZORVEX filter presets across Neutral, Cyber, Cinema, Vivid, Mono,
 * Warm, Cool, and Studio families. Every preset produces a real visible matrix/Media3 effect.
 */
object VideoFilterCatalog {

  val presets: List<ZorvexFilterPreset> =
    listOf(
      ZorvexFilterPreset("original", "Original", "Neutral"),
      // Cyber & Futuristic Family
      ZorvexFilterPreset("cyber_cyan", "Cyber Cyan", "Cyber", contrast = 1.15f, saturation = 1.25f, redScale = 0.86f, greenScale = 1.06f, blueScale = 1.22f),
      ZorvexFilterPreset("neon_violet", "Neon Violet", "Cyber", contrast = 1.18f, saturation = 1.32f, redScale = 1.12f, greenScale = 0.88f, blueScale = 1.24f),
      ZorvexFilterPreset("crimson_night", "Crimson Night", "Cyber", contrast = 1.24f, brightness = -0.04f, saturation = 1.20f, redScale = 1.26f, greenScale = 0.84f, blueScale = 0.94f),
      ZorvexFilterPreset("obsidian_edge", "Obsidian", "Cyber", contrast = 1.32f, brightness = -0.08f, saturation = 0.85f, redScale = 0.95f, greenScale = 0.98f, blueScale = 1.08f),
      ZorvexFilterPreset("prism_hologram", "Prism Holo", "Cyber", contrast = 1.12f, saturation = 1.45f, redScale = 1.05f, greenScale = 1.08f, blueScale = 1.18f, hueShiftDegrees = 18f),
      ZorvexFilterPreset("ice_chrome", "Ice Chrome", "Cyber", contrast = 1.16f, brightness = 0.05f, saturation = 0.72f, redScale = 0.92f, greenScale = 1.04f, blueScale = 1.18f),
      ZorvexFilterPreset("plasma_burn", "Plasma", "Cyber", contrast = 1.28f, saturation = 1.38f, redScale = 1.22f, greenScale = 0.94f, blueScale = 1.12f),
      ZorvexFilterPreset("hyper_magenta", "Hyper Pink", "Cyber", contrast = 1.18f, saturation = 1.36f, redScale = 1.24f, greenScale = 0.82f, blueScale = 1.18f, hueShiftDegrees = 10f),
      ZorvexFilterPreset("electric_indigo", "Indigo Volt", "Cyber", contrast = 1.20f, brightness = -0.03f, saturation = 1.26f, redScale = 0.92f, greenScale = 0.88f, blueScale = 1.30f),
      // Cinema & Film Classic Family
      ZorvexFilterPreset("analog_35mm", "35mm Film", "Cinema", contrast = 1.12f, brightness = 0.02f, saturation = 0.90f, redScale = 1.08f, greenScale = 1.02f, blueScale = 0.90f),
      ZorvexFilterPreset("golden_hour", "Golden Hour", "Cinema", contrast = 1.08f, brightness = 0.06f, saturation = 1.22f, redScale = 1.16f, greenScale = 1.06f, blueScale = 0.82f),
      ZorvexFilterPreset("velvet_matte", "Velvet Matte", "Cinema", contrast = 0.90f, brightness = 0.07f, saturation = 0.82f, redScale = 1.04f, greenScale = 0.98f, blueScale = 1.02f),
      ZorvexFilterPreset("teal_orange", "Teal & Amber", "Cinema", contrast = 1.18f, saturation = 1.18f, redScale = 1.14f, greenScale = 1.02f, blueScale = 1.12f, hueShiftDegrees = -14f),
      ZorvexFilterPreset("midnight_blue", "Midnight", "Cinema", contrast = 1.20f, brightness = -0.06f, saturation = 0.92f, redScale = 0.84f, greenScale = 0.94f, blueScale = 1.20f),
      ZorvexFilterPreset("vintage_sepia", "Sepia Classic", "Cinema", contrast = 1.05f, saturation = 0.35f, redScale = 1.18f, greenScale = 1.02f, blueScale = 0.78f),
      ZorvexFilterPreset("fade_polaroid", "Polaroid Fade", "Cinema", contrast = 0.94f, brightness = 0.08f, saturation = 0.88f, redScale = 1.06f, greenScale = 1.04f, blueScale = 0.94f),
      ZorvexFilterPreset("kodak_portra", "Portra Soft", "Cinema", contrast = 1.04f, brightness = 0.04f, saturation = 1.06f, redScale = 1.10f, greenScale = 1.03f, blueScale = 0.94f),
      ZorvexFilterPreset("tokyo_neon", "Tokyo Drift", "Cinema", contrast = 1.22f, brightness = -0.03f, saturation = 1.28f, redScale = 1.04f, greenScale = 0.94f, blueScale = 1.22f, hueShiftDegrees = -8f),
      ZorvexFilterPreset("paris_pastel", "Paris Fade", "Cinema", contrast = 0.96f, brightness = 0.09f, saturation = 0.92f, redScale = 1.08f, greenScale = 1.02f, blueScale = 1.04f),
      // Vivid & Editorial Family
      ZorvexFilterPreset("vivid_pop", "Vivid Pop", "Vivid", contrast = 1.22f, saturation = 1.42f),
      ZorvexFilterPreset("emerald_matrix", "Emerald", "Vivid", contrast = 1.18f, saturation = 1.15f, redScale = 0.82f, greenScale = 1.22f, blueScale = 0.92f),
      ZorvexFilterPreset("solar_flare", "Solar Flare", "Vivid", contrast = 1.14f, brightness = 0.08f, saturation = 1.30f, redScale = 1.22f, greenScale = 1.08f, blueScale = 0.86f),
      ZorvexFilterPreset("quartz_light", "Quartz Air", "Vivid", contrast = 1.04f, brightness = 0.12f, saturation = 0.95f, redScale = 1.02f, greenScale = 1.04f, blueScale = 1.08f),
      ZorvexFilterPreset("cobalt_studio", "Cobalt", "Vivid", contrast = 1.16f, saturation = 1.24f, redScale = 0.86f, greenScale = 0.98f, blueScale = 1.28f),
      ZorvexFilterPreset("tropical_punch", "Tropic Punch", "Vivid", contrast = 1.16f, brightness = 0.05f, saturation = 1.46f, redScale = 1.14f, greenScale = 1.10f, blueScale = 0.92f),
      ZorvexFilterPreset("mango_burst", "Mango Glow", "Vivid", contrast = 1.12f, brightness = 0.06f, saturation = 1.35f, redScale = 1.22f, greenScale = 1.08f, blueScale = 0.80f),
      ZorvexFilterPreset("electric_mint", "Mint Rush", "Vivid", contrast = 1.12f, brightness = 0.04f, saturation = 1.22f, redScale = 0.84f, greenScale = 1.20f, blueScale = 1.12f),
      // Warm & Portrait Family
      ZorvexFilterPreset("honey_skin", "Honey Skin", "Warm", contrast = 1.04f, brightness = 0.06f, saturation = 1.08f, redScale = 1.12f, greenScale = 1.04f, blueScale = 0.90f),
      ZorvexFilterPreset("desert_amber", "Desert Dusk", "Warm", contrast = 1.14f, brightness = 0.02f, saturation = 1.18f, redScale = 1.22f, greenScale = 1.00f, blueScale = 0.82f),
      ZorvexFilterPreset("peach_velvet", "Peach Cream", "Warm", contrast = 0.98f, brightness = 0.08f, saturation = 1.06f, redScale = 1.14f, greenScale = 1.02f, blueScale = 0.94f),
      ZorvexFilterPreset("autumn_spice", "Autumn Rust", "Warm", contrast = 1.18f, brightness = -0.02f, saturation = 1.14f, redScale = 1.24f, greenScale = 0.96f, blueScale = 0.78f),
      ZorvexFilterPreset("rose_champagne", "Rosé Gold", "Warm", contrast = 1.06f, brightness = 0.06f, saturation = 1.10f, redScale = 1.16f, greenScale = 0.98f, blueScale = 1.02f),
      // Cool & Atmospheric Family
      ZorvexFilterPreset("nordic_frost", "Nordic Frost", "Cool", contrast = 1.08f, brightness = 0.05f, saturation = 0.82f, redScale = 0.88f, greenScale = 1.02f, blueScale = 1.18f),
      ZorvexFilterPreset("ocean_mist", "Ocean Mist", "Cool", contrast = 1.06f, brightness = 0.03f, saturation = 1.08f, redScale = 0.84f, greenScale = 1.08f, blueScale = 1.20f),
      ZorvexFilterPreset("arctic_glass", "Arctic Glass", "Cool", contrast = 1.14f, brightness = 0.06f, saturation = 0.76f, redScale = 0.86f, greenScale = 1.04f, blueScale = 1.24f),
      ZorvexFilterPreset("glacier_blue", "Glacier Blue", "Cool", contrast = 1.18f, brightness = 0.0f, saturation = 1.04f, redScale = 0.80f, greenScale = 0.98f, blueScale = 1.26f),
      // Studio & Editorial Clarity
      ZorvexFilterPreset("studio_clean", "Studio Clean", "Studio", contrast = 1.10f, brightness = 0.05f, saturation = 1.04f, redScale = 1.02f, greenScale = 1.02f, blueScale = 1.02f),
      ZorvexFilterPreset("hdr_crisp", "HDR Crisp", "Studio", contrast = 1.30f, brightness = 0.01f, saturation = 1.18f),
      ZorvexFilterPreset("soft_halo", "Soft Halo", "Studio", contrast = 0.92f, brightness = 0.10f, saturation = 0.96f),
      // Monochrome & Noir Family
      ZorvexFilterPreset("noir_silver", "Noir Silver", "Mono", contrast = 1.34f, brightness = -0.04f, saturation = 0.0f),
      ZorvexFilterPreset("soft_mono", "Soft Mono", "Mono", contrast = 0.96f, brightness = 0.06f, saturation = 0.0f),
      ZorvexFilterPreset("graphite_crisp", "Graphite", "Mono", contrast = 1.22f, brightness = 0.0f, saturation = 0.0f, redScale = 0.96f, greenScale = 0.98f, blueScale = 1.04f),
      ZorvexFilterPreset("infrared_chrome", "Infrared", "Mono", contrast = 1.28f, saturation = 0.25f, redScale = 1.24f, greenScale = 0.86f, blueScale = 0.90f),
    )

  fun findById(id: String): ZorvexFilterPreset =
    presets.firstOrNull { it.id == id } ?: presets.first()
}
