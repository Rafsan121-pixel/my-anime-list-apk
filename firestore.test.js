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

// 1. Unauthenticated checks
test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("chat_rooms").doc("general").collection("messages").get()
  );
  await assertFails(
    unauthDb.collection("community_boards").doc("global").collection("suggestions").get()
  );
  await assertFails(unauthDb.collection("suggestion_votes").get());
});

// 2. /users/{userId} owner isolation & partial updates
test("Users collection: owner create/partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Otaku",
      bio: "Sci-fi & dark fantasy fan",
      favoriteGenres: "Action, Seinen",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "AlicePrime",
      updatedAt: updated,
    })
  );

  // Reject cross-user read/write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: updated,
    })
  );
  await assertFails(aliceDb.collection("users").get());

  // Reject ghost field / @DocumentId id injection / future timestamp
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// 3. /chat_rooms/{roomId}/messages/{messageId}
test("Chat messages: room allowlist, Kotlin query, author rules & immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc("general").collection("messages").doc("msg_1").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "Alice",
      text: "Just finished Attack on Titan final season!",
      animeRefTitle: "Attack on Titan",
      createdAt: now,
    })
  );

  // Mirrors ChatRepository query: orderBy("createdAt", "desc").limit(100)
  await assertSucceeds(
    bobDb
      .collection("chat_rooms")
      .doc("general")
      .collection("messages")
      .orderBy("createdAt", "desc")
      .limit(100)
      .get()
  );

  // Reject non-allowlisted roomId
  await assertFails(
    aliceDb.collection("chat_rooms").doc("private_admin").collection("messages").doc("msg_x").set({
      roomId: "private_admin",
      authorId: ALICE_UID,
      authorName: "Alice",
      text: "Sneaky room",
      createdAt: now,
    })
  );

  // Reject impersonation
  await assertFails(
    bobDb.collection("chat_rooms").doc("general").collection("messages").doc("msg_2").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "Alice",
      text: "Fake Alice message",
      createdAt: now,
    })
  );

  // Reject message update (immutable) and cross-user delete
  await assertFails(
    aliceDb.collection("chat_rooms").doc("general").collection("messages").doc("msg_1").update({
      text: "Edited",
    })
  );
  await assertFails(
    bobDb.collection("chat_rooms").doc("general").collection("messages").doc("msg_1").delete()
  );

  // Reject oversized text > 500
  await assertFails(
    bobDb.collection("chat_rooms").doc("general").collection("messages").doc("msg_long").set({
      roomId: "general",
      authorId: BOB_UID,
      authorName: "Bob",
      text: "a".repeat(501),
      createdAt: now,
    })
  );

  // Author can delete own message
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc("general").collection("messages").doc("msg_1").delete()
  );
});

// 4. /community_boards/global/suggestions & /suggestion_votes
test("Anime suggestions: create, query, edit, and atomic upvote/unvote batches", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const suggRefAlice = aliceDb
    .collection("community_boards")
    .doc("global")
    .collection("suggestions")
    .doc("sugg_1");
  const suggRefBob = bobDb
    .collection("community_boards")
    .doc("global")
    .collection("suggestions")
    .doc("sugg_1");

  // Author creates suggestion with voteCount = 0
  await assertSucceeds(
    suggRefAlice.set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "Frieren: Beyond Journey's End",
      mediaType: "ANIME",
      genreTags: "Fantasy, Adventure",
      pitch: "Stunning animation, emotional pacing, and unforgettable soundtrack.",
      releaseHint: "28 eps • S2 Coming Soon",
      voteCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot create with fake initial voteCount or invalid mediaType
  await assertFails(
    aliceDb
      .collection("community_boards")
      .doc("global")
      .collection("suggestions")
      .doc("sugg_bad_votes")
      .set({
        authorId: ALICE_UID,
        authorName: "Alice",
        title: "Rigged Anime",
        mediaType: "ANIME",
        genreTags: "Action",
        pitch: "Pre-boosted",
        voteCount: 5,
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertFails(
    aliceDb
      .collection("community_boards")
      .doc("global")
      .collection("suggestions")
      .doc("sugg_bad_type")
      .set({
        authorId: ALICE_UID,
        authorName: "Alice",
        title: "Bad Media Type",
        mediaType: "MANGA",
        genreTags: "Action",
        pitch: "Invalid enum",
        voteCount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Mirrors repository query
  await assertSucceeds(
    bobDb
      .collection("community_boards")
      .doc("global")
      .collection("suggestions")
      .orderBy("createdAt", "desc")
      .limit(100)
      .get()
  );

  // Author edits suggestion metadata cleanly
  await assertSucceeds(
    suggRefAlice.update({
      title: "Frieren: Beyond Journey's End",
      pitch: "Must-watch fantasy masterpiece with quiet character growth.",
      updatedAt: updated,
    })
  );

  // Non-author cannot edit suggestion text
  await assertFails(
    suggRefBob.update({
      pitch: "Vandalized pitch",
      updatedAt: updated,
    })
  );

  // Non-atomic voteCount inflation without vote doc MUST fail
  await assertFails(
    suggRefBob.update({
      voteCount: 1,
      updatedAt: updated,
    })
  );

  // Atomic upvote batch by Bob succeeds
  const bobVoteRef = bobDb.collection("suggestion_votes").doc(`sugg_1_${BOB_UID}`);
  const upvoteBatch = bobDb.batch();
  upvoteBatch.set(bobVoteRef, {
    userId: BOB_UID,
    suggestionId: "sugg_1",
    createdAt: updated,
  });
  upvoteBatch.update(suggRefBob, {
    voteCount: 1,
    updatedAt: updated,
  });
  await assertSucceeds(upvoteBatch.commit());

  // Owner-scoped query on suggestion_votes succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("suggestion_votes").where("userId", "==", BOB_UID).get()
  );
  await assertFails(bobDb.collection("suggestion_votes").get());

  // Atomic unvote batch by Bob succeeds
  const unvoteBatch = bobDb.batch();
  unvoteBatch.delete(bobVoteRef);
  unvoteBatch.update(suggRefBob, {
    voteCount: 0,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(unvoteBatch.commit());

  // Non-author delete fails; author delete succeeds
  await assertFails(suggRefBob.delete());
  await assertSucceeds(suggRefAlice.delete());
});
