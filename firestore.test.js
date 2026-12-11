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

  // Admin can list all updates including drafts
  await assertSucceeds(adminDb.collection("library_updates").get());
});

test("App Config & Remote Quiz Questions: signed-in users can read; only admins can write", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerAdminDb = testEnv
    .authenticatedContext("owner_uid_001", {
      email: "skandar.Iraqi@gmail.com",
      email_verified: true,
    })
    .firestore();

  const validConfig = {
    announcementActive: true,
    announcementTitle: "موسم العشر الأواخر",
    announcementBody: "اغتنموا ليالي العشر بالقيام وتلاوة القرآن.",
    announcementBadge: "موسم طاعة",
    announcementLinkUrl: "",
    maintenanceNotice: "",
    enableQuizGame: true,
    enableHifzStudio: true,
    enableZakatSeasons: true,
    enableCardStudio: true,
    minRecommendedVersion: "1.0",
    updatedBy: "skandar.Iraqi@gmail.com",
    updatedAt: ts,
  };

  // Regular user cannot write app_config
  await assertFails(aliceDb.collection("app_config").doc("global").set(validConfig));

  // Verified owner admin can write /app_config/global
  await assertSucceeds(ownerAdminDb.collection("app_config").doc("global").set(validConfig));

  // Signed-in user can read /app_config/global, cannot list collection
  await assertSucceeds(aliceDb.collection("app_config").doc("global").get());
  await assertFails(aliceDb.collection("app_config").get());

  // Remote Quiz Question CRUD
  const validQuestion = {
    status: "published",
    category: "التوحيد والعقيدة",
    difficulty: "متوسط",
    question: "ما أعظم حق أوجبه الله على عباده؟",
    options: ["إفراده بالعبادة", "بر الوالدين", "صلة الرحم", "الصدقة"],
    correctIndex: 0,
    dalilExplanation: "حديث معاذ بن جبل المتفق عليه: حق الله على العباد أن يعبدوه ولا يشركوا به شيئاً.",
    createdAt: ts,
    updatedAt: ts,
  };

  // Non-admin cannot create quiz question
  await assertFails(aliceDb.collection("quiz_questions").doc("q_user_1").set(validQuestion));

  // Owner admin can create published quiz question
  await assertSucceeds(ownerAdminDb.collection("quiz_questions").doc("q_admin_1").set(validQuestion));

  // Signed-in user can query published quiz questions
  await assertSucceeds(
    aliceDb.collection("quiz_questions").where("status", "==", "published").get()
  );

  // Admin can delete quiz question
  await assertSucceeds(ownerAdminDb.collection("quiz_questions").doc("q_admin_1").delete());
});

test("Support Config & Support Methods: signed-in users can read published only; only admins can manage with HTTPS URL enforcement", async () => {
  const ts = new Date(Date.now() - 5000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerAdminDb = testEnv
    .authenticatedContext("owner_uid_001", {
      email: "skandar.Iraqi@gmail.com",
      email_verified: true,
    })
    .firestore();

  const validSupportConfig = {
    enabled: true,
    headline: "ساهم في استمرارية سَدْف",
    message: "تطبيق سَدْف مجاني بالكامل وخالٍ من الإعلانات. مساهمتك الاختيارية تدعم الخوادم والتطوير المستمر.",
    transparencyNote: "جميع ميزات التطبيق مجانية ومتاحة للجميع دون استثناء.",
    contactEmail: "skandar.iraqi@gmail.com",
    updatedBy: "skandar.Iraqi@gmail.com",
    updatedAt: ts,
  };

  // Unauthenticated & regular user cannot write support config
  await assertFails(unauthDb.collection("app_config").doc("support").get());
  await assertFails(aliceDb.collection("app_config").doc("support").set(validSupportConfig));

  // Admin writes support config; signed-in user reads it
  await assertSucceeds(ownerAdminDb.collection("app_config").doc("support").set(validSupportConfig));
  await assertSucceeds(aliceDb.collection("app_config").doc("support").get());

  const validWalletMethod = {
    status: "published",
    title: "زين كاش العراق (ZainCash)",
    methodType: "wallet",
    accountHolder: "إدارة تطبيق سَدْف",
    accountNumber: "07800000000",
    paymentUrl: "",
    instructions: "تحويل مباشر عبر تطبيق زين كاش.",
    sortOrder: 1,
    createdAt: ts,
    updatedAt: ts,
  };

  const validLinkMethod = {
    status: "draft",
    title: "PayPal",
    methodType: "link",
    accountHolder: "Sadaf Support",
    accountNumber: "",
    paymentUrl: "https://paypal.me/example",
    instructions: "دعم مباشر عبر رابط بايبال الآمن.",
    sortOrder: 2,
    createdAt: ts,
    updatedAt: ts,
  };

  // Regular user cannot create or tamper with support methods
  await assertFails(aliceDb.collection("support_methods").doc("m_hack").set(validWalletMethod));

  // Unsafe non-HTTPS scheme rejected even for admin
  await assertFails(
    ownerAdminDb.collection("support_methods").doc("m_bad_url").set({
      ...validLinkMethod,
      paymentUrl: "javascript:alert(1)",
    })
  );
  await assertFails(
    ownerAdminDb.collection("support_methods").doc("m_http_url").set({
      ...validLinkMethod,
      paymentUrl: "http://insecure.example.com",
    })
  );

  // Admin creates published + draft methods
  await assertSucceeds(ownerAdminDb.collection("support_methods").doc("m_zain").set(validWalletMethod));
  await assertSucceeds(ownerAdminDb.collection("support_methods").doc("m_pp").set(validLinkMethod));

  // Signed-in user can query published only, cannot read draft or list unfiltered
  await assertSucceeds(
    aliceDb.collection("support_methods").where("status", "==", "published").get()
  );
  await assertFails(aliceDb.collection("support_methods").get());
  await assertFails(aliceDb.collection("support_methods").doc("m_pp").get());

  // Admin can list all and delete
  await assertSucceeds(ownerAdminDb.collection("support_methods").get());
  await assertSucceeds(ownerAdminDb.collection("support_methods").doc("m_pp").delete());
});

test("Cloud Dawah Cards & Extended App Config: published read only for users; full CRUD for admins", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerAdminDb = testEnv
    .authenticatedContext("owner_uid_001", {
      email: "skandar.iraqi@gmail.com",
      email_verified: true,
    })
    .firestore();

  // Extended /app_config/global payload with dailyWisdomMessage & new flags
  await assertSucceeds(
    ownerAdminDb.collection("app_config").doc("global").set({
      announcementActive: false,
      announcementTitle: "",
      announcementBody: "",
      announcementBadge: "سَدْف",
      announcementLinkUrl: "",
      maintenanceNotice: "",
      dailyWisdomMessage: "من لزم الاستغفار جعل الله له من كل هم فرجاً.",
      enableQuizGame: true,
      enableHifzStudio: true,
      enableZakatSeasons: true,
      enableCardStudio: true,
      enableMosqueFinder: true,
      enableSupportPage: true,
      minRecommendedVersion: "1.1",
      updatedBy: "skandar.iraqi@gmail.com",
      updatedAt: ts,
    })
  );

  // Unknown ghost field in /app_config/global still rejected
  await assertFails(
    ownerAdminDb.collection("app_config").doc("global").set({
      announcementActive: false,
      announcementTitle: "",
      announcementBody: "",
      announcementBadge: "سَدْف",
      announcementLinkUrl: "",
      maintenanceNotice: "",
      enableQuizGame: true,
      enableHifzStudio: true,
      enableZakatSeasons: true,
      enableCardStudio: true,
      minRecommendedVersion: "1.1",
      updatedBy: "skandar.iraqi@gmail.com",
      updatedAt: ts,
      ghostField: "bad",
    })
  );

  const pubCard = {
    status: "published",
    category: "قرآن كريم",
    title: "طمأنينة القلب",
    arabicText: "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
    sourceRef: "سورة الرعد: 28",
    themeId: "emerald",
    createdAt: ts,
    updatedAt: ts,
  };
  const draftCard = {
    ...pubCard,
    status: "draft",
    title: "مسودة بطاقة",
  };

  // Non-admin cannot create dawah card
  await assertFails(aliceDb.collection("dawah_cards").doc("c_hack").set(pubCard));

  // Invalid themeId rejected even for admin
  await assertFails(
    ownerAdminDb.collection("dawah_cards").doc("c_bad_theme").set({
      ...pubCard,
      themeId: "neon_invalid",
    })
  );

  // Admin creates published + draft cards
  await assertSucceeds(ownerAdminDb.collection("dawah_cards").doc("c_pub").set(pubCard));
  await assertSucceeds(ownerAdminDb.collection("dawah_cards").doc("c_draft").set(draftCard));

  // Signed-in user can query published cards only; cannot get draft or unfiltered list
  await assertSucceeds(
    aliceDb.collection("dawah_cards").where("status", "==", "published").get()
  );
  await assertFails(aliceDb.collection("dawah_cards").get());
  await assertFails(aliceDb.collection("dawah_cards").doc("c_draft").get());

  // Admin can update preserving createdAt, and delete
  await assertSucceeds(
    ownerAdminDb.collection("dawah_cards").doc("c_draft").update({
      status: "published",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(ownerAdminDb.collection("dawah_cards").doc("c_draft").delete());
});

test("Co-Admin Registry (/admins): strictly owner-admin can manage; delegated co-admins cannot escalate or modify admins", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const coAdminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const ownerAdminDb = testEnv
    .authenticatedContext("owner_uid_001", {
      email: "skandar.iraqi@gmail.com",
      email_verified: true,
    })
    .firestore();

  const coAdminPayload = {
    email: "helper@example.com",
    displayName: "المحرر العلمي",
    role: "admin",
    addedBy: "skandar.iraqi@gmail.com",
    createdAt: ts,
    updatedAt: ts,
  };

  // Regular user cannot self-promote to /admins
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set(coAdminPayload));

  // Owner admin can add a delegated co-admin and list /admins
  await assertSucceeds(ownerAdminDb.collection("admins").doc(ADMIN_UID).set(coAdminPayload));
  await assertSucceeds(ownerAdminDb.collection("admins").get());

  // Delegated co-admin can check own doc and publish content, but CANNOT list/add/delete /admins
  await assertSucceeds(coAdminDb.collection("admins").doc(ADMIN_UID).get());
  await assertSucceeds(
    coAdminDb.collection("dawah_cards").doc("c_by_coadmin").set({
      status: "published",
      category: "حديث شريف",
      title: "بطاقة من المشرف المساعد",
      arabicText: "الدين النصيحة",
      sourceRef: "صحيح مسلم",
      themeId: "gold",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(coAdminDb.collection("admins").get());
  await assertFails(coAdminDb.collection("admins").doc(BOB_UID).set(coAdminPayload));
  await assertFails(coAdminDb.collection("admins").doc(ADMIN_UID).delete());

  // Owner admin can revoke co-admin cleanly
  await assertSucceeds(ownerAdminDb.collection("admins").doc(ADMIN_UID).delete());
});

test("Worship Logs subcollection: owner CRUD succeeds; cross-user, bad dateKey & invalid enum fail", async () => {
  const ts = new Date(Date.now() - 2000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validLog = {
    dateKey: "2026-12-07",
    fajr: "CONGREGATION",
    dhuhr: "ON_TIME",
    asr: "ON_TIME",
    maghrib: "CONGREGATION",
    isha: "ON_TIME",
    sunnahRawatibCount: 12,
    duhaDone: true,
    witrDone: true,
    fastingType: "MON_THU",
    updatedAt: ts,
  };

  // Unauthenticated denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("worship_logs").doc("2026-12-07").set(validLog)
  );

  // Owner create & list succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("worship_logs").doc("2026-12-07").set(validLog)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("worship_logs").get()
  );

  // Owner merge update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("worship_logs").doc("2026-12-07").set(
      { ...validLog, asr: "CONGREGATION", updatedAt: new Date(Date.now() - 1000) },
      { merge: true }
    )
  );

  // Invalid rawatib count (>12) & mismatched dateKey rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("worship_logs").doc("2026-12-07").set({
      ...validLog,
      sunnahRawatibCount: 20,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("worship_logs").doc("2026-12-08").set(validLog)
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("worship_logs").doc("2026-12-07").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("worship_logs").doc("2026-12-07").delete()
  );
});

test("Group Khatmah Circles: create, invite-code join, Juz claim/complete succeed; immutable tampering & non-creator delete fail", async () => {
  const ts = new Date(Date.now() - 4000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validCircle = {
    title: "ختمة عائلة آل عمر",
    inviteCode: "SDF42K",
    creatorUid: ALICE_UID,
    creatorName: "أحمد",
    memberUids: [ALICE_UID],
    juzAssignments: {},
    completedCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };

  // Unauthenticated denied
  await assertFails(unauthDb.collection("khatmah_circles").get());

  // Spoofed creatorUid rejected
  await assertFails(
    bobDb.collection("khatmah_circles").doc("cir_spoof").set(validCircle)
  );

  // Alice creates circle
  await assertSucceeds(
    aliceDb.collection("khatmah_circles").doc("cir_1").set(validCircle)
  );

  // Bob queries by inviteCode and joins + claims Juz 1
  await assertSucceeds(
    bobDb.collection("khatmah_circles").where("inviteCode", "==", "SDF42K").limit(1).get()
  );
  await assertSucceeds(
    bobDb.collection("khatmah_circles").doc("cir_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("khatmah_circles").doc("cir_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      juzAssignments: { "1": `${BOB_UID}|بلال|COMPLETED` },
      completedCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable inviteCode/creatorUid change rejected
  await assertFails(
    bobDb.collection("khatmah_circles").doc("cir_1").update({
      inviteCode: "HACK99",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-creator Bob cannot delete; creator Alice can delete
  await assertFails(bobDb.collection("khatmah_circles").doc("cir_1").delete());
  await assertSucceeds(aliceDb.collection("khatmah_circles").doc("cir_1").delete());
});

test("Feedback Tickets, Admin Broadcasts & Release Notes: strict user/admin boundaries enforced", async () => {
  const ts = new Date(Date.now() - 4000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ownerAdminDb = testEnv
    .authenticatedContext("owner_uid_001", {
      email: "skandar.iraqi@gmail.com",
      email_verified: true,
    })
    .firestore();

  // 1. Feedback Tickets
  const validTicket = {
    userId: ALICE_UID,
    userName: "أحمد",
    userEmail: "alice@example.com",
    category: "تصحيح نص",
    message: "يرجى مراجعة تشكيل كلمة في درس الفقه الميسر.",
    status: "NEW",
    adminReply: "",
    createdAt: ts,
    updatedAt: ts,
  };

  // Unauthenticated or pre-resolved ticket denied
  await assertFails(unauthDb.collection("feedback_tickets").doc("t_unauth").set(validTicket));
  await assertFails(
    aliceDb.collection("feedback_tickets").doc("t_fake_resolved").set({
      ...validTicket,
      status: "RESOLVED",
    })
  );

  // Alice creates ticket and queries her own tickets
  await assertSucceeds(aliceDb.collection("feedback_tickets").doc("t_1").set(validTicket));
  await assertSucceeds(
    aliceDb.collection("feedback_tickets").where("userId", "==", ALICE_UID).get()
  );

  // Bob cannot read Alice's ticket or list all tickets; Alice cannot self-reply
  await assertFails(bobDb.collection("feedback_tickets").doc("t_1").get());
  await assertFails(bobDb.collection("feedback_tickets").get());
  await assertFails(
    aliceDb.collection("feedback_tickets").doc("t_1").update({
      status: "RESOLVED",
      adminReply: "رد مزيف",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner admin can list all tickets, reply, and delete
  await assertSucceeds(ownerAdminDb.collection("feedback_tickets").get());
  await assertSucceeds(
    ownerAdminDb.collection("feedback_tickets").doc("t_1").update({
      status: "RESOLVED",
      adminReply: "جزاك الله خيراً، تم التدقيق والتصحيح.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(ownerAdminDb.collection("feedback_tickets").doc("t_1").delete());

  // 2. Admin Broadcasts
  const validBroadcast = {
    title: "تنبيه ليلة القدر والعشر الأواخر",
    body: "اغتنموا هذه الليالي المباركة بالقيام والقرآن والدعاء.",
    seasonTag: "العشر الأواخر",
    published: true,
    createdBy: "skandar.iraqi@gmail.com",
    createdAt: ts,
  };

  // Non-admin cannot publish broadcast
  await assertFails(aliceDb.collection("admin_broadcasts").doc("b_hack").set(validBroadcast));

  // Admin publishes broadcast & draft broadcast
  await assertSucceeds(ownerAdminDb.collection("admin_broadcasts").doc("b_pub").set(validBroadcast));
  await assertSucceeds(
    ownerAdminDb.collection("admin_broadcasts").doc("b_draft").set({
      ...validBroadcast,
      published: false,
    })
  );

  // Signed-in user can query published broadcasts only; cannot read draft or unfiltered list
  await assertSucceeds(
    aliceDb.collection("admin_broadcasts").where("published", "==", true).get()
  );
  await assertFails(aliceDb.collection("admin_broadcasts").get());
  await assertFails(aliceDb.collection("admin_broadcasts").doc("b_draft").get());

  // 3. What's New Release Notes (/app_config/release_notes)
  const validReleaseNotes = {
    versionName: "2.5",
    title: "تحديث سَدْف الكبير",
    highlights: ["الختمات الجماعية للعائلة", "متابع العبادات والصيام", "مؤقت نوم الصوت"],
    published: true,
    updatedBy: "skandar.iraqi@gmail.com",
    updatedAt: ts,
  };

  await assertFails(aliceDb.collection("app_config").doc("release_notes").set(validReleaseNotes));
  await assertSucceeds(ownerAdminDb.collection("app_config").doc("release_notes").set(validReleaseNotes));
  await assertSucceeds(aliceDb.collection("app_config").doc("release_notes").get());
});

test("AppTelemetry (/app_telemetry/{userId}) and expanded app_config feature flags rules", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ownerAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "skandar.iraqi@gmail.com",
      email_verified: true,
    })
    .firestore();

  const firstTs = new Date(Date.now() - 10000);
  const laterTs = new Date(Date.now() - 1000);

  const aliceTelemetry = {
    userId: ALICE_UID,
    appVersion: "1.3.0",
    versionCode: 4,
    androidSdk: 35,
    deviceModel: "Samsung SM-S918B",
    countryCode: "IQ",
    sessionsCount: 1,
    lastActiveDateKey: "2026-12-11",
    firstSeenAt: firstTs,
    lastSeenAt: firstTs,
  };

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("app_telemetry").doc(ALICE_UID).set(aliceTelemetry));
  await assertFails(unauthDb.collection("app_telemetry").get());

  // Cross-user creation or fake initial session count denied
  await assertFails(bobDb.collection("app_telemetry").doc(ALICE_UID).set(aliceTelemetry));
  await assertFails(
    aliceDb.collection("app_telemetry").doc(ALICE_UID).set({
      ...aliceTelemetry,
      sessionsCount: 99,
    })
  );

  // Valid first heartbeat create by owner succeeds
  await assertSucceeds(aliceDb.collection("app_telemetry").doc(ALICE_UID).set(aliceTelemetry));
  await assertSucceeds(aliceDb.collection("app_telemetry").doc(ALICE_UID).get());

  // Valid partial session update succeeds
  await assertSucceeds(
    aliceDb.collection("app_telemetry").doc(ALICE_UID).update({
      appVersion: "1.3.0",
      versionCode: 4,
      androidSdk: 35,
      deviceModel: "Samsung SM-S918B",
      countryCode: "IQ",
      sessionsCount: 2,
      lastActiveDateKey: "2026-12-11",
      lastSeenAt: laterTs,
    })
  );

  // Tampering with immutable firstSeenAt or inflating sessionsCount fails
  await assertFails(
    aliceDb.collection("app_telemetry").doc(ALICE_UID).update({
      firstSeenAt: laterTs,
      lastSeenAt: laterTs,
    })
  );
  await assertFails(
    aliceDb.collection("app_telemetry").doc(ALICE_UID).update({
      sessionsCount: 500,
      lastSeenAt: laterTs,
    })
  );

  // Regular users cannot read other users' telemetry or list the collection
  await assertFails(bobDb.collection("app_telemetry").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("app_telemetry").get());
  await assertFails(bobDb.collection("app_telemetry").get());

  // Verified admin can list and read all telemetry records
  await assertSucceeds(ownerAdminDb.collection("app_telemetry").get());
  await assertSucceeds(ownerAdminDb.collection("app_telemetry").doc(ALICE_UID).get());

  // Expanded app_config/global with all 12 feature flags succeeds for admin
  await assertSucceeds(
    ownerAdminDb.collection("app_config").doc("global").set({
      announcementActive: true,
      announcementTitle: "تحديث سَدْف الجديد",
      announcementBody: "أضفنا الشرح المنهجي للتجويد ولوحة إحصائيات الإدارة.",
      announcementBadge: "تحديث",
      announcementLinkUrl: "https://skandariraqi.github.io/app-fon/",
      maintenanceNotice: "",
      dailyWisdomMessage: "خيركم من تعلم القرآن وعلمه",
      enableQuizGame: true,
      enableHifzStudio: true,
      enableZakatSeasons: true,
      enableCardStudio: true,
      enableMosqueFinder: true,
      enableSupportPage: true,
      enableTajweedCoach: true,
      enableMaherVoice: true,
      enableHijriCalendar: true,
      enableKhatmahCircles: true,
      enableLearningPaths: true,
      enableWorshipTracker: true,
      minRecommendedVersion: "1.3.0",
      updatedBy: "skandar.iraqi@gmail.com",
      updatedAt: laterTs,
    })
  );
});



