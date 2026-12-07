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
  const stPort = Number(process.env.STORAGE_EMULATOR_PORT ?? 9199);
  testEnv = await initializeTestEnvironment({
    projectId: "btl-adrnc-b06ae",
    firestore: {
      rules: fs.readFileSync(path.resolve(__dirname, "../firestore.rules"), "utf8"),
      host: "127.0.0.1",
      port: fsPort,
    },
    storage: {
      rules: fs.readFileSync(path.resolve(__dirname, "../storage.rules"), "utf8"),
      host: "127.0.0.1",
      port: stPort,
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
  await testEnv.clearStorage();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc("users/alice/friends/bob").set({ friendUid: "bob", requestId: "req1" });
    await db.doc("users/alice/posts/p1").set({
      postId: "p1",
      authorUid: "alice",
      status: "published",
    });
    const bucket = ctx.storage().ref("users/alice/posts/p1/image");
    await bucket.put(Buffer.from([0xff, 0xd8, 0xff, 0xe0]), { contentType: "image/jpeg" });
  });
});

describe("K2 Storage Security Rules (<= 2 Firestore lookups)", () => {
  test("friend Bob can read published post image; stranger Eve cannot", async () => {
    const bobStorage = testEnv.authenticatedContext("bob").storage();
    const eveStorage = testEnv.authenticatedContext("eve").storage();

    await assertSucceeds(bobStorage.ref("users/alice/posts/p1/image").getDownloadURL());
    await assertFails(eveStorage.ref("users/alice/posts/p1/image").getDownloadURL());
  });

  test("client can create new post image under own UID but cannot overwrite or delete", async () => {
    const aliceStorage = testEnv.authenticatedContext("alice").storage();
    const newRef = aliceStorage.ref("users/alice/posts/pNew/image");
    await assertSucceeds(
      newRef.put(Buffer.from([0xff, 0xd8, 0xff, 0xe0]), { contentType: "image/jpeg" }).then()
    );

    // Overwrite forbidden
    await assertFails(
      aliceStorage
        .ref("users/alice/posts/p1/image")
        .put(Buffer.from([0xff, 0xd8, 0xff, 0xe0]), { contentType: "image/jpeg" })
        .then()
    );
    // Delete forbidden
    await assertFails(aliceStorage.ref("users/alice/posts/p1/image").delete());
  });
});
