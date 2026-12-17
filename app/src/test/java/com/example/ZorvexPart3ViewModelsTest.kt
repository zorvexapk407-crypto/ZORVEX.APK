package com.example

import com.example.features.discover.DiscoverViewModel
import com.example.features.home.FeedStreamTab
import com.example.features.home.HomeFeedViewModel
import com.example.features.inbox.InboxViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZorvexPart3ViewModelsTest {

  @Test
  fun homeFeedViewModel_togglesLikeRepostSaveAndFollowCorrectly() {
    val vm = HomeFeedViewModel()
    val firstPost = vm.uiState.value.posts.first()

    vm.toggleLike(firstPost.id)
    val likedPost = vm.uiState.value.posts.first { it.id == firstPost.id }
    assertTrue(likedPost.isLiked)
    assertEquals(firstPost.likeCount + 1, likedPost.likeCount)

    vm.toggleRepost(firstPost.id)
    val repostedPost = vm.uiState.value.posts.first { it.id == firstPost.id }
    assertTrue(repostedPost.isReposted)
    assertEquals(firstPost.repostCount + 1, repostedPost.repostCount)

    vm.toggleSave(firstPost.id)
    val savedPost = vm.uiState.value.posts.first { it.id == firstPost.id }
    assertTrue(savedPost.isSaved)
    assertEquals(1, vm.uiState.value.savedPostsCount)

    vm.toggleFollowCreator(firstPost.creatorUsername)
    val followedPost = vm.uiState.value.posts.first { it.id == firstPost.id }
    assertTrue(followedPost.isFollowingCreator)

    vm.selectTab(FeedStreamTab.FOLLOWING)
    assertEquals(FeedStreamTab.FOLLOWING, vm.uiState.value.activeTab)
    assertTrue(vm.uiState.value.visiblePosts.all { it.isFollowingCreator || it.isFromFollowingStream })
  }

  @Test
  fun discoverViewModel_filtersCreatorsHashtagsAndHandlesEmptyState() {
    val vm = DiscoverViewModel()

    vm.updateQuery("Lyra")
    assertTrue(vm.uiState.value.isSearchActive)
    assertTrue(vm.uiState.value.filteredCreators.any { it.username == "lyrasolis" })

    vm.updateQuery("nonexistent_query_xyz")
    assertFalse(vm.uiState.value.hasAnyMatches)

    vm.updateQuery("")
    vm.selectCategory("Cyber Audio")
    assertTrue(vm.uiState.value.filteredCreators.all { it.category == "Cyber Audio" })
  }

  @Test
  fun inboxViewModel_filtersConversationsAndClearsUnreadOnOpen() {
    val vm = InboxViewModel()
    val firstUnread = vm.uiState.value.conversations.first { it.unreadCount > 0 }

    vm.openConversationPreview(firstUnread)
    val updated = vm.uiState.value.conversations.first { it.id == firstUnread.id }
    assertEquals(0, updated.unreadCount)

    vm.updateSearchQuery("Kairo")
    assertEquals(1, vm.uiState.value.filteredConversations.size)
    assertEquals("kairovance", vm.uiState.value.filteredConversations.first().senderUsername)
  }
}
