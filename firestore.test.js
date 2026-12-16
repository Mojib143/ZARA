const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").where("suspended", "==", false).get());
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("messages").get());
  await assertFails(
    unauthDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorUsername: "alice",
      mediaType: "text",
      visibility: "public",
      reel: false,
      likesCount: 0,
      commentsCount: 0,
      viewsCount: 0,
      status: "active",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile creation, PII isolation, and role-escalation guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Valid profile creation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_zara",
      displayName: "Alice",
      bio: "Creator on ZARA",
      privateAccount: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      suspended: false,
      verified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject self-verification / privilege escalation on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob_zara",
      displayName: "Bob",
      privateAccount: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      suspended: false,
      verified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob_zara",
      displayName: "Bob",
      isAdmin: true,
      privateAccount: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      suspended: false,
      verified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private PII isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      deactivated: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );
});

test("Posts visibility, private account isolation, and comments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Public post create & query
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_public").set({
      authorId: ALICE_UID,
      authorUsername: "alice_zara",
      caption: "Hello ZARA! #welcome",
      mediaType: "text",
      hashtags: ["welcome"],
      visibility: "public",
      reel: false,
      likesCount: 0,
      commentsCount: 0,
      viewsCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());

  // Followers-only private post hidden from non-followers
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_private").set({
      authorId: ALICE_UID,
      authorUsername: "alice_zara",
      caption: "Private thoughts",
      mediaType: "text",
      visibility: "followers",
      approvedFollowerIds: [],
      reel: false,
      likesCount: 0,
      commentsCount: 0,
      viewsCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("posts").doc("post_private").get());
  // Unfiltered list on posts fails
  await assertFails(bobDb.collection("posts").get());

  // Comment creation on existing post succeeds
  await assertSucceeds(
    bobDb.collection("comments").doc("comment_1").set({
      postId: "post_public",
      authorId: BOB_UID,
      authorUsername: "bob_zara",
      text: "Awesome!",
      likesCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Real-time chat conversations & messages strictly isolate participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_ab").set({
      participantIds: [ALICE_UID, BOB_UID],
      lastMessage: "Hey Bob!",
      lastSenderId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("messages").doc("msg_1").set({
      conversationId: "conv_ab",
      senderId: ALICE_UID,
      participantIds: [ALICE_UID, BOB_UID],
      text: "Hey Bob!",
      mediaType: "text",
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Participant Bob can read & reply
  await assertSucceeds(
    bobDb.collection("messages").where("conversationId", "==", "conv_ab").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Outsider Charlie cannot read conversation or messages
  await assertFails(charlieDb.collection("conversations").doc("conv_ab").get());
  await assertFails(charlieDb.collection("messages").doc("msg_1").get());
  await assertFails(
    charlieDb.collection("messages").where("conversationId", "==", "conv_ab").where("participantIds", "array-contains", ALICE_UID).get()
  );
});

test("Email spoofing test and server-verified admin access", async () => {
  // Spoofed admin email with email_verified: false MUST fail
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: "hfscrv@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(spoofedDb.collection("reports").get());

  // Legitimate admin via admins/{uid} doc succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(ADMIN_UID).set({ role: "admin" });
    await ctx.firestore().collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetId: "post_public",
      targetType: "post",
      reason: "Spam",
      status: "pending",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({
      status: "resolved",
      resolvedBy: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
