const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any PostPilot collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.doc(`users/${ALICE_UID}`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/brandProfiles`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).set({
      userId: ALICE_UID,
      businessName: "Unauthorized Co",
      description: "",
      audience: "Everyone",
      toneOfVoice: "Bold",
      preferredLanguage: "en",
      guidelines: "",
      wordsToUse: [],
      wordsToAvoid: [],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User account: valid Kotlin create & partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Alice Martin",
      email: "alice@example.com",
      preferredLocale: "en",
      onboardingCompleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      preferredLocale: "fr",
      onboardingCompleted: true,
      activeBrandId: "brand_primary",
      updatedAt: pastDate(1000),
    })
  );

  // Valid profile update with optional fields (matches PostPilotRepository.updateUserProfile)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      displayName: "Alice M.",
      jobTitle: "Creative Director",
      companyName: "Aurora Studio",
      bio: "Helping small brands tell sharper stories.",
      website: "https://aurorastudio.example",
      socialHandle: "@alicem",
      location: "Lyon, France",
      updatedAt: pastDate(800),
    })
  );

  // Valid profile update with cloud avatar HTTPS URL and storage path
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      avatarUrl: "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/users%2Falice_user_001%2Fprofile%2Favatar.jpg?alt=media",
      avatarStoragePath: `users/${ALICE_UID}/profile/avatar.jpg`,
      updatedAt: pastDate(750),
    })
  );

  // Removing avatar sets URL and storage path to null
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      avatarUrl: null,
      avatarStoragePath: null,
      updatedAt: pastDate(720),
    })
  );

  // Non-HTTPS avatar URL rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      avatarUrl: "http://insecure.example.com/avatar.jpg",
      updatedAt: pastDate(710),
    })
  );

  // Oversized avatar URL (> 1000 chars) rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      avatarUrl: "https://example.com/" + "a".repeat(990),
      updatedAt: pastDate(705),
    })
  );

  // Blank displayName rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      displayName: "",
      updatedAt: pastDate(700),
    })
  );

  // Oversized bio (> 500 chars) rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      bio: "a".repeat(501),
      updatedAt: pastDate(600),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}`).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      preferredLocale: "es",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Businesses & BrandProfiles: Kotlin create, list, update, delete work for owner only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(8000);

  // Business onboarding doc
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/businesses/primary`).set({
      userId: ALICE_UID,
      businessName: "Aurora Roasters",
      category: "Ecommerce",
      website: "https://auroraroasters.example",
      targetAudience: "Specialty coffee lovers",
      targetCountry: "France",
      preferredLanguage: "fr",
      brandPersonality: "Warm, craft-focused, confident",
      marketingGoals: ["Brand awareness", "Product sales"],
      platforms: ["instagram", "tiktok"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // BrandProfile doc (no @DocumentId `id` field, optional nulls omitted)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).set({
      userId: ALICE_UID,
      businessName: "Aurora Roasters",
      description: "Small-batch ethically sourced coffee roasted in Lyon.",
      audience: "Urban specialty coffee drinkers aged 24-40",
      toneOfVoice: "Warm & editorial",
      preferredLanguage: "fr",
      guidelines: "Lead with origin stories and brew notes.",
      wordsToUse: ["single-origin", "crafted"],
      wordsToAvoid: ["cheap", "instant"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner list succeeds
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/brandProfiles`).get()
  );

  // Cross-user list/read/delete denied
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/brandProfiles`).get()
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).delete()
  );

  // Partial update on brand profile succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      toneOfVoice: "Crisp & inspiring",
      visualReferenceNote: "Warm sunlit ceramic cups on dark slate",
      updatedAt: pastDate(500),
    })
  );

  // Brand logo HTTPS URL & storagePath update, then removal to null
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      logoUrl: "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/brands%2Falice_user_001%2Fbrand_1%2Flogo.jpg?alt=media",
      logoStoragePath: `brands/${ALICE_UID}/brand_1/logo.jpg`,
      updatedAt: pastDate(450),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      logoUrl: "ftp://bad.example.com/logo.jpg",
      updatedAt: pastDate(440),
    })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      logoUrl: "https://evil.example.com/hijack.jpg",
      updatedAt: pastDate(430),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      logoUrl: null,
      logoStoragePath: null,
      updatedAt: pastDate(420),
    })
  );

  // Optional brand identity hex colors: valid hex, null clear, and invalid hex rejected
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      primaryColorHex: "#0F766E",
      secondaryColorHex: "#C2410C",
      updatedAt: pastDate(410),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      primaryColorHex: "teal",
      updatedAt: pastDate(405),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      secondaryColorHex: "#FFF",
      updatedAt: pastDate(404),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).update({
      primaryColorHex: null,
      secondaryColorHex: null,
      updatedAt: pastDate(400),
    })
  );

  // Reject `@DocumentId` id field injection on create
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_2`).set({
      id: "brand_2",
      userId: ALICE_UID,
      businessName: "Bad Payload",
      description: "",
      audience: "",
      toneOfVoice: "Calm",
      preferredLanguage: "en",
      guidelines: "",
      wordsToUse: [],
      wordsToAvoid: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can delete own brand profile
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/brandProfiles/brand_1`).delete()
  );
});

test("Subscriptions: owner may initialize FREE preview only; self-upgrade denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(5000);

  // Reject self-assigning paid tier on create
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/subscriptions/current`).set({
      userId: ALICE_UID,
      tier: "agency",
      billingMode: "production",
      monthlyQuota: 1000,
      brandLimit: 50,
      periodKey: "2026-12",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Allow initializing free preview tier
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/subscriptions/current`).set({
      userId: ALICE_UID,
      tier: "free",
      billingMode: "dev_preview",
      monthlyQuota: 10,
      brandLimit: 1,
      periodKey: "2026-12",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject client-side update or upgrade
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/subscriptions/current`).update({
      tier: "growth",
      monthlyQuota: 300,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user delete denied, owner delete allowed for account deletion
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/subscriptions/current`).delete()
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/subscriptions/current`).delete()
  );
});

test("Account deletion: owner can delete own user doc; usageRecords remain non-deletable by client", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredLocale: "en",
      onboardingCompleted: true,
      createdAt: now,
      updatedAt: now,
    });
    await adminDb.doc(`users/${ALICE_UID}/subscriptions/current`).set({
      userId: ALICE_UID,
      tier: "free",
      billingMode: "dev_preview",
      monthlyQuota: 10,
      brandLimit: 1,
      periodKey: "2026-12",
      createdAt: now,
      updatedAt: now,
    });
    await adminDb.doc(`users/${ALICE_UID}/usageRecords/2026-12`).set({
      userId: ALICE_UID,
      periodKey: "2026-12",
      generationsUsed: 2,
      updatedAt: now,
    });
  });

  // Cross-user cannot delete Alice's account doc
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).delete());

  // Owner can delete own subscription and account doc
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/subscriptions/current`).delete());
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}`).delete());

  // Client MUST NOT be able to delete usageRecords (must be deleted server-side via Admin SDK)
  await assertFails(aliceDb.doc(`users/${ALICE_UID}/usageRecords/2026-12`).delete());
});

test("UsageRecords: owner can read own usage; client writes are strictly denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .doc(`users/${ALICE_UID}/usageRecords/2026-12`)
      .set({
        userId: ALICE_UID,
        periodKey: "2026-12",
        generationsUsed: 4,
        updatedAt: pastDate(1000),
      });
  });

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/usageRecords/2026-12`).get()
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/usageRecords/2026-12`).get()
  );

  // Client cannot forge or reset usage counter
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/usageRecords/2026-12`).update({
      generationsUsed: 0,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/usageRecords/2027-01`).set({
      userId: ALICE_UID,
      periodKey: "2027-01",
      generationsUsed: 0,
      updatedAt: pastDate(200),
    })
  );
});

test("GeneratedContent, Campaigns, CalendarPosts enforce owner isolation and enum/date validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/post_1`).set({
      userId: ALICE_UID,
      title: "Launch Teaser",
      caption: "Big reveal dropping tomorrow.",
      platform: "instagram",
      plannedDate: "2026-12-28",
      status: "draft",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid date format denied
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/post_bad`).set({
      userId: ALICE_UID,
      title: "Bad Date",
      caption: "Oops",
      platform: "instagram",
      plannedDate: "28/12/2026",
      status: "draft",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/calendarPosts/post_1`).get()
  );

  // Valid Kotlin-aligned generatedContent create
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/generatedContent/content_1`).set({
      userId: ALICE_UID,
      brandId: "primary_brand",
      platform: "instagram",
      format: "promotional",
      topic: "Autumn Espresso Launch",
      hook: "Ready for your coziest morning pour?",
      mainCaption: "Meet our small-batch Autumn Espresso blend.",
      alternativeCaption: "Crisp mornings deserve bold single-origin flavor.",
      callToAction: "Shop the drop via link in bio.",
      hashtags: ["#SpecialtyCoffee", "#MorningRitual"],
      visualConcept: "Warm morning sunlight hitting a ceramic cup.",
      language: "en",
      status: "draft",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid platform enum rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/generatedContent/content_bad_platform`).set({
      userId: ALICE_UID,
      platform: "myspace",
      format: "promotional",
      topic: "Bad Platform",
      hook: "",
      mainCaption: "",
      alternativeCaption: "",
      callToAction: "",
      hashtags: [],
      visualConcept: "",
      language: "en",
      status: "draft",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid status enum rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/generatedContent/content_bad_status`).set({
      userId: ALICE_UID,
      platform: "instagram",
      format: "promotional",
      topic: "Bad Status",
      hook: "",
      mainCaption: "",
      alternativeCaption: "",
      callToAction: "",
      hashtags: [],
      visualConcept: "",
      language: "en",
      status: "published_live",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read & write denied for generatedContent
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/generatedContent/content_1`).get()
  );

  // Valid Kotlin-aligned campaigns create
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/campaigns/camp_1`).set({
      userId: ALICE_UID,
      brandId: "primary_brand",
      name: "Autumn Roast Launch",
      objective: "Drive first-week launch orders",
      productOrService: "Autumn Espresso Blend",
      audience: "Urban specialty coffee lovers",
      tone: "Warm & editorial",
      concept: "Seven days moving from sensory teasers to community brews.",
      durationDays: 7,
      dailyPlan: [
        {
          day: 1,
          title: "Sensory Teaser",
          platform: "instagram",
          idea: "Close-up roast reveal",
          caption: "First crack of the season.",
          callToAction: "Turn on notifications",
          visualDirection: "Macro shot of glossy espresso beans",
        },
      ],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid durationDays rejected (> 30)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/campaigns/camp_bad_days`).set({
      userId: ALICE_UID,
      name: "Too Long Campaign",
      objective: "Growth",
      productOrService: "Coffee",
      audience: "Everyone",
      tone: "Bold",
      concept: "Concept",
      durationDays: 60,
      dailyPlan: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user access denied for campaigns
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/campaigns/camp_1`).get()
  );

  // Phase 3: Partial status update & delete on generatedContent
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/generatedContent/content_1`).update({
      status: "planned",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/generatedContent/content_1`).delete()
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/generatedContent/content_1`).delete()
  );

  // Phase 3: CalendarPost update & delete with linkedContentId
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/post_linked`).set({
      userId: ALICE_UID,
      title: "Linked Launch Post",
      caption: "From AI Studio straight to calendar.",
      platform: "tiktok",
      plannedDate: "2026-12-30",
      status: "planned",
      linkedContentId: "content_1",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/post_linked`).update({
      status: "ready",
      plannedDate: "2026-12-31",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/calendarPosts/post_linked`).update({
      status: "draft",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/post_linked`).delete()
  );

  // Phase 3: Campaign delete allowed for owner only
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/campaigns/camp_1`).delete()
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/campaigns/camp_1`).delete()
  );
});

test("Phase 4: Campaign batch scheduling, draft duplicate, and move-date enforce owner isolation and atomicity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  // Valid atomic writeBatch matching PostPilotRepository.createCalendarPostsBatch
  const validBatch = aliceDb.batch();
  const days = [
    { id: "camp_day_1", title: "Day 1: Teaser", platform: "instagram", plannedDate: "2026-12-30" },
    { id: "camp_day_2", title: "Day 2: Story", platform: "tiktok", plannedDate: "2026-12-31" },
    { id: "camp_day_3", title: "Day 3: Launch", platform: "linkedin", plannedDate: "2027-01-01" },
  ];
  for (const d of days) {
    validBatch.set(aliceDb.doc(`users/${ALICE_UID}/calendarPosts/${d.id}`), {
      userId: ALICE_UID,
      brandId: "brand_aurora",
      title: d.title,
      caption: "Campaign draft caption",
      platform: d.platform,
      plannedDate: d.plannedDate,
      status: "planned",
      linkedCampaignId: "camp_launch_2026",
      createdAt: now,
      updatedAt: now,
    });
  }
  await assertSucceeds(validBatch.commit());

  // Duplicate draft on same date preserving brandId as draft
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/camp_day_1_copy`).set({
      userId: ALICE_UID,
      brandId: "brand_aurora",
      title: "Day 1: Teaser (Copy)",
      caption: "Campaign draft caption",
      platform: "instagram",
      plannedDate: "2026-12-30",
      status: "draft",
      linkedCampaignId: "camp_launch_2026",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Explicit null brandId allowed (legacy / unassigned post)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/post_null_brand`).set({
      userId: ALICE_UID,
      brandId: null,
      title: "Legacy Draft",
      caption: "No brand assigned",
      platform: "instagram",
      plannedDate: "2026-12-31",
      status: "draft",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Updating brandId to a valid ID succeeds; invalid brandId rejected
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/post_null_brand`).update({
      brandId: "brand_aurora",
      updatedAt: pastDate(250),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/post_invalid_brand`).set({
      userId: ALICE_UID,
      brandId: "bad/brand id!",
      title: "Bad Brand",
      caption: "Nope",
      platform: "instagram",
      plannedDate: "2026-12-31",
      status: "draft",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Move draft date preserving all fields
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/calendarPosts/camp_day_2`).update({
      title: "Day 2: Story",
      caption: "Campaign draft caption",
      platform: "tiktok",
      plannedDate: "2027-01-05",
      status: "planned",
      updatedAt: pastDate(300),
    })
  );

  // Cross-user batch write denied
  const bobBatch = bobDb.batch();
  bobBatch.set(bobDb.doc(`users/${ALICE_UID}/calendarPosts/hijack_1`), {
    userId: ALICE_UID,
    title: "Hijack",
    caption: "Nope",
    platform: "instagram",
    plannedDate: "2027-01-02",
    status: "planned",
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(bobBatch.commit());

  // Invalid date inside batch fails entire batch atomically
  const badBatch = aliceDb.batch();
  badBatch.set(aliceDb.doc(`users/${ALICE_UID}/calendarPosts/atomic_ok`), {
    userId: ALICE_UID,
    title: "Should Roll Back",
    caption: "Valid item",
    platform: "instagram",
    plannedDate: "2027-01-06",
    status: "planned",
    createdAt: now,
    updatedAt: now,
  });
  badBatch.set(aliceDb.doc(`users/${ALICE_UID}/calendarPosts/atomic_bad`), {
    userId: ALICE_UID,
    title: "Bad Date Item",
    caption: "Invalid item",
    platform: "instagram",
    plannedDate: "06-01-2027",
    status: "planned",
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(badBatch.commit());

  // Confirm atomic rollback left no partial write
  const rolledBack = await aliceDb.doc(`users/${ALICE_UID}/calendarPosts/atomic_ok`).get();
  if (rolledBack.exists) {
    throw new Error("Expected atomic rollback of atomic_ok");
  }
});
