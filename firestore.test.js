const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPublicUser(uid, username, timestamp, visibility = "public") {
  return {
    uid,
    displayName: "Zorvex Creator",
    username,
    profileImageUrl: "",
    coverImageUrl: "",
    bio: "Beyond social.",
    countryCode: "US",
    followersCount: 0,
    followingCount: 0,
    likesCount: 0,
    accountStatus: "active",
    verified: false,
    profileVisibility: visibility,
    followerListVisibility: "public",
    savedContentVisibility: "private",
    likedContentVisibility: "private",
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

function validPrivateAccount(uid, email, timestamp) {
  return {
    uid,
    email,
    countryCode: "US",
    authProvider: "google",
    accountStatus: "active",
    role: "member",
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

function validPost(ownerUid, username, timestamp, audience = "public", allowComments = true) {
  return {
    ownerUid,
    creatorDisplayName: "Alice Nova",
    creatorUsername: username,
    title: "Liquid Neon Loop",
    caption: "Testing real Part 7 video post persistence #zorvex",
    hashtags: ["zorvex", "neon"],
    audience,
    videoUri: "file:///data/user/0/com.aistudio.zorvex/cache/export_01.mp4",
    coverImageUrl: "",
    soundTitle: "Original Sound",
    durationMs: 6500,
    allowComments,
    allowDuetRemix: true,
    aiGenerated: false,
    likeCount: 0,
    commentCount: 0,
    shareCount: 0,
    saveCount: 0,
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

async function seedUser(uid, username, email, visibility = "public") {
  const db = testEnv.authenticatedContext(uid, { email }).firestore();
  const now = new Date(Date.now() - 4000);
  const batch = db.batch();
  batch.set(db.collection("users").doc(uid), validPublicUser(uid, username, now, visibility));
  batch.set(
    db.collection("users").doc(uid).collection("private").doc("account"),
    validPrivateAccount(uid, email, now)
  );
  batch.set(db.collection("usernames").doc(username), {
    uid,
    username,
    createdAt: now,
  });
  await assertSucceeds(batch.commit());
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any ZORVEX collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validPublicUser(ALICE_UID, "alice_z", now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("saved").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("liked").get());
  await assertFails(unauthDb.collection("usernames").doc("alice_z").get());
  await assertFails(unauthDb.collection("posts").where("audience", "==", "public").get());
  await assertFails(unauthDb.collection("follows").get());
  await assertFails(unauthDb.collection("conversations").get());
});

test("Atomic registration batch succeeds for owner and blocks duplicate username", async () => {
  await seedUser(ALICE_UID, "alice_z", "alice@zorvex.app");
  const now = new Date(Date.now() - 2000);

  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@zorvex.app" }).firestore();
  const dupBatch = bobDb.batch();
  dupBatch.set(bobDb.collection("users").doc(BOB_UID), validPublicUser(BOB_UID, "alice_z", now));
  dupBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("private").doc("account"),
    validPrivateAccount(BOB_UID, "bob@zorvex.app", now)
  );
  dupBatch.set(bobDb.collection("usernames").doc("alice_z"), {
    uid: BOB_UID,
    username: "alice_z",
    createdAt: now,
  });
  await assertFails(dupBatch.commit());
});

test("Public user discovery query succeeds while unfiltered user listing with private profile fails", async () => {
  await seedUser(ALICE_UID, "alice_public", "alice@zorvex.app", "public");
  await seedUser(BOB_UID, "bob_private", "bob@zorvex.app", "private");

  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  // Scoped public discovery succeeds
  const res = await assertSucceeds(
    charlieDb.collection("users").where("profileVisibility", "==", "public").get()
  );
  if (res.size !== 1 || res.docs[0].data().username !== "alice_public") {
    throw new Error("Expected only Alice public profile in discovery query.");
  }

  // Unfiltered list leaks Bob's private profile -> must be rejected
  await assertFails(charlieDb.collection("users").get());
  await assertFails(charlieDb.collection("users").where("profileVisibility", "==", "private").get());
});

test("Owner can edit profile, cover, country, privacy, and atomically rename username", async () => {
  await seedUser(ALICE_UID, "alice_z", "alice@zorvex.app");
  await seedUser(BOB_UID, "bob_taken", "bob@zorvex.app");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Nova",
      bio: "Updated ZORVEX bio",
      coverImageUrl: "https://example.com/cover.jpg",
      countryCode: "CA",
      profileVisibility: "private",
      followerListVisibility: "followers",
      savedContentVisibility: "private",
      likedContentVisibility: "private",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("liked").get());

  // Owner can save and like post references while Bob cannot write Alice's saved/liked
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved").doc("post_1").set({
      postId: "post_1",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("liked").doc("post_1").set({
      postId: "post_1",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved").doc("post_2").set({
      postId: "post_2",
      createdAt: new Date(Date.now() - 500),
    })
  );

  const renameBatch = aliceDb.batch();
  renameBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    username: "alice_prime",
    updatedAt: new Date(Date.now() - 400),
  });
  renameBatch.set(aliceDb.collection("usernames").doc("alice_prime"), {
    uid: ALICE_UID,
    username: "alice_prime",
    createdAt: new Date(Date.now() - 400),
  });
  renameBatch.delete(aliceDb.collection("usernames").doc("alice_z"));
  await assertSucceeds(renameBatch.commit());

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      followersCount: 50,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked", updatedAt: now })
  );
});

test("Video posts, engagement counters, comments, and replies enforce zero-trust rules", async () => {
  await seedUser(ALICE_UID, "alice_z", "alice@zorvex.app");
  await seedUser(BOB_UID, "bob_z", "bob@zorvex.app");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates a public post and a private post
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_pub_1").set(validPost(ALICE_UID, "alice_z", now, "public", true))
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_priv_1").set(validPost(ALICE_UID, "alice_z", now, "private", false))
  );

  // Cannot create post with forged non-zero counters or another ownerUid
  await assertFails(
    bobDb.collection("posts").doc("post_forged").set(validPost(ALICE_UID, "alice_z", now, "public"))
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_forged_cnt").set({
      ...validPost(ALICE_UID, "alice_z", now, "public"),
      likeCount: 500,
    })
  );

  // Public feed query succeeds; unfiltered query when private posts exist fails; Bob cannot read Alice's private post
  await assertSucceeds(aliceDb.collection("posts").where("audience", "==", "public").get());
  await assertSucceeds(bobDb.collection("posts").where("audience", "==", "public").get());
  await assertFails(bobDb.collection("posts").get());
  await assertFails(bobDb.collection("posts").doc("post_priv_1").get());

  // Bob can increment likeCount by +1 on public post, but CANNOT forge +100 or edit caption
  await assertSucceeds(
    bobDb.collection("posts").doc("post_pub_1").update({
      likeCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_pub_1").update({
      likeCount: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_pub_1").update({
      caption: "Defaced",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob comments on public post (allowComments == true); rejected on private/comments-off post
  await assertSucceeds(
    bobDb.collection("posts").doc("post_pub_1").collection("comments").doc("c_1").set({
      authorUid: BOB_UID,
      authorDisplayName: "Bob",
      authorUsername: "bob_z",
      postOwnerUid: ALICE_UID,
      postAudience: "public",
      text: "Unreal glow!",
      replyToCommentId: "",
      replyToUsername: "",
      createdAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_priv_1").collection("comments").doc("c_bad").set({
      authorUid: BOB_UID,
      authorDisplayName: "Bob",
      authorUsername: "bob_z",
      postOwnerUid: ALICE_UID,
      postAudience: "private",
      text: "Bypass",
      replyToCommentId: "",
      replyToUsername: "",
      createdAt: new Date(Date.now() - 400),
    })
  );

  // Scoped comment list query succeeds
  await assertSucceeds(
    bobDb
      .collection("posts")
      .doc("post_pub_1")
      .collection("comments")
      .where("postAudience", "==", "public")
      .get()
  );
});

test("Follow graph, notifications, and conversations/messages isolate participants and actors", async () => {
  await seedUser(ALICE_UID, "alice_z", "alice@zorvex.app");
  await seedUser(BOB_UID, "bob_z", "bob@zorvex.app");
  await seedUser(CHARLIE_UID, "charlie_z", "charlie@zorvex.app");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice follows Bob
  const followId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("follows").doc(followId).set({
      followerUid: ALICE_UID,
      followerDisplayName: "Alice",
      followerUsername: "alice_z",
      targetUid: BOB_UID,
      targetDisplayName: "Bob",
      targetUsername: "bob_z",
      publicEdge: true,
      createdAt: now,
    })
  );
  // Charlie cannot forge Alice following Bob
  await assertFails(
    charlieDb.collection("follows").doc(`${ALICE_UID}_${CHARLIE_UID}`).set({
      followerUid: ALICE_UID,
      followerDisplayName: "Alice",
      followerUsername: "alice_z",
      targetUid: CHARLIE_UID,
      targetDisplayName: "Charlie",
      targetUsername: "charlie_z",
      publicEdge: true,
      createdAt: now,
    })
  );
  // Scoped follow queries succeed
  await assertSucceeds(aliceDb.collection("follows").where("followerUid", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("follows").where("targetUid", "==", BOB_UID).get());

  // Alice delivers a follow notification to Bob; Charlie cannot read Bob's notifications or spoof actorUid
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_1").set({
      recipientUid: BOB_UID,
      actorUid: ALICE_UID,
      actorDisplayName: "Alice",
      actorUsername: "alice_z",
      type: "follow",
      title: "New follower",
      body: "@alice_z started following you",
      targetPostId: "",
      read: false,
      createdAt: now,
    })
  );
  await assertFails(charlieDb.collection("users").doc(BOB_UID).collection("notifications").get());
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_1").update({ read: true })
  );

  // Alice <-> Bob direct conversation & message; Charlie is strictly blocked
  const convId = `${ALICE_UID}__${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: ["Alice", "Bob"],
      participantUsernames: ["alice_z", "bob_z"],
      lastMessage: "Hey Bob!",
      lastSenderUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_1").set({
      senderUid: ALICE_UID,
      senderDisplayName: "Alice",
      senderUsername: "alice_z",
      participantUids: [ALICE_UID, BOB_UID],
      text: "Hey Bob!",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("m_hack").set({
      senderUid: CHARLIE_UID,
      senderDisplayName: "Charlie",
      senderUsername: "charlie_z",
      participantUids: [ALICE_UID, BOB_UID],
      text: "Intruder",
      createdAt: now,
    })
  );

  // Atomic single-batch creation of a brand-new conversation + initial message (matches runTransaction)
  const batchConvId = `${ALICE_UID}__${CHARLIE_UID}`;
  const batch = aliceDb.batch();
  const batchConvRef = aliceDb.collection("conversations").doc(batchConvId);
  const batchMsgRef = batchConvRef.collection("messages").doc("m_batch_1");
  batch.set(batchConvRef, {
    participantUids: [ALICE_UID, CHARLIE_UID],
    participantNames: ["Alice", "Charlie"],
    participantUsernames: ["alice_z", "charlie_z"],
    lastMessage: "First atomic DM",
    lastSenderUid: ALICE_UID,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(batchMsgRef, {
    senderUid: ALICE_UID,
    senderDisplayName: "Alice",
    senderUsername: "alice_z",
    participantUids: [ALICE_UID, CHARLIE_UID],
    text: "First atomic DM",
    createdAt: now,
  });
  await assertSucceeds(batch.commit());
});

test("Owner admin can grant verified badge, moderate accounts, and resolve verification/appeal queues while non-admins are blocked", async () => {
  await seedUser(ALICE_UID, "alice_z", "alice@zorvex.app");
  await seedUser(BOB_UID, "bob_z", "bob@zorvex.app");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@zorvex.app", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext("owner_admin_uid", {
    email: "zorvexapk407@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Non-admin Alice cannot verify herself or suspend Bob
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      verified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      accountStatus: "suspended",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice submits a verification request
  await assertSucceeds(
    aliceDb.collection("verification_requests").doc("vr_1").set({
      uid: ALICE_UID,
      username: "alice_z",
      displayName: "Zorvex Creator",
      reason: "Original creator with weekly live reels",
      category: "Creator",
      status: "pending",
      reviewedBy: "",
      reviewNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or approve Alice's verification request
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@zorvex.app", email_verified: true }).firestore();
  await assertFails(bobDb.collection("verification_requests").doc("vr_1").get());
  await assertFails(
    bobDb.collection("verification_requests").doc("vr_1").update({
      status: "approved",
      reviewedBy: BOB_UID,
      reviewNote: "Hacked",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Owner admin approves verification request and sets verified = true
  await assertSucceeds(
    adminDb.collection("verification_requests").doc("vr_1").update({
      status: "approved",
      reviewedBy: "zorvexapk407@gmail.com",
      reviewNote: "Verified creator",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      verified: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Owner admin suspends Bob, Bob submits an appeal, Owner admin approves recovery
  await assertSucceeds(
    adminDb.collection("users").doc(BOB_UID).update({
      accountStatus: "suspended",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    bobDb.collection("appeals").doc("ap_1").set({
      uid: BOB_UID,
      username: "bob_z",
      email: "bob@zorvex.app",
      reason: "Account mistyped policy; please review.",
      status: "pending",
      reviewedBy: "",
      decisionNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("appeals").doc("ap_1").get());
  await assertSucceeds(
    adminDb.collection("appeals").doc("ap_1").update({
      status: "approved",
      reviewedBy: "zorvexapk407@gmail.com",
      decisionNote: "Restored to active",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(BOB_UID).update({
      accountStatus: "active",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Group conversations, rich media messages, reactions, and comment likes follow participant rules", async () => {
  await seedUser(ALICE_UID, "alice_z", "alice@zorvex.app");
  await seedUser(BOB_UID, "bob_z", "bob@zorvex.app");
  await seedUser(CHARLIE_UID, "charlie_z", "charlie@zorvex.app");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Group chat with Alice, Bob, Charlie + voice message
  const groupId = "grp_zorvex_1";
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("conversations").doc(groupId), {
    participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
    participantNames: ["Alice", "Bob", "Charlie"],
    participantUsernames: ["alice_z", "bob_z", "charlie_z"],
    isGroup: true,
    groupName: "ZORVEX Creators",
    adminUid: ALICE_UID,
    lastMessage: "Voice note",
    lastSenderUid: ALICE_UID,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("conversations").doc(groupId).collection("messages").doc("m_v1"), {
    senderUid: ALICE_UID,
    senderDisplayName: "Alice",
    senderUsername: "alice_z",
    participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
    text: "Voice note (0:04)",
    messageType: "voice",
    attachmentUri: "file:///cache/voice_1.m4a",
    attachmentName: "voice_1.m4a",
    voiceDurationMs: 4000,
    createdAt: now,
  });
  await assertSucceeds(batch.commit());
  await assertSucceeds(bobDb.collection("conversations").doc(groupId).get());

  // Reactions and rich comments
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_react_1").set(validPost(ALICE_UID, "alice_z", now, "public", true))
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("liked").doc("post_react_1").set({
      postId: "post_react_1",
      reactionType: "fire",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_react_1").collection("comments").doc("c_voice").set({
      authorUid: BOB_UID,
      authorDisplayName: "Bob",
      authorUsername: "bob_z",
      postOwnerUid: ALICE_UID,
      postAudience: "public",
      text: "Voice comment",
      replyToCommentId: "",
      replyToUsername: "",
      voiceUri: "file:///cache/comment.m4a",
      voiceDurationMs: 3200,
      imageUri: "",
      mentions: ["alice_z"],
      likeCount: 0,
      likedByUids: [],
      createdAt: now,
    })
  );
  await assertSucceeds(
    charlieDb.collection("posts").doc("post_react_1").collection("comments").doc("c_voice").update({
      likeCount: 1,
      likedByUids: [CHARLIE_UID],
    })
  );
});

test("6-hashtag posts, location/More fields, relationship profile updates, moderation_reports, and admin video deletion work securely", async () => {
  await seedUser(ALICE_UID, "alice_z", "alice@zorvex.app");
  await seedUser(BOB_UID, "bob_z", "bob@zorvex.app");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@zorvex.app", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@zorvex.app", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext("owner_admin_uid", {
    email: "zorvexapk407@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice updates relationship status with Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      relationshipStatus: "best_friends",
      relationshipPartnerUid: BOB_UID,
      relationshipPartnerName: "Bob",
      relationshipPartnerUsername: "bob_z",
      relationshipPartnerAvatarUrl: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid relationship status must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      relationshipStatus: "hacked_status",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 6 hashtags + photo post + location + More options succeed
  const sixTagPost = {
    ...validPost(BOB_UID, "bob_z", now, "public", true),
    hashtags: ["one", "two", "three", "four", "five", "six"],
    mediaType: "photo",
    locationName: "Islamabad View Point",
    videoLanguage: "Urdu",
    contentDisclosure: true,
    autoCheckCopyright: true,
    allowVisualSearch: true,
    allowHighQualityUpload: true,
    postAsTemplate: false,
    ageRestricted: false,
  };
  await assertSucceeds(bobDb.collection("posts").doc("post_six_tags").set(sixTagPost));

  // 7 hashtags must fail
  await assertFails(
    bobDb.collection("posts").doc("post_seven_tags").set({
      ...sixTagPost,
      hashtags: ["1", "2", "3", "4", "5", "6", "7"],
    })
  );

  // Alice reports Bob's post
  await assertSucceeds(
    aliceDb.collection("moderation_reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      reporterUsername: "alice_z",
      targetType: "post",
      targetPostId: "post_six_tags",
      targetUserUid: BOB_UID,
      targetUsername: "bob_z",
      reason: "Spam",
      details: "Repeated off-topic photo",
      status: "pending",
      reviewedBy: "",
      resolutionNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or resolve Alice's report
  await assertFails(bobDb.collection("moderation_reports").doc("rep_1").get());
  await assertFails(
    bobDb.collection("moderation_reports").doc("rep_1").update({
      status: "dismissed",
      reviewedBy: BOB_UID,
      resolutionNote: "Self-dismissed",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Owner admin resolves report and deletes offending video/post
  await assertSucceeds(
    adminDb.collection("moderation_reports").doc("rep_1").update({
      status: "resolved",
      reviewedBy: "zorvexapk407@gmail.com",
      resolutionNote: "Post removed for spam",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(adminDb.collection("posts").doc("post_six_tags").delete());
});


