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
const CHARLIE_UID = "charlie_uid_789";
const ADMIN_UID = "admin_rahand_uid";
const ADMIN_EMAIL = "rahand.plus1@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("calls").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("invites").doc("RC1234").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@gmail.com",
      inviteCode: "RC1234",
      platform: "ANDROID",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Users collection: owner create/read/partial-update succeeds; cross-user PII read fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Kurd",
      email: "alice@gmail.com",
      inviteCode: "RCAL01",
      platform: "ANDROID",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user PII read, list, and tamper must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & invalid platform rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      platform: "WINDOWS_PHONE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Invites collection: single-doc get works for signed-in users; blanket list fails for non-admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("invites").doc("RCAL01").set({
      inviteCode: "RCAL01",
      ownerId: ALICE_UID,
      displayName: "Alice",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bobDb.collection("invites").doc("RCAL01").get());
  await assertFails(bobDb.collection("invites").get());
  await assertSucceeds(aliceDb.collection("invites").where("ownerId", "==", ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("phone_directory").doc("9647501234567").set({
      phoneKey: "9647501234567",
      phoneNumber: "+9647501234567",
      ownerId: ALICE_UID,
      displayName: "Alice",
      inviteCode: "RCAL01",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(bobDb.collection("phone_directory").doc("9647501234567").get());
  await assertFails(bobDb.collection("phone_directory").get());
});

test("Chats & 4K lossless messages: member queries succeed; non-member access fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const chatId = "chat_alice_bob";
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      memberUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      title: "Alice & Bob",
      peerName: "Bob",
      lastMessageText: "4K Video",
      lastMessageType: "VIDEO_4K",
      selfChat: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(charlieDb.collection("chats").get());
  await assertFails(charlieDb.collection("chats").doc(chatId).get());

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId: chatId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "VIDEO_4K",
      text: "Original 4K clip",
      attachmentName: "erbil_sunset_4k.mp4",
      attachmentMimeType: "video/mp4",
      attachmentSizeBytes: 185400200,
      attachmentWidth: 3840,
      attachmentHeight: 2160,
      attachmentDurationMs: 24500,
      attachmentLocalPath: "/data/user/0/app/files/attachments/erbil_sunset_4k.mp4",
      losslessOriginal: true,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({ text: "Tampered" })
  );
});

test("Admin (rahand.plus1@gmail.com): verified admin reads all accounts, chats, messages, and calls; spoofed unverified email fails", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Android",
      email: "alice@gmail.com",
      inviteCode: "RCAL01",
      platform: "ANDROID",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob iPhone",
      email: "bob@gmail.com",
      inviteCode: "RCBO02",
      platform: "IOS",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("chats").doc("chat_ab").set({
      memberUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      title: "Alice & Bob",
      lastMessageText: "Hello",
      lastMessageType: "TEXT",
      selfChat: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("chats").doc("chat_ab").collection("messages").doc("m1").set({
      chatId: "chat_ab",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Private message",
      losslessOriginal: true,
      createdAt: past,
    });
    await db.collection("calls").doc("c1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "AUDIO",
      status: "RINGING",
      flashTriggered: true,
      createdAt: past,
      updatedAt: past,
    });
  });

  // Verified admin succeeds across all collections
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("chats").get());
  await assertSucceeds(adminDb.collection("chats").doc("chat_ab").collection("messages").get());
  await assertSucceeds(adminDb.collection("calls").get());

  // Email Spoofing Test: matching email with email_verified: false MUST FAIL
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("users").doc(ALICE_UID).get());
  await assertFails(spoofDb.collection("chats").get());
  await assertFails(spoofDb.collection("chats").doc("chat_ab").collection("messages").get());
  await assertFails(spoofDb.collection("calls").get());
});

test("Calls collection: RINGING -> ACCEPTED -> ENDED succeeds; terminal state locking blocks post-END tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      qualityPreset: "UHD_4K",
      status: "RINGING",
      flashTriggered: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bobDb.collection("calls").where("participantUids", "array-contains", BOB_UID).get());
  await assertFails(charlieDb.collection("calls").doc("call_1").get());

  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      flashTriggered: true,
      callType: "SCREEN_SHARE",
      qualityPreset: "ECO_LOW_DATA",
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    bobDb.collection("calls").doc("call_1").update({
      status: "RINGING",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
