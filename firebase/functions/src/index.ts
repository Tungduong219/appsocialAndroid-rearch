import * as admin from "firebase-admin";
import * as crypto from "crypto";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { onDocumentWritten } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { logger } from "firebase-functions/v2";
import nodemailer from "nodemailer";
import {
  canonicalPostPayloadHash,
  detectVerifiedImageMime,
  isNonEmptyId,
  MAX_CAPTION_LENGTH,
  MAX_IMAGE_BYTES,
  PublishPostInput,
  sha256Hex,
} from "./validators";
import { operationDocRef, postDocRef, PublishOperationDoc } from "./ledger";

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = admin.firestore();
const storage = admin.storage();

function resolveBucket() {
  const explicit = process.env.FIREBASE_STORAGE_BUCKET;
  if (explicit && explicit.trim().length > 0) {
    return storage.bucket(explicit.trim());
  }
  const projectId =
    process.env.GCLOUD_PROJECT ||
    process.env.GOOGLE_CLOUD_PROJECT ||
    admin.app().options.projectId;
  if (projectId) {
    return storage.bucket(`${projectId}.firebasestorage.app`);
  }
  return storage.bucket();
}

/**
 * AD11: Verifies Storage image generation/hash/MIME, enforces idempotency via PublishOperation ledger,
 * and atomically publishes Post + PublishOperation in one Firestore transaction.
 */
export const publishPost = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const uid = request.auth.uid;
  const input = request.data as Partial<PublishPostInput> | undefined;

  if (
    !input ||
    !isNonEmptyId(input.operationId) ||
    !isNonEmptyId(input.postId) ||
    typeof input.objectPath !== "string" ||
    typeof input.generation !== "string" ||
    typeof input.mediaHash !== "string" ||
    typeof input.payloadHash !== "string"
  ) {
    throw new HttpsError("invalid-argument", "Invalid publish payload.");
  }

  const operationId: string = input.operationId;
  const postId: string = input.postId;
  const generation: string = input.generation;
  const mediaHash: string = input.mediaHash;
  const payloadHash: string = input.payloadHash;
  const caption = typeof input.caption === "string" ? input.caption.trim() : "";
  if (caption.length > MAX_CAPTION_LENGTH) {
    throw new HttpsError("invalid-argument", "Caption exceeds 500 characters.");
  }

  const expectedPath = `users/${uid}/posts/${postId}/image`;
  if (input.objectPath !== expectedPath) {
    throw new HttpsError("permission-denied", "Object path does not belong to caller post.");
  }

  const expectedPayloadHash = canonicalPostPayloadHash(
    uid,
    postId,
    caption,
    mediaHash,
    input.location
  );
  if (payloadHash !== expectedPayloadHash) {
    throw new HttpsError("invalid-argument", "Payload hash mismatch.");
  }

  // Fast ledger pre-check before touching Storage bytes on retry
  const opRef = operationDocRef(db, uid, operationId);
  const preOpSnap = await opRef.get();
  if (preOpSnap.exists) {
    const existing = preOpSnap.data() as PublishOperationDoc;
    if (existing.state === "COMMITTED") {
      if (existing.payloadHash !== payloadHash || existing.entityId !== postId) {
        throw new HttpsError("already-exists", "Operation ID already used with different payload.");
      }
      return {
        operationId: existing.operationId,
        entityId: existing.entityId,
        payloadHash: existing.payloadHash,
        state: "COMMITTED",
        createdAtMillis: existing.createdAtMillis,
        deletedAtMillis: existing.deletedAtMillis ?? 0,
      };
    }
    return {
      operationId: existing.operationId,
      entityId: existing.entityId,
      payloadHash: existing.payloadHash,
      state: existing.state,
      createdAtMillis: existing.createdAtMillis,
      deletedAtMillis: existing.deletedAtMillis ?? 0,
    };
  }

  // Verify uploaded image in Cloud Storage by exact generation + bytes + magic MIME + SHA-256
  const bucket = resolveBucket();
  const file = bucket.file(expectedPath);
  const [exists] = await file.exists();
  if (!exists) {
    throw new HttpsError("failed-precondition", "Media object missing in Storage.");
  }
  const [metadata] = await file.getMetadata();
  if (String(metadata.generation ?? "") !== generation) {
    throw new HttpsError("failed-precondition", "Media generation mismatch.");
  }
  const byteSize = Number(metadata.size ?? 0);
  if (byteSize <= 0 || byteSize > MAX_IMAGE_BYTES) {
    throw new HttpsError("invalid-argument", "Media exceeds 1 MiB limit.");
  }

  const [bytes] = await file.download();
  const verifiedMime = detectVerifiedImageMime(bytes);
  if (!verifiedMime) {
    throw new HttpsError("invalid-argument", "Unsupported or corrupted image bytes.");
  }
  const actualHash = sha256Hex(bytes);
  if (actualHash !== mediaHash) {
    throw new HttpsError("failed-precondition", "Media hash verification failed.");
  }

  // Fetch minimal author snapshot for denormalized display (still subject to Rules)
  const userSnap = await db.collection("users").doc(uid).get();
  const displayName = (userSnap.data()?.displayName as string | undefined) ?? "Người dùng";
  const avatarObjectPath = (userSnap.data()?.avatarObjectPath as string | undefined) ?? null;

  const pRef = postDocRef(db, uid, postId);
  const nowMillis = Date.now();

  const txResult = await db.runTransaction(async (tx) => {
    const opSnap = await tx.get(opRef);
    if (opSnap.exists) {
      const existing = opSnap.data() as PublishOperationDoc;
      if (existing.state === "COMMITTED") {
        if (existing.payloadHash !== payloadHash || existing.entityId !== postId) {
          throw new HttpsError("already-exists", "Operation ID conflict.");
        }
        return existing;
      }
      return existing;
    }

    const opDoc: PublishOperationDoc = {
      operationId,
      entityId: postId,
      payloadHash,
      state: "COMMITTED",
      createdAtMillis: nowMillis,
    };

    tx.set(opRef, opDoc);
    tx.set(pRef, {
      postId,
      authorUid: uid,
      authorDisplayName: displayName,
      authorAvatarObjectPath: avatarObjectPath,
      operationId,
      payloadHash,
      objectPath: expectedPath,
      generation,
      mediaHash: actualHash,
      contentType: verifiedMime,
      byteSize: bytes.length,
      caption,
      location: input.location ?? null,
      createdAtMillis: nowMillis,
      status: "published",
      reactionCount: 0,
      commentCount: 0,
    });
    return opDoc;
  });

  logger.info("publishPost completed", { uid, operationId, state: txResult.state });
  return {
    operationId: txResult.operationId,
    entityId: txResult.entityId,
    payloadHash: txResult.payloadHash,
    state: txResult.state,
    createdAtMillis: txResult.createdAtMillis,
    deletedAtMillis: txResult.deletedAtMillis ?? 0,
  };
});

/**
 * AD11: Cancels an un-committed publish operation atomically via the ledger.
 */
export const cancelPublish = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const uid = request.auth.uid;
  const { operationId, postId, payloadHash } = (request.data ?? {}) as {
    operationId?: string;
    postId?: string;
    payloadHash?: string;
  };
  if (!isNonEmptyId(operationId)) {
    throw new HttpsError("invalid-argument", "operationId required.");
  }

  const opRef = operationDocRef(db, uid, operationId);
  const outcome = await db.runTransaction(async (tx) => {
    const snap = await tx.get(opRef);
    if (snap.exists) {
      const existing = snap.data() as PublishOperationDoc;
      if (existing.state === "COMMITTED") {
        return "ALREADY_COMMITTED";
      }
      if (existing.state === "DELETED") {
        return "DELETED";
      }
      return "CANCELLED";
    }
    tx.set(opRef, {
      operationId,
      entityId: isNonEmptyId(postId) ? postId : "",
      payloadHash: typeof payloadHash === "string" ? payloadHash : "",
      state: "CANCELLED",
      createdAtMillis: Date.now(),
    });
    return "CANCELLED";
  });

  // Clean up pending file if cancelled before commit and postId provided
  if (outcome === "CANCELLED" && isNonEmptyId(postId)) {
    const file = resolveBucket().file(`users/${uid}/posts/${postId}/image`);
    await file.delete({ ignoreNotFound: true }).catch(() => undefined);
  }

  return { outcome };
});

/**
 * AD11: Marks Post deleted + PublishOperation DELETED in transaction, then deletes Storage generation safely.
 */
export const deletePost = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const uid = request.auth.uid;
  const { postId, operationId } = (request.data ?? {}) as {
    postId?: string;
    operationId?: string;
  };
  if (!isNonEmptyId(postId)) {
    throw new HttpsError("invalid-argument", "postId required.");
  }

  const pRef = postDocRef(db, uid, postId);
  const nowMillis = Date.now();

  const mediaInfo = await db.runTransaction(async (tx) => {
    const pSnap = await tx.get(pRef);
    const data = pSnap.data();
    const resolvedOpId = isNonEmptyId(operationId)
      ? operationId
      : (data?.operationId as string | undefined) ?? `del_${postId}`;
    const opRef = operationDocRef(db, uid, resolvedOpId);
    const opSnap = await tx.get(opRef);

    if (pSnap.exists) {
      if (data?.authorUid !== uid) {
        throw new HttpsError("permission-denied", "Cannot delete another user's post.");
      }
      tx.update(pRef, { status: "deleted", deletedAtMillis: nowMillis });
    }

    if (opSnap.exists) {
      tx.update(opRef, { state: "DELETED", deletedAtMillis: nowMillis });
    } else {
      tx.set(opRef, {
        operationId: resolvedOpId,
        entityId: postId,
        payloadHash: (data?.payloadHash as string | undefined) ?? "",
        state: "DELETED",
        createdAtMillis: (data?.createdAtMillis as number | undefined) ?? nowMillis,
        deletedAtMillis: nowMillis,
      });
    }

    return {
      objectPath: (data?.objectPath as string | undefined) ?? `users/${uid}/posts/${postId}/image`,
      generation: data?.generation as string | undefined,
    };
  });

  if (mediaInfo.objectPath) {
    const file = resolveBucket().file(mediaInfo.objectPath);
    const options = mediaInfo.generation
      ? { ifGenerationMatch: Number(mediaInfo.generation), ignoreNotFound: true }
      : { ignoreNotFound: true };
    await file.delete(options).catch((err) => {
      logger.warn("Conditional media delete skipped/mismatch", { postId, code: err?.code });
    });
  }

  return { outcome: "DELETED" };
});

/**
 * U2: Scheduled orphan cleanup for uncommitted uploads older than 24 hours.
 */
export const cleanupOrphanMedia = onSchedule("every 24 hours", async () => {
  const cutoffMs = Date.now() - 24 * 60 * 60 * 1000;
  const [files] = await resolveBucket().getFiles({ prefix: "users/" });
  for (const file of files) {
    const match = /^users\/([^/]+)\/posts\/([^/]+)\/image$/.exec(file.name);
    if (!match) {
      continue;
    }
    const [, ownerUid, postId] = match;
    const [metadata] = await file.getMetadata();
    const createdAt = metadata.timeCreated ? Date.parse(metadata.timeCreated) : Date.now();
    if (createdAt > cutoffMs) {
      continue;
    }
    const postSnap = await postDocRef(db, ownerUid, postId).get();
    if (!postSnap.exists || postSnap.data()?.status !== "published") {
      await file
        .delete({ ifGenerationMatch: Number(metadata.generation), ignoreNotFound: true })
        .catch(() => undefined);
    }
  }
});

/**
 * AD11: Server-side reactionCount reconciliation keeping posts collection strictly immutable from clients.
 */
export const syncReactionCount = onDocumentWritten(
  "users/{uid}/posts/{postId}/reactions/{actorUid}",
  async (event) => {
    const beforeExists = event.data?.before?.exists ?? false;
    const afterExists = event.data?.after?.exists ?? false;
    const delta = !beforeExists && afterExists ? 1 : beforeExists && !afterExists ? -1 : 0;
    if (delta === 0) {
      return;
    }
    const { uid, postId } = event.params;
    const pRef = postDocRef(db, uid, postId);
    await db.runTransaction(async (tx) => {
      const pSnap = await tx.get(pRef);
      if (!pSnap.exists) {
        return;
      }
      const cur = Number(pSnap.data()?.reactionCount ?? 0);
      const next = Math.max(0, cur + delta);
      tx.update(pRef, { reactionCount: next });
    });
  }
);

// ---------------------------------------------------------------------------
// U1 / AD09: Server-side OTP endpoints replacing insecure client Toast OTP
// ---------------------------------------------------------------------------

function hashEmail(email: string): string {
  return sha256Hex(email.trim().toLowerCase());
}

async function sendOtpEmail(email: string, otp: string, purpose: "register" | "reset"): Promise<void> {
  const host = process.env.SMTP_HOST;
  const user = process.env.SMTP_USER;
  const pass = process.env.SMTP_PASS;
  if (!host || !user || !pass) {
    // In Firebase Emulator or local dev without SMTP secrets, log ONLY in server stdout (never return to client)
    logger.info("OTP generated (SMTP not configured)", { purpose, emailHash: hashEmail(email), otpPreview: otp });
    return;
  }
  const transporter = nodemailer.createTransport({
    host,
    port: Number(process.env.SMTP_PORT ?? 587),
    secure: false,
    auth: { user, pass },
  });
  await transporter.sendMail({
    from: process.env.SMTP_FROM ?? user,
    to: email,
    subject: purpose === "register" ? "Mã xác thực đăng ký AppSocial" : "Mã đặt lại mật khẩu AppSocial",
    text: `Mã OTP của bạn là: ${otp}. Mã có hiệu lực trong 5 phút.`,
  });
}

export const requestOtp = onCall(async (request) => {
  const { email, purpose } = (request.data ?? {}) as { email?: string; purpose?: "register" | "reset" };
  if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
    throw new HttpsError("invalid-argument", "Invalid email.");
  }
  const normalizedEmail = email.trim().toLowerCase();
  const resolvedPurpose = purpose === "reset" ? "reset" : "register";

  if (resolvedPurpose === "register") {
    const existing = await admin.auth().getUserByEmail(normalizedEmail).catch(() => null);
    if (existing) {
      throw new HttpsError("already-exists", "Email already registered.");
    }
  } else {
    const existing = await admin.auth().getUserByEmail(normalizedEmail).catch(() => null);
    if (!existing) {
      throw new HttpsError("not-found", "Account not found.");
    }
  }

  const otp = String(crypto.randomInt(100000, 1000000));
  const challengeRef = db.collection("otpChallenges").doc(`${resolvedPurpose}_${hashEmail(normalizedEmail)}`);
  await challengeRef.set({
    email: normalizedEmail,
    purpose: resolvedPurpose,
    otpHash: sha256Hex(`${normalizedEmail}|${otp}`),
    attempts: 0,
    maxAttempts: 5,
    expiresAtMillis: Date.now() + 5 * 60 * 1000,
  });

  await sendOtpEmail(normalizedEmail, otp, resolvedPurpose);
  return { sent: true };
});

async function verifyOtpChallenge(email: string, otp: string, purpose: "register" | "reset"): Promise<void> {
  const normalizedEmail = email.trim().toLowerCase();
  const ref = db.collection("otpChallenges").doc(`${purpose}_${hashEmail(normalizedEmail)}`);
  const outcome = await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) {
      return "NOT_REQUESTED" as const;
    }
    const data = snap.data()!;
    if (Date.now() > Number(data.expiresAtMillis)) {
      tx.delete(ref);
      return "EXPIRED" as const;
    }
    const attempts = Number(data.attempts ?? 0);
    const maxAttempts = Number(data.maxAttempts ?? 5);
    if (attempts >= maxAttempts) {
      return "EXHAUSTED" as const;
    }
    const expectedHash = sha256Hex(`${normalizedEmail}|${otp.trim()}`);
    if (expectedHash !== data.otpHash) {
      tx.update(ref, { attempts: attempts + 1 });
      return "INVALID" as const;
    }
    tx.delete(ref);
    return "OK" as const;
  });

  if (outcome === "NOT_REQUESTED") {
    throw new HttpsError("failed-precondition", "OTP not requested.");
  }
  if (outcome === "EXPIRED") {
    throw new HttpsError("deadline-exceeded", "OTP expired.");
  }
  if (outcome === "EXHAUSTED") {
    throw new HttpsError("resource-exhausted", "Too many OTP attempts.");
  }
  if (outcome === "INVALID") {
    throw new HttpsError("invalid-argument", "Invalid OTP code.");
  }
}

export const registerWithOtp = onCall(async (request) => {
  const { email, otpCode, password, displayName } = (request.data ?? {}) as {
    email?: string;
    otpCode?: string;
    password?: string;
    displayName?: string;
  };
  if (!email || !otpCode || !password || password.length < 6 || !displayName?.trim()) {
    throw new HttpsError("invalid-argument", "Missing or invalid registration fields.");
  }
  const normalizedEmail = email.trim().toLowerCase();
  await verifyOtpChallenge(normalizedEmail, otpCode, "register");

  const userRecord = await admin.auth().createUser({
    email: normalizedEmail,
    password,
    displayName: displayName.trim(),
    emailVerified: true,
  });

  const nowMillis = Date.now();
  await db.collection("users").doc(userRecord.uid).set({
    uid: userRecord.uid,
    email: normalizedEmail,
    displayName: displayName.trim(),
    avatarObjectPath: null,
    searchConsent: true,
    createdAtMillis: nowMillis,
  });
  await db.collection("profileSearch").doc(userRecord.uid).set({
    uid: userRecord.uid,
    displayName: displayName.trim(),
    normalizedName: displayName.trim().toLowerCase(),
    avatarObjectPath: null,
  });

  return { uid: userRecord.uid };
});

export const confirmPasswordResetWithOtp = onCall(async (request) => {
  const { email, otpCode, newPassword } = (request.data ?? {}) as {
    email?: string;
    otpCode?: string;
    newPassword?: string;
  };
  if (!email || !otpCode || !newPassword || newPassword.length < 6) {
    throw new HttpsError("invalid-argument", "Invalid reset fields.");
  }
  const normalizedEmail = email.trim().toLowerCase();
  await verifyOtpChallenge(normalizedEmail, otpCode, "reset");
  const user = await admin.auth().getUserByEmail(normalizedEmail);
  await admin.auth().updateUser(user.uid, { password: newPassword });
  return { reset: true };
});
