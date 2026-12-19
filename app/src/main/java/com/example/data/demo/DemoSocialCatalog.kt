package com.example.data.demo

import com.example.domain.model.VideoPostRecord
import java.util.Locale

/**
 * Clearly labeled local preview/demo catalog used solely while backend video, search, and
 * messaging pipelines are prepared for subsequent ZORVEX stages.
 */
enum class DemoPaletteTone {
  CYAN_VIOLET,
  VIOLET_CRIMSON,
  CRIMSON_CYAN,
}

data class DemoFeedPost(
  val id: String,
  val creatorDisplayName: String,
  val creatorUsername: String,
  val creatorInitialsHint: String,
  val caption: String,
  val hashtags: List<String>,
  val soundTitle: String,
  val soundArtist: String,
  val durationLabel: String,
  val category: String,
  val likeCount: Int,
  val commentCount: Int,
  val shareCount: Int,
  val repostCount: Int,
  val saveCount: Int,
  val isLiked: Boolean = false,
  val activeReaction: com.example.domain.model.VideoReactionKind? = null,
  val reactionCounts: Map<String, Int> = emptyMap(),
  val isReposted: Boolean = false,
  val isSaved: Boolean = false,
  val isFollowingCreator: Boolean = false,
  val isFromFollowingStream: Boolean = false,
  val isFollowerOfViewer: Boolean = false,
  val creatorFollowersCount: Long = 0L,
  val paletteTone: DemoPaletteTone = DemoPaletteTone.CYAN_VIOLET,
  val previewBadge: String = "DEMO PREVIEW",
  val ownerUid: String = "",
  val title: String = "",
  val videoUri: String = "",
  val coverImageUrl: String = "",
  val audience: String = "public",
  val allowComments: Boolean = true,
  val aiGenerated: Boolean = false,
  val creatorVerified: Boolean = false,
  val creatorLevel: Int = 1,
  val mediaType: String = "video",
  val locationName: String = "",
  val viewCount: Long = 0L,
) {
  val isFirestoreBacked: Boolean
    get() = ownerUid.isNotBlank()
}

fun VideoPostRecord.toDemoFeedPost(
  isLiked: Boolean = false,
  activeReaction: com.example.domain.model.VideoReactionKind? = null,
  isSaved: Boolean = false,
  isFollowingCreator: Boolean = false,
  isFollowerOfViewer: Boolean = false,
  creatorFollowersCount: Long = 0L,
  creatorVerified: Boolean = false,
  creatorLevel: Int = 1,
): DemoFeedPost {
  val totalSec = (durationMs / 1000L).coerceAtLeast(1L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  val durLabel = String.format(Locale.US, "%d:%02d", mins, secs)
  val normalizedTags =
    hashtags.map { tag ->
      val clean = tag.trim()
      if (clean.startsWith("#")) clean else "#$clean"
    }
  val initials =
    creatorDisplayName
      .trim()
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercaseChar().toString() }
      .ifBlank { creatorUsername.take(2).uppercase(Locale.US).ifBlank { "ZX" } }

  return DemoFeedPost(
    id = postId,
    creatorDisplayName = creatorDisplayName.ifBlank { creatorUsername },
    creatorUsername = creatorUsername,
    creatorInitialsHint = initials,
    caption = caption.ifBlank { title.ifBlank { "New ZORVEX Studio clip" } },
    hashtags = normalizedTags,
    soundTitle = soundTitle.ifBlank { "Original Sound" },
    soundArtist = "@$creatorUsername",
    durationLabel = durLabel,
    category = normalizedTags.firstOrNull()?.removePrefix("#") ?: "Motion",
    likeCount = likeCount.toInt(),
    commentCount = commentCount.toInt(),
    shareCount = shareCount.toInt(),
    repostCount = 0,
    saveCount = saveCount.toInt(),
    isLiked = isLiked,
    activeReaction = activeReaction ?: if (isLiked) com.example.domain.model.VideoReactionKind.LIKE else null,
    reactionCounts = reactionCounts.mapValues { it.value.toInt() },
    isReposted = false,
    isSaved = isSaved,
    isFollowingCreator = isFollowingCreator,
    isFromFollowingStream = isFollowingCreator,
    isFollowerOfViewer = isFollowerOfViewer,
    creatorFollowersCount = creatorFollowersCount,
    paletteTone = DemoPaletteTone.CYAN_VIOLET,
    previewBadge = if (aiGenerated) "AI • LIVE POST" else if (mediaType == "photo") "PHOTO • LIVE" else "ZORVEX LIVE",
    ownerUid = ownerUid,
    title = title,
    videoUri = videoUri,
    coverImageUrl = coverImageUrl,
    audience = audience,
    allowComments = allowComments,
    aiGenerated = aiGenerated,
    creatorVerified = creatorVerified,
    creatorLevel = creatorLevel,
    mediaType = mediaType.ifBlank { "video" },
    locationName = locationName,
    viewCount = viewCount,
  )
}

data class DemoCreator(
  val id: String,
  val displayName: String,
  val username: String,
  val specialty: String,
  val category: String,
  val previewLabel: String = "DEMO CREATOR",
  val isFollowing: Boolean = false,
  val uid: String = "",
  val profileImageUrl: String = "",
  val verified: Boolean = false,
  val followersCount: Long = 0L,
  val likesCount: Long = 0L,
)

data class DemoHashtag(
  val tag: String,
  val category: String,
  val previewSummary: String,
)

data class DemoTopic(
  val title: String,
  val subtitle: String,
  val category: String,
)

data class DemoConversation(
  val id: String,
  val senderName: String,
  val senderUsername: String,
  val lastMessage: String,
  val timestamp: String,
  val unreadCount: Int,
  val peerUid: String = "",
  val isFirestoreBacked: Boolean = false,
  val isGroup: Boolean = false,
  val groupName: String = "",
  val adminUid: String = "",
  val participantUids: List<String> = emptyList(),
  val participantNames: List<String> = emptyList(),
  val participantUsernames: List<String> = emptyList(),
)

object DemoSocialCatalog {

  val categories: List<String> =
    listOf("All", "Motion", "Cyber Audio", "Design", "Gaming", "Street Tech")

  val initialFeedPosts: List<DemoFeedPost> =
    listOf(
      DemoFeedPost(
        id = "demo_post_1",
        creatorDisplayName = "Kairo Vance",
        creatorUsername = "kairovance",
        creatorInitialsHint = "KV",
        caption = "Liquid chrome light trails captured at 120fps across downtown glass towers.",
        hashtags = listOf("#LiquidChrome", "#NightMotion", "#ZorvexStudio"),
        soundTitle = "Original Audio • Obsidian Pulse",
        soundArtist = "@kairovance",
        durationLabel = "0:24",
        category = "Motion",
        likeCount = 1280,
        commentCount = 94,
        shareCount = 41,
        repostCount = 29,
        saveCount = 312,
        isFromFollowingStream = false,
        isFollowerOfViewer = true,
        creatorFollowersCount = 14_800L,
        paletteTone = DemoPaletteTone.CYAN_VIOLET,
      ),
      DemoFeedPost(
        id = "demo_post_2",
        creatorDisplayName = "Lyra Solis",
        creatorUsername = "lyrasolis",
        creatorInitialsHint = "LS",
        caption = "Modular synth breakdown: layering sub-bass harmonics with shimmering spatial delays.",
        hashtags = listOf("#CyberAudio", "#SynthCraft", "#SoundDesign"),
        soundTitle = "Neon Horizon (Live Stem)",
        soundArtist = "Lyra Solis",
        durationLabel = "0:38",
        category = "Cyber Audio",
        likeCount = 2490,
        commentCount = 183,
        shareCount = 112,
        repostCount = 67,
        saveCount = 640,
        isFromFollowingStream = true,
        isFollowingCreator = true,
        isFollowerOfViewer = true,
        creatorFollowersCount = 28_400L,
        paletteTone = DemoPaletteTone.VIOLET_CRIMSON,
      ),
      DemoFeedPost(
        id = "demo_post_3",
        creatorDisplayName = "Soren Kade",
        creatorUsername = "sorenkade",
        creatorInitialsHint = "SK",
        caption = "Micro-transition timing tips for crisp 3D HUD interfaces on handheld displays.",
        hashtags = listOf("#MotionUI", "#DigitalClassic", "#DesignSystems"),
        soundTitle = "Refraction Loop 09",
        soundArtist = "Soren Kade",
        durationLabel = "0:19",
        category = "Design",
        likeCount = 940,
        commentCount = 52,
        shareCount = 27,
        repostCount = 18,
        saveCount = 205,
        isFromFollowingStream = false,
        creatorFollowersCount = 9_200L,
        paletteTone = DemoPaletteTone.CRIMSON_CYAN,
      ),
      DemoFeedPost(
        id = "demo_post_4",
        creatorDisplayName = "Mina Takahashi",
        creatorUsername = "minatech",
        creatorInitialsHint = "MT",
        caption = "Handheld console shader benchmark — zero frame drops under atmospheric lighting.",
        hashtags = listOf("#StreetTech", "#GamingRig", "#FramePace"),
        soundTitle = "Overclocked Telemetry",
        soundArtist = "@minatech",
        durationLabel = "0:45",
        category = "Gaming",
        likeCount = 3150,
        commentCount = 214,
        shareCount = 148,
        repostCount = 91,
        saveCount = 890,
        isFromFollowingStream = true,
        isFollowingCreator = true,
        creatorFollowersCount = 34_600L,
        paletteTone = DemoPaletteTone.CYAN_VIOLET,
      ),
    )

  val trendingHashtags: List<DemoHashtag> =
    listOf(
      DemoHashtag("#LiquidChrome", "Design", "Specular shaders & architectural loops"),
      DemoHashtag("#CyberAudio", "Cyber Audio", "Modular beats & spatial mixes"),
      DemoHashtag("#NightMotion", "Motion", "High-contrast nocturnal cinematography"),
      DemoHashtag("#FramePace", "Gaming", "60-120fps gameplay showcases"),
      DemoHashtag("#StreetTech", "Street Tech", "Pocket rigs & custom hardware"),
    )

  val popularTopics: List<DemoTopic> =
    listOf(
      DemoTopic("Glassmorphic Motion", "Visual effects & frame-accurate transitions", "Design"),
      DemoTopic("Spatial Synth Stems", "Live electronic layers built on mobile", "Cyber Audio"),
      DemoTopic("Zero-Latency Edits", "Cut-on-beat workflows for vertical reels", "Motion"),
      DemoTopic("Custom Handhelds", "Hardware mods & thermal tuning previews", "Street Tech"),
    )

  val suggestedCreators: List<DemoCreator> =
    listOf(
      DemoCreator(
        id = "creator_1",
        displayName = "Kairo Vance",
        username = "kairovance",
        specialty = "Architectural Cinematography",
        category = "Motion",
        followersCount = 14_800L,
      ),
      DemoCreator(
        id = "creator_2",
        displayName = "Lyra Solis",
        username = "lyrasolis",
        specialty = "Modular & Spatial Audio",
        category = "Cyber Audio",
        isFollowing = true,
        followersCount = 28_400L,
      ),
      DemoCreator(
        id = "creator_3",
        displayName = "Soren Kade",
        username = "sorenkade",
        specialty = "Kinetic UI & Shaders",
        category = "Design",
        followersCount = 9_200L,
      ),
      DemoCreator(
        id = "creator_4",
        displayName = "Mina Takahashi",
        username = "minatech",
        specialty = "Mobile Hardware & Benchmarks",
        category = "Gaming",
        followersCount = 34_600L,
      ),
    )

  val initialConversations: List<DemoConversation> =
    listOf(
      DemoConversation(
        id = "conv_1",
        senderName = "Lyra Solis",
        senderUsername = "lyrasolis",
        lastMessage = "Sent over the spatial synth stem preview for tonight's reel.",
        timestamp = "2m",
        unreadCount = 2,
      ),
      DemoConversation(
        id = "conv_2",
        senderName = "Kairo Vance",
        senderUsername = "kairovance",
        lastMessage = "What shutter angle did you use on the glass tower sequence?",
        timestamp = "18m",
        unreadCount = 1,
      ),
      DemoConversation(
        id = "conv_3",
        senderName = "Soren Kade",
        senderUsername = "sorenkade",
        lastMessage = "Love the chrome gradient palette in your latest visual loop.",
        timestamp = "3h",
        unreadCount = 0,
      ),
      DemoConversation(
        id = "conv_4",
        senderName = "Mina Takahashi",
        senderUsername = "minatech",
        lastMessage = "Telemetry overlay preset is ready when cloud sync opens.",
        timestamp = "1d",
        unreadCount = 0,
      ),
    )
}
