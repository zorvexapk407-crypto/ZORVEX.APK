package com.example.core.validation

import com.example.domain.model.HashtagStatItem
import com.example.domain.model.VideoPostRecord
import java.util.Locale

object HashtagAnalytics {

  private data class SeedStats(val videos: Long, val creators: Long)

  private val seededTags: Map<String, SeedStats> =
    linkedMapOf(
      "zorvex" to SeedStats(142_800L, 38_400L),
      "fyp" to SeedStats(980_400L, 210_900L),
      "viral" to SeedStats(645_200L, 149_000L),
      "trending" to SeedStats(512_000L, 118_500L),
      "beyondsocial" to SeedStats(88_300L, 24_600L),
      "roxana" to SeedStats(104_500L, 31_200L),
      "motion" to SeedStats(264_100L, 74_300L),
      "cyberaudio" to SeedStats(96_400L, 29_100L),
      "nightmotion" to SeedStats(72_800L, 19_400L),
      "liquidchrome" to SeedStats(54_900L, 14_700L),
      "ai" to SeedStats(430_600L, 95_200L),
      "cinema" to SeedStats(310_200L, 84_600L),
      "photography" to SeedStats(389_000L, 102_300L),
      "pakistan" to SeedStats(294_500L, 87_900L),
      "music" to SeedStats(740_000L, 188_400L),
      "gaming" to SeedStats(528_900L, 134_700L),
    )

  fun computeStats(posts: List<VideoPostRecord>): List<HashtagStatItem> {
    val videoCounts = mutableMapOf<String, Long>()
    val creatorSets = mutableMapOf<String, MutableSet<String>>()

    posts.forEach { post ->
      val creatorKey = post.ownerUid.ifBlank { post.creatorUsername }
      post.hashtags.forEach { rawTag ->
        val normalized = rawTag.trim().removePrefix("#").lowercase(Locale.US)
        if (normalized.isNotBlank()) {
          videoCounts[normalized] = (videoCounts[normalized] ?: 0L) + 1L
          if (creatorKey.isNotBlank()) {
            creatorSets.getOrPut(normalized) { mutableSetOf() }.add(creatorKey)
          }
        }
      }
    }

    val allTags = (seededTags.keys + videoCounts.keys).distinct()
    return allTags
      .map { tag ->
        val seed = seededTags[tag]
        val liveVideos = videoCounts[tag] ?: 0L
        val liveCreators = creatorSets[tag]?.size?.toLong() ?: 0L
        HashtagStatItem(
          tag = tag,
          videoCount = (seed?.videos ?: 0L) + liveVideos,
          creatorCount = (seed?.creators ?: 0L) + liveCreators,
        )
      }
      .sortedByDescending { it.videoCount }
  }

  fun lookupTag(tag: String, stats: List<HashtagStatItem>): HashtagStatItem {
    val clean = tag.trim().removePrefix("#").lowercase(Locale.US)
    return stats.firstOrNull { it.tag.equals(clean, ignoreCase = true) }
      ?: seededTags[clean]?.let { HashtagStatItem(clean, it.videos, it.creators) }
      ?: HashtagStatItem(clean, videoCount = 1L, creatorCount = 1L)
  }

  fun formatCompactCount(count: Long): String {
    return when {
      count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
      count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
      else -> count.toString()
    }
  }
}
