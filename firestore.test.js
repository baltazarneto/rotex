const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator";
const BOB_UID = "bob_creator";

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

function sampleStyleProfile(userId, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId,
    name: "DNA Curiosidades Virais",
    sourceLabel: "referencia_top1.mp4",
    language: "Português (BR)",
    hookFormula: "Comece com uma quebra de expectativa nos primeiros 2 segundos.",
    pacingStyle: "Cortes rápidos a cada 2.5 segundos com zoom sutil.",
    narrativeStructure: "Gancho -> Mistério -> 3 Provas -> Clímax -> CTA.",
    toneOfVoice: "Urgente, intrigante e direto.",
    ctaPattern: "Pergunta aberta para comentários antes do último segundo.",
    viralRules: ["Frases curtas", "Loop de curiosidade", "Sem introdução longa"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function sampleProject(userId, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId,
    title: "O Segredo que Ninguém Te Conta",
    altTitles: ["Você Não Vai Acreditar Nisso", "Por Que Isso Acontece?"],
    language: "Português (BR)",
    styleProfileName: "DNA Curiosidades Virais",
    sourceVideoUri: "content://media/picker/video/101",
    sourceDurationMs: 45000,
    narrationAudioUri: "",
    exportedVideoUri: "",
    hookText: "Pare tudo por 3 segundos e olhe esse detalhe...",
    fullNarration: "Pare tudo por 3 segundos. O que você está prestes a ver...",
    descriptionSeo: "Descubra a história completa por trás desse vídeo.",
    thumbnailConcept: "Close dramático com seta vermelha e texto: IMPOSSÍVEL",
    tags: ["youtube", "shorts", "viral"],
    segments: [
      {
        startMs: 0,
        endMs: 4500,
        narration: "Pare tudo por 3 segundos e olhe esse detalhe.",
        visualCue: "Zoom no início da cena",
        beatLabel: "GANCHO",
        enabled: true,
      },
    ],
    status: "SCRIPTED",
    keepOriginalAudio: false,
    narrationFormat: "CURTA",
    formatReason: "Vídeo com menos de 60s rende melhor com narração curta e elétrica.",
    estimatedNarrationSeconds: 41,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users are denied all access", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ALICE_UID}/styleProfiles`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/videoProjects`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/styleProfiles/p1`).set(sampleStyleProfile(ALICE_UID))
  );
  await assertFails(
    db.doc(`users/${ALICE_UID}/videoProjects/v1`).set(sampleProject(ALICE_UID))
  );
});

test("Owner can create, read, list, update, and delete style profiles", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = db.doc(`users/${ALICE_UID}/styleProfiles/style_1`);

  await assertSucceeds(ref.set(sampleStyleProfile(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(db.collection(`users/${ALICE_UID}/styleProfiles`).get());

  await assertSucceeds(
    ref.update({
      name: "DNA Shorts Explosivos",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    db.doc(`users/${ALICE_UID}/styleProfiles/style_ghost`).set(
      sampleStyleProfile(ALICE_UID, { isVerified: true })
    )
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    db.doc(`users/${ALICE_UID}/styleProfiles/style_id`).set(
      sampleStyleProfile(ALICE_UID, { id: "style_id" })
    )
  );

  await assertSucceeds(ref.delete());
});

test("Owner can create, update, list, and delete video projects; invalid payloads fail", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = db.doc(`users/${ALICE_UID}/videoProjects/proj_1`);

  await assertSucceeds(ref.set(sampleProject(ALICE_UID)));
  await assertSucceeds(db.collection(`users/${ALICE_UID}/videoProjects`).get());

  // Partial update when narration audio is uploaded
  await assertSucceeds(
    ref.update({
      narrationAudioUri: "content://documents/audio/narracao.mp3",
      status: "AUDIO_ADDED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid status enum
  await assertFails(
    ref.update({
      status: "UNKNOWN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    db.doc(`users/${ALICE_UID}/videoProjects/proj_future`).set(
      sampleProject(ALICE_UID, { updatedAt: new Date(Date.now() + 120000) })
    )
  );

  // Reject oversized title
  await assertFails(
    db.doc(`users/${ALICE_UID}/videoProjects/proj_big`).set(
      sampleProject(ALICE_UID, { title: "A".repeat(121) })
    )
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb
      .doc(`users/${ALICE_UID}/styleProfiles/p1`)
      .set(sampleStyleProfile(ALICE_UID));
    await adminDb
      .doc(`users/${ALICE_UID}/videoProjects/v1`)
      .set(sampleProject(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/styleProfiles`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/styleProfiles/p1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/videoProjects/v1`).update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/videoProjects/v1`).delete());
});
