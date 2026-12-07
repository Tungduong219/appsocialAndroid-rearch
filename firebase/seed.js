/**
 * H4 Load & Security Rules Seed Script (Table 4.9 & Table 4.13)
 * Seeds 20 synthetic test users, mutual friendships, 100 posts/author, and 200 messages/conversation
 * into the Firebase Emulator Suite without using real personal data.
 *
 * Usage:
 *   FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 node seed.js
 */
const admin = require("./functions/node_modules/firebase-admin");

if (!admin.apps.length) {
  admin.initializeApp({ projectId: "btl-adrnc-b06ae" });
}

const db = admin.firestore();
const auth = admin.auth();

async function main() {
  const userCount = 20;
  const uids = [];

  for (let i = 1; i <= userCount; i++) {
    const uid = `h4_user_${String(i).padStart(2, "0")}`;
    const email = `user${i}@h4test.local`;
    const displayName = `Test User ${i}`;
    uids.push(uid);

    await auth.createUser({ uid, email, password: "password123", displayName }).catch(() => null);
    await db.collection("users").doc(uid).set({
      uid,
      email,
      displayName,
      avatarObjectPath: null,
      searchConsent: true,
      createdAtMillis: 1700000000000 + i * 1000,
    });
    await db.collection("profileSearch").doc(uid).set({
      uid,
      displayName,
      normalizedName: displayName.toLowerCase(),
      avatarObjectPath: null,
    });
  }

  // Create full mutual friendships among the 20 test users (max 19 friends per Table 4.9)
  let batch = db.batch();
  let ops = 0;
  for (let i = 0; i < uids.length; i++) {
    for (let j = i + 1; j < uids.length; j++) {
      const a = uids[i];
      const b = uids[j];
      const reqId = `seed_req_${a}_${b}`;
      batch.set(db.collection("users").doc(a).collection("friends").doc(b), {
        friendUid: b,
        requestId: reqId,
        sinceMillis: 1700000100000,
      });
      batch.set(db.collection("users").doc(b).collection("friends").doc(a), {
        friendUid: a,
        requestId: reqId,
        sinceMillis: 1700000100000,
      });
      ops += 2;
      if (ops >= 400) {
        await batch.commit();
        batch = db.batch();
        ops = 0;
      }
    }
  }
  if (ops > 0) await batch.commit();

  // Seed 100 posts for user_01 and 20 posts for remaining users to match H4 pagination baseline
  batch = db.batch();
  ops = 0;
  for (let u = 0; u < uids.length; u++) {
    const uid = uids[u];
    const postsForUser = u === 0 ? 100 : 20;
    for (let p = 1; p <= postsForUser; p++) {
      const postId = `seed_post_${uid}_${p}`;
      batch.set(db.collection("users").doc(uid).collection("posts").doc(postId), {
        postId,
        authorUid: uid,
        authorDisplayName: `Test User ${u + 1}`,
        authorAvatarObjectPath: null,
        operationId: `seed_op_${postId}`,
        payloadHash: "seedhash",
        objectPath: `users/${uid}/posts/${postId}/image`,
        generation: "1",
        mediaHash: "seedmediahash",
        contentType: "image/jpeg",
        byteSize: 102400,
        caption: `H4 synthetic moment #${p}`,
        location: null,
        createdAtMillis: 1700000200000 + p * 1000,
        status: "published",
        reactionCount: 0,
        commentCount: 0,
      });
      ops++;
      if (ops >= 400) {
        await batch.commit();
        batch = db.batch();
        ops = 0;
      }
    }
  }
  if (ops > 0) await batch.commit();

  // Seed 200 messages in conversation h4_user_01_h4_user_02
  const cid = "h4_user_01_h4_user_02";
  await db.collection("conversations").doc(cid).set({
    conversationId: cid,
    memberUids: ["h4_user_01", "h4_user_02"],
    createdAtMillis: 1700000000000,
  });
  batch = db.batch();
  for (let m = 1; m <= 200; m++) {
    const msgId = `seed_msg_${m}`;
    const senderUid = m % 2 === 0 ? "h4_user_01" : "h4_user_02";
    batch.set(db.collection("conversations").doc(cid).collection("messages").doc(msgId), {
      messageId: msgId,
      conversationId: cid,
      senderUid,
      operationId: `seed_op_${msgId}`,
      payloadHash: "seedhash",
      text: `H4 synthetic message #${m}`,
      createdAtMillis: 1700000300000 + m * 500,
    });
  }
  await batch.commit();
  console.log("Seeded H4 dataset successfully.");
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
