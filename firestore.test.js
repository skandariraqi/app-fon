const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "أحمد",
    khatmahDays: 30,
    khatmahPagesRead: 12,
    mushafReadPages: [1, 2, 3],
    mushafBookmarks: ["khatmah|فاصل الختمة|emerald|12|2|البقرة|75|2026/12/06"],
    savedLibraryIds: ["aq_usul_thalathah"],
    quizXp: 240,
    quizHighScore: 180,
    quizBestStreak: 5,
    quizGamesPlayed: 3,
    tasbihLifetimeCount: 330,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validReflectionPayload(uid, ts) {
  return {
    userId: uid,
    sourceType: "AYAH",
    referenceTitle: "سورة الكهف • آية 10",
    surahId: 18,
    ayahNumber: 10,
    pageNumber: 294,
    noteText: "الدعاء بالرحمة والرشاد مفتاح الثبات عند الفتن.",
    tag: "تدبر",
    createdAt: ts,
    updatedAt: ts,
  };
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("reflections").get()
  );
  await assertFails(
    unauthDb.collection("library_updates").where("status", "==", "published").get()
  );
});

test("UserSyncProfile: owner create & partial update succeed; ghost field, future timestamp & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Valid partial update preserving createdAt & userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      khatmahPagesRead: 20,
      quizXp: 350,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt change rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field / privilege escalation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      quizXp: 400,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      quizXp: 999999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Tadabbur Reflections subcollection: owner CRUD & list succeed; cross-user & @DocumentId 'id' payload fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Owner create (no `id` key in map, matching @DocumentId)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reflections")
      .doc("ref_1")
      .set(validReflectionPayload(ALICE_UID, created))
  );

  // Owner list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reflections").get()
  );

  // Owner partial update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reflections")
      .doc("ref_1")
      .update({
        noteText: "تحديث الخاطرة التدبرية مع العمل بالآية.",
        tag: "عمل بالآية",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Extra `id` key rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reflections")
      .doc("ref_2")
      .set({
        id: "ref_2",
        ...validReflectionPayload(ALICE_UID, created),
      })
  );

  // Invalid sourceType rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reflections")
      .doc("ref_3")
      .set({
        ...validReflectionPayload(ALICE_UID, created),
        sourceType: "UNKNOWN",
      })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("reflections").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reflections")
      .doc("ref_1")
      .delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("reflections")
      .doc("ref_1")
      .delete()
  );
});

test("Library Updates: signed-in users can query published updates only; only admins can write", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({ role: "admin" });
    await db.collection("library_updates").doc("upd_pub").set({
      status: "published",
      category: "فتاوى معاصرة",
      title: "حكم الزكاة في المحافظ الإلكترونية",
      summary: "تجب الزكاة في الأرصدة الإلكترونية إذا بلغت النصاب وحال عليها الحول.",
      body: "الأرصدة الرقمية المودعة في المحافظ الإلكترونية تأخذ حكم النقود...",
      dalil: "قوله تعالى: ﴿وَآتُوا الزَّكَاةَ﴾",
      sourceRef: "قرارات المجامع الفقهية المعاصرة",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("library_updates").doc("upd_draft").set({
      status: "draft",
      category: "الفقه",
      title: "مسودة تحت المراجعة",
      summary: "مسودة",
      body: "مسودة علمية",
      dalil: "",
      sourceRef: "لجنة المراجعة",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Filtered query for published updates succeeds
  await assertSucceeds(
    aliceDb.collection("library_updates").where("status", "==", "published").get()
  );

  // Unfiltered list or draft get fails
  await assertFails(aliceDb.collection("library_updates").get());
  await assertFails(aliceDb.collection("library_updates").doc("upd_draft").get());

  // Non-admin write fails
  await assertFails(
    aliceDb.collection("library_updates").doc("upd_hack").set({
      status: "published",
      category: "الفقه",
      title: "محاولة حقن",
      summary: "اختبار",
      body: "محتوى غير موثق",
      dalil: "",
      sourceRef: "مجهول",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin create succeeds
  await assertSucceeds(
    adminDb.collection("library_updates").doc("upd_admin_1").set({
      status: "published",
      category: "التوحيد",
      title: "فائدة في شروط لا إله إلا الله",
      summary: "بيان الشروط السبعة المقررة عند أهل السنة.",
      body: "العلم واليقين والقبول والانقياد والصدق والإخلاص والمحبة.",
      dalil: "﴿فَاعْلَمْ أَنَّهُ لَا إِلَهَ إِلَّا اللَّهُ﴾",
      sourceRef: "مختصر معارج القبول",
      createdAt: created,
      updatedAt: created,
    })
  );
});
