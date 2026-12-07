import * as admin from "firebase-admin";

export type LedgerState = "COMMITTED" | "CANCELLED" | "DELETED";

export interface PublishOperationDoc {
  operationId: string;
  entityId: string;
  payloadHash: string;
  state: LedgerState;
  createdAtMillis: number;
  deletedAtMillis?: number;
}

export function operationDocRef(
  db: admin.firestore.Firestore,
  ownerUid: string,
  operationId: string
): admin.firestore.DocumentReference {
  return db
    .collection("users")
    .doc(ownerUid)
    .collection("publishOperations")
    .doc(operationId);
}

export function postDocRef(
  db: admin.firestore.Firestore,
  authorUid: string,
  postId: string
): admin.firestore.DocumentReference {
  return db.collection("users").doc(authorUid).collection("posts").doc(postId);
}
