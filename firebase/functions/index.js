const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onCall, HttpsError } = require("firebase-functions/v2/https");

const app = initializeApp();
const DATABASE_ID = "ai-studio-android-zara-eea75375-2e4b-4816-80c8-159c81822a13";
const db = getFirestore(app, DATABASE_ID);

const ADMIN_EMAIL = "hfscrv@gmail.com";

async function assertAdmin(request) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const uid = request.auth.uid;
  const email = request.auth.token?.email;
  const emailVerified = request.auth.token?.email_verified === true;
  if (request.auth.token?.admin === true || (email === ADMIN_EMAIL && emailVerified)) {
    return uid;
  }
  const adminDoc = await db.collection("admins").doc(uid).get();
  if (adminDoc.exists) {
    return uid;
  }
  throw new HttpsError("permission-denied", "Admin privileges required.");
}

// 1. Scheduled Story Expiration Cleanup (runs every hour)
exports.cleanupExpiredStories = onSchedule("every 60 minutes", async () => {
  const now = Timestamp.now();
  const expiredSnap = await db
    .collection("stories")
    .where("expiresAt", "<=", now)
    .limit(400)
    .get();

  if (expiredSnap.empty) return;
  const batch = db.batch();
  expiredSnap.docs.forEach((doc) => batch.delete(doc.ref));
  await batch.commit();
});

// 2. Push Notification Dispatcher on Notification Document Creation
exports.sendPushOnNotification = onDocumentCreated(
  {
    document: "notifications/{notificationId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const notif = event.data?.data();
    if (!notif || !notif.recipientId) return;

    const [privateSnap, settingsSnap] = await Promise.all([
      db.collection("users").doc(notif.recipientId).collection("private").doc("info").get(),
      db.collection("userSettings").doc(notif.recipientId).get(),
    ]);

    const token = privateSnap.data()?.fcmToken;
    if (!token) return;

    const settings = settingsSnap.data() || {};
    const type = notif.type || "alert";
    if (type === "like" && settings.notifyLikes === false) return;
    if ((type === "comment" || type === "reply") && settings.notifyComments === false) return;
    if ((type === "follow" || type === "follow_request") && settings.notifyFollows === false) return;
    if (type === "message" && settings.notifyMessages === false) return;

    try {
      await getMessaging().send({
        token,
        notification: {
          title: `@${notif.actorUsername || "ZARA"}`,
          body: notif.message || "You have a new update on ZARA",
        },
        data: {
          type,
          targetId: String(notif.targetId || ""),
          actorId: String(notif.actorId || ""),
        },
      });
    } catch (err) {
      console.error("FCM dispatch error:", err);
    }
  }
);

// 3. Admin Moderation Action Callable
exports.adminModerateTarget = onCall(async (request) => {
  const adminUid = await assertAdmin(request);
  const { action, targetId, reportId, note } = request.data || {};

  if (!action || !targetId) {
    throw new HttpsError("invalid-argument", "action and targetId are required.");
  }

  const batch = db.batch();
  if (action === "remove_post") {
    batch.update(db.collection("posts").doc(targetId), {
      status: "removed",
      updatedAt: FieldValue.serverTimestamp(),
    });
  } else if (action === "suspend_user") {
    batch.update(db.collection("users").doc(targetId), {
      suspended: true,
      updatedAt: FieldValue.serverTimestamp(),
    });
  } else if (action === "unsuspend_user") {
    batch.update(db.collection("users").doc(targetId), {
      suspended: false,
      updatedAt: FieldValue.serverTimestamp(),
    });
  } else if (action === "toggle_verify_user") {
    const uSnap = await db.collection("users").doc(targetId).get();
    const current = uSnap.data()?.verified === true;
    batch.update(db.collection("users").doc(targetId), {
      verified: !current,
      updatedAt: FieldValue.serverTimestamp(),
    });
  } else if (action === "remove_comment") {
    batch.update(db.collection("comments").doc(targetId), {
      status: "removed",
      updatedAt: FieldValue.serverTimestamp(),
    });
  }

  if (reportId) {
    batch.update(db.collection("reports").doc(reportId), {
      status: "resolved",
      resolutionNote: String(note || `Action ${action} taken`).slice(0, 500),
      resolvedBy: adminUid,
      updatedAt: FieldValue.serverTimestamp(),
    });
  }

  await batch.commit();
  return { ok: true };
});

// 4. Cascading Account Deletion Callable (India DPDP Right to Erasure)
exports.deleteUserCascade = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const callerUid = request.auth.uid;
  const targetUid = request.data?.userId || callerUid;
  if (targetUid !== callerUid) {
    await assertAdmin(request);
  }

  const userDoc = await db.collection("users").doc(targetUid).get();
  const username = userDoc.data()?.username;

  const collections = [
    { name: "posts", field: "authorId" },
    { name: "comments", field: "authorId" },
    { name: "stories", field: "authorId" },
    { name: "likes", field: "userId" },
    { name: "bookmarks", field: "userId" },
    { name: "notifications", field: "recipientId" },
  ];

  for (const col of collections) {
    const snap = await db.collection(col.name).where(col.field, "==", targetUid).limit(300).get();
    if (!snap.empty) {
      const batch = db.batch();
      snap.docs.forEach((d) => batch.delete(d.ref));
      await batch.commit();
    }
  }

  const rootBatch = db.batch();
  if (username) {
    rootBatch.delete(db.collection("usernames").doc(username));
  }
  rootBatch.delete(db.collection("userSettings").doc(targetUid));
  rootBatch.delete(db.collection("users").doc(targetUid).collection("private").doc("info"));
  rootBatch.delete(db.collection("users").doc(targetUid));
  await rootBatch.commit();

  await getAuth().deleteUser(targetUid).catch(() => {});
  return { deleted: true };
});
