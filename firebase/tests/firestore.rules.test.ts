import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
  RulesTestEnvironment,
} from "@firebase/rules-unit-testing";
import * as fs from "fs";
import * as path from "path";

let testEnv: RulesTestEnvironment;

beforeAll(async () => {
  const fsPort = Number(process.env.FIRESTORE_EMULATOR_PORT ?? 8080);
  testEnv = await initializeTestEnvironment({
    projectId: "btl-adrnc-b06ae",
    firestore: {
      rules: fs.readFileSync(path.resolve(__dirname, "../firestore.rules"), "utf8"),
      host: "127.0.0.1",
      port: fsPort,
    },
  });
});

afterAll(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc("users/alice").set({ uid: "alice", displayName: "Alice" });
    await db.doc("users/bob").set({ uid: "bob", displayName: "Bob" });
    await db.doc("users/eve").set({ uid: "eve", displayName: "Eve" });
    // Alice <-> Bob are friends; Eve is a stranger
    await db.doc("users/alice/friends/bob").set({ friendUid: "bob", requestId: "req1" });
    await db.doc("users/bob/friends/alice").set({ friendUid: "alice", requestId: "req1" });
    await db.doc("users/alice/posts/p1").set({
      postId: "p1",
      authorUid: "alice",
      status: "published",
      createdAtMillis: 1000,
    });
    await db.doc("users/alice/posts/pDeleted").set({
      postId: "pDeleted",
      authorUid: "alice",
      status: "deleted",
      createdAtMillis: 900,
    });
    await db.doc("conversations/alice_bob").set({ memberUids: ["alice", "bob"] });
    await db.doc("conversations/alice_bob/messages/m1").set({
      senderUid: "alice",
      text: "Secret message",
      createdAtMillis: 1000,
    });
  });
});

describe("K2 / QAS2 Firestore Security Rules", () => {
  test("unauthenticated user cannot read posts, profiles, or messages", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(anonDb.doc("users/alice/posts/p1").get());
    await assertFails(anonDb.doc("profileSearch/alice").get());
    await assertFails(anonDb.doc("conversations/alice_bob/messages/m1").get());
  });

  test("friend Bob can read Alice published post; stranger Eve cannot", async () => {
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    await assertSucceeds(bobDb.doc("users/alice/posts/p1").get());
    await assertFails(eveDb.doc("users/alice/posts/p1").get());
    // Deleted post cannot be read even by friend
    await assertFails(bobDb.doc("users/alice/posts/pDeleted").get());
  });

  test("client cannot write directly to posts or publishOperations (AD11)", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    await assertFails(
      aliceDb.doc("users/alice/posts/p2").set({
        postId: "p2",
        authorUid: "alice",
        status: "published",
      })
    );
    await assertFails(
      aliceDb.doc("users/alice/publishOperations/op1").set({
        state: "COMMITTED",
      })
    );
  });

  test("chat messages restricted strictly to 2 conversation members", async () => {
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    await assertSucceeds(bobDb.doc("conversations/alice_bob/messages/m1").get());
    await assertFails(eveDb.doc("conversations/alice_bob/messages/m1").get());
    await assertFails(
      eveDb.doc("conversations/alice_bob/messages/m2").set({
        senderUid: "eve",
        text: "Injected",
      })
    );
    // Spoofed senderUid rejected
    await assertFails(
      bobDb.doc("conversations/alice_bob/messages/m3").set({
        senderUid: "alice",
        text: "Spoof",
      })
    );
  });

  test("unfriending immediately revokes post read permission", async () => {
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    await assertSucceeds(bobDb.doc("users/alice/posts/p1").get());

    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    await assertSucceeds(aliceDb.doc("users/alice/friends/bob").delete());
    await assertFails(bobDb.doc("users/alice/posts/p1").get());
  });
});
