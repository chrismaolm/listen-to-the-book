const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_reader_01";
const BOB_UID = "bob_reader_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function validBookPayload(uid, nowMinusMs = 2000) {
  const ts = new Date(Date.now() - nowMinusMs);
  return {
    userId: uid,
    title: "道德经（精选诵读本）",
    author: "老子",
    format: "TXT",
    totalChapters: 4,
    currentChapterIndex: 0,
    currentParagraphIndex: 0,
    progressPercent: 0.0,
    currentChapterTitle: "第一章 · 道可道",
    hasCover: false,
    fileHash: "abc123def4567890",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBookmarkPayload(uid, bookId, nowMinusMs = 2000) {
  const ts = new Date(Date.now() - nowMinusMs);
  return {
    userId: uid,
    bookId,
    bookTitle: "道德经（精选诵读本）",
    chapterIndex: 1,
    chapterTitle: "第二章 · 天下皆知美之为美",
    paragraphIndex: 2,
    excerpt: "是以圣人处无为之事，行不言之教。",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validNotePayload(uid, bookId, nowMinusMs = 2000) {
  const ts = new Date(Date.now() - nowMinusMs);
  return {
    userId: uid,
    bookId,
    bookTitle: "道德经（精选诵读本）",
    chapterIndex: 2,
    chapterTitle: "第八章 · 上善若水",
    paragraphIndex: 0,
    highlightedText: "上善若水。水善利万物而不争，处众人之所恶，故几于道。",
    noteContent: "以水喻道，柔弱胜刚强。",
    highlightColor: "AMBER",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("books")
      .doc("book_abc123")
      .set(validBookPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
});

test("Authenticated owner: BookSync create, progress update, list, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bookRef = aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_abc123");

  await assertSucceeds(bookRef.set(validBookPayload(ALICE_UID, 5000)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("books").get());

  // Mirror CloudLibraryRepository.syncReadingProgress partial update
  await assertSucceeds(
    bookRef.update({
      currentChapterIndex: 2,
      currentParagraphIndex: 1,
      progressPercent: 0.65,
      currentChapterTitle: "第八章 · 上善若水",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    bookRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable createdAt or fileHash
  await assertFails(
    bookRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    bookRef.update({
      progressPercent: 0.9,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(bookRef.delete());
});

test("Authenticated owner: Bookmark create, query, and delete succeed; invalid bookId fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bmCol = aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks");

  await assertSucceeds(bmCol.doc("bm_book_abc123_1_2").set(validBookmarkPayload(ALICE_UID, "book_abc123")));
  await assertSucceeds(bmCol.get());
  await assertSucceeds(bmCol.where("bookId", "==", "book_abc123").get());

  // Reject @DocumentId "id" leaked inside payload
  await assertFails(
    bmCol.doc("bm_extra").set({
      id: "bm_extra",
      ...validBookmarkPayload(ALICE_UID, "book_abc123"),
    })
  );

  await assertSucceeds(bmCol.doc("bm_book_abc123_1_2").delete());
});

test("Authenticated owner: HighlightNote create, edit, filter, and delete succeed; invalid color rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesCol = aliceDb.collection("users").doc(ALICE_UID).collection("notes");
  const noteRef = notesCol.doc("note_book_abc123_2_0");

  await assertSucceeds(noteRef.set(validNotePayload(ALICE_UID, "book_abc123", 5000)));
  await assertSucceeds(notesCol.get());

  // Mirror CloudLibraryRepository.saveHighlightNote partial update
  await assertSucceeds(
    noteRef.update({
      highlightedText: "上善若水。水善利万物而不争。",
      noteContent: "更新后的批注内容",
      highlightColor: "SAGE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid highlightColor enum
  await assertFails(
    noteRef.update({
      highlightColor: "PURPLE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(noteRef.delete());
});

test("Cross-user isolation: Bob cannot read, write, or delete Alice's books, bookmarks, or notes", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("books").doc("book_abc123").set(validBookPayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set(validBookmarkPayload(ALICE_UID, "book_abc123"));
    await db.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set(validNotePayload(ALICE_UID, "book_abc123"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("books").doc("book_abc123").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("books").doc("book_abc123").update({
      progressPercent: 1.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").get());
});
