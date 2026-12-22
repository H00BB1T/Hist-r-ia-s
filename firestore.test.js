const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_parent_123";
const BOB_UID = "bob_parent_456";
const ADMIN_EMAIL = "guilhermemedeiros119@gmail.com";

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

function buildUserAccountPayload(uid, now) {
  return {
    userId: uid,
    displayName: "Família Alice",
    email: "alice@example.com",
    planTier: "FREE",
    weeklyStoriesUsed: 0,
    weeklyImagesUsed: 0,
    weeklyNarrationsUsed: 0,
    weeklyExportsUsed: 0,
    extraImageCredits: 0,
    weekResetEpochMs: Date.now(),
    allowCommunityPublishing: true,
    allowChildPublicBrowsing: true,
    lgpdConsentAccepted: true,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_stories").where("moderationStatus", "==", "APPROVED").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildUserAccountPayload(ALICE_UID, now)));
});

test("User account isolation: owner can create/update, cross-user PII read/write denied", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(buildUserAccountPayload(ALICE_UID, now)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyStoriesUsed: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & immutable createdAt tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user PII access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ planTier: "PREMIUM_PLUS", updatedAt: now }));
});

test("Child profiles and private stories are isolated to guardian owner", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("children").doc("child_1").set({
      userId: ALICE_UID,
      name: "Luna",
      ageGroup: "AGE_6_8",
      avatarColor: "#3D3483",
      favoriteGenre: "Fantasia",
      safeModeStrict: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stories").doc("story_1").set({
      userId: ALICE_UID,
      childId: "child_1",
      title: "A Raposa e a Lua",
      summary: "Uma aventura mágica na floresta estrelada.",
      prompt: "Uma raposa curiosa que conversa com estrelas",
      ageGroup: "AGE_6_8",
      genre: "Fantasia",
      length: "SHORT",
      visualStyle: "Aquarela",
      characterNames: "Luna",
      moralTheme: "Amizade",
      chapters: ["Era uma vez uma pequena raposa chamada Luna."],
      imagePaths: [],
      published: false,
      publishedStoryId: "",
      favorite: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject storing @DocumentId `id` inside body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("stories").doc("story_2").set({
      id: "story_2",
      userId: ALICE_UID,
      childId: "child_1",
      title: "História Inválida",
      summary: "Teste",
      prompt: "Teste",
      ageGroup: "AGE_6_8",
      genre: "Fantasia",
      length: "SHORT",
      visualStyle: "Aquarela",
      characterNames: "",
      moralTheme: "",
      chapters: ["Capítulo 1"],
      imagePaths: [],
      published: false,
      publishedStoryId: "",
      favorite: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("children").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("stories").get());
});

test("Public community stories enforce moderation filter and reaction rules", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("public_stories").doc("pub_1").set({
      authorUid: ALICE_UID,
      authorLabel: "Família Alice",
      title: "O Dragão Gentil",
      summary: "Um dragão que assava pães doces.",
      prompt: "Dragão amigável padeiro",
      ageGroup: "AGE_3_5",
      genre: "Fantasia",
      visualStyle: "Ilustração infantil 2D",
      chapters: ["No alto da colina vivia um dragão padeiro."],
      likesCount: 0,
      favoritesCount: 0,
      ratingSum: 0,
      ratingCount: 0,
      moderationStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Aligned filtered query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("public_stories").where("moderationStatus", "==", "APPROVED").get());
  await assertFails(bobDb.collection("public_stories").get());

  // Bob can react and update counters, but cannot alter title or moderationStatus
  await assertSucceeds(
    bobDb.collection("public_stories").doc("pub_1").collection("reactions").doc(BOB_UID).set({
      userId: BOB_UID,
      liked: true,
      favorited: false,
      rating: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("public_stories").doc("pub_1").update({
      likesCount: 1,
      ratingSum: 5,
      ratingCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("public_stories").doc("pub_1").update({
      title: "Hackeado",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Reports & Admin security: spoofed admin email rejected, verified admin allowed", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("public_stories").doc("pub_2").set({
      authorUid: BOB_UID,
      authorLabel: "Família Bob",
      title: "História Teste",
      summary: "Resumo",
      prompt: "Prompt",
      ageGroup: "AGE_6_8",
      genre: "Aventura",
      visualStyle: "Aquarela",
      chapters: ["Capítulo 1"],
      likesCount: 0,
      favoritesCount: 0,
      ratingSum: 0,
      ratingCount: 0,
      moderationStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    });
  });

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      storyId: "pub_2",
      storyTitle: "História Teste",
      reason: "Conteúdo impróprio",
      details: "Verificação de linguagem",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed unverified admin email must fail
  await assertFails(
    spoofAdminDb.collection("reports").doc("rep_1").update({
      status: "REMOVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin succeeds
  await assertSucceeds(
    realAdminDb.collection("reports").doc("rep_1").update({
      status: "REMOVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Characters, sound_cues, and achievements are isolated to guardian owner and enforce schema", async () => {
  const now = new Date(Date.now() - 3000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const aliceCharRef = aliceDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_pipoca");
  const bobCharRef = bobDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_pipoca");
  await assertSucceeds(
    aliceCharRef.set({
      userId: ALICE_UID,
      name: "Pipoca",
      speciesOrRole: "Coelhinho explorador",
      appearance: "Pelinho amarelo e mochila vermelha",
      personality: "Curioso e gentil",
      catchphrase: "Orelhas atentas, lá vou eu!",
      createdAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceCharRef.update({ personality: "Corajoso", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceCharRef.update({ userId: BOB_UID, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_bad").set({
      userId: ALICE_UID,
      name: "Inválido",
      speciesOrRole: "",
      appearance: "",
      personality: "",
      catchphrase: "",
      createdAtEpochMs: Date.now(),
      extraField: "hack",
      updatedAt: now,
    })
  );
  await assertFails(bobCharRef.get());
  await assertFails(bobCharRef.delete());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("characters").get());

  const aliceCuesRef = aliceDb.collection("users").doc(ALICE_UID).collection("sound_cues").doc("story_1");
  await assertSucceeds(
    aliceCuesRef.set({
      userId: ALICE_UID,
      storyId: "story_1",
      cues: [
        {
          id: "cue_1",
          storyId: "story_1",
          chapterIndex: 0,
          sentenceIndex: 0,
          soundType: "SPARKLE",
          label: "Brilho Mágico",
          triggerPhrase: "Era uma vez",
        },
      ],
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceCuesRef.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sound_cues").doc("story_1").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sound_cues").get());

  const aliceAchRef = aliceDb.collection("users").doc(ALICE_UID).collection("achievements").doc("child_1");
  await assertSucceeds(
    aliceAchRef.set({
      userId: ALICE_UID,
      childKey: "child_1",
      completedStoryIds: ["story_1"],
      quizCompletedStoryIds: ["story_1"],
      exploredWords: ["coragem", "estrela"],
      narrationSessionsCount: 2,
      sequelsCreatedCount: 1,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceAchRef.update({ sequelsCreatedCount: 2, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("achievements").doc("child_1").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("achievements").get());

  await assertSucceeds(aliceCharRef.delete());
  await assertSucceeds(aliceCuesRef.delete());
  await assertSucceeds(aliceAchRef.delete());
});


test("Characters, sound_cues, and achievements are isolated to guardian owner and enforce schema", async () => {
  const now = new Date(Date.now() - 3000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const aliceCharRef = aliceDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_pipoca");
  const bobCharRef = bobDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_pipoca");
  await assertSucceeds(
    aliceCharRef.set({
      userId: ALICE_UID,
      name: "Pipoca",
      speciesOrRole: "Coelhinho explorador",
      appearance: "Pelinho amarelo e mochila vermelha",
      personality: "Curioso e gentil",
      catchphrase: "Orelhas atentas, lá vou eu!",
      createdAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceCharRef.update({ personality: "Corajoso", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceCharRef.update({ userId: BOB_UID, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_bad").set({
      userId: ALICE_UID,
      name: "Inválido",
      speciesOrRole: "",
      appearance: "",
      personality: "",
      catchphrase: "",
      createdAtEpochMs: Date.now(),
      extraField: "hack",
      updatedAt: now,
    })
  );
  await assertFails(bobCharRef.get());
  await assertFails(bobCharRef.delete());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("characters").get());

  const aliceCuesRef = aliceDb.collection("users").doc(ALICE_UID).collection("sound_cues").doc("story_1");
  await assertSucceeds(
    aliceCuesRef.set({
      userId: ALICE_UID,
      storyId: "story_1",
      cues: [
        {
          id: "cue_1",
          storyId: "story_1",
          chapterIndex: 0,
          sentenceIndex: 0,
          soundType: "SPARKLE",
          label: "Brilho Mágico",
          triggerPhrase: "Era uma vez",
        },
      ],
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceCuesRef.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sound_cues").doc("story_1").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sound_cues").get());

  const aliceAchRef = aliceDb.collection("users").doc(ALICE_UID).collection("achievements").doc("child_1");
  await assertSucceeds(
    aliceAchRef.set({
      userId: ALICE_UID,
      childKey: "child_1",
      completedStoryIds: ["story_1"],
      quizCompletedStoryIds: ["story_1"],
      exploredWords: ["coragem", "estrela"],
      narrationSessionsCount: 2,
      sequelsCreatedCount: 1,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceAchRef.update({ sequelsCreatedCount: 2, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("achievements").doc("child_1").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("achievements").get());

  await assertSucceeds(aliceCharRef.delete());
  await assertSucceeds(aliceCuesRef.delete());
  await assertSucceeds(aliceAchRef.delete());
});

