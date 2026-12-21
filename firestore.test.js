const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const ADMIN_UID = "admin_uid_999";
const ADMIN_EMAIL = "smuserd3@gmail.com";
const ADMIN_EMAIL_SECOND = "smuserd31@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    username: "Vdaa_10192",
    displayName: "Vdaa_10192",
    bio: "Late night social audio host",
    avatarColorIndex: 2,
    anonymousMode: true,
    level: 1,
    totalXp: 0,
    premiumMember: false,
    accountStatus: "active",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validRoomPayload(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    ownerUsername: "Vdaa_10192",
    title: "Midnight Acoustic Lounge",
    description: "Chill music and voice conversations",
    roomCode: "VD883921",
    category: "Music",
    visibility: "public",
    status: "active",
    maxMembers: 50,
    maxSpeakers: 10,
    memberCount: 1,
    speakerCount: 0,
    announcementLocked: false,
    announcementText: "",
    announcementBy: "",
    memberUids: [ownerId],
    adminUids: [],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSeatPayload(roomId, seatNumber, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    roomId,
    seatNumber,
    occupantId: "",
    occupantName: "",
    occupantLevel: 0,
    occupantPremium: false,
    seatLocked: false,
    micPermission: "allowed",
    updatedAt: now,
    ...overrides,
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
  await assertFails(unauthDb.collection("profiles").where("accountStatus", "==", "active").get());
  await assertFails(unauthDb.collection("rooms").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
});

test("Profiles: create enforces defaults, partial updates work, PII & cross-user isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Reject self-assigned level 30 or suspended status on create
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, { level: 30 }))
  );
  // Reject ghost field
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, { role: "super_admin" }))
  );
  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      bio: "Updated bio",
      anonymousMode: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Bob cannot mutate Alice's profile
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({
      bio: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Private PII & wallet isolation
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      linkedProvider: "google.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );
});

test("Rooms & 10-Seat Permissions: query alignment, mic precedence, and seat locking enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const roomId = "room_night_1";

  await assertSucceeds(aliceDb.collection("rooms").doc(roomId).set(validRoomPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("1").set(validSeatPayload(roomId, 1))
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("2").set(validSeatPayload(roomId, 2, { seatLocked: true }))
  );

  // Aligned public room query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("rooms").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("rooms").get());

  // Bob joins room memberUids
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot take locked seat 2
  await assertFails(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("2").update({
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 2,
      occupantPremium: false,
      micPermission: "allowed",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob takes unlocked seat 1
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 2,
      occupantPremium: false,
      micPermission: "allowed",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can toggle self_muted
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      micPermission: "self_muted",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner Alice applies owner_muted to Bob's seat
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      micPermission: "owner_muted",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Bob CANNOT override owner_muted back to allowed
  await assertFails(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      micPermission: "allowed",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Safety Admin: verified admin email succeeds; spoofed unverified email fails; audit logs append-only", async () => {
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  const now = new Date(Date.now() - 1000);
  const logPayload = {
    actorId: ADMIN_UID,
    actorEmail: ADMIN_EMAIL,
    targetId: "",
    roomId: "room_1",
    action: "mute_all",
    reason: "Safety announcement broadcast",
    createdAt: now,
  };

  // Spoofed unverified email rejected
  await assertFails(
    spoofedAdminDb.collection("audit_logs").doc("log_1").set({
      ...logPayload,
      actorId: "spoof_uid",
    })
  );

  // Verified admin creates append-only audit log
  await assertSucceeds(verifiedAdminDb.collection("audit_logs").doc("log_1").set(logPayload));

  // Audit logs cannot be updated or deleted even by admin
  await assertFails(verifiedAdminDb.collection("audit_logs").doc("log_1").update({ reason: "Edited" }));
  await assertFails(verifiedAdminDb.collection("audit_logs").doc("log_1").delete());
});

test("Social, Matchmaking & Private Inbox: participant isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_ab").set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Hey!",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_ab").collection("messages").doc("m1").set({
      conversationId: "conv_ab",
      participantIds: [ALICE_UID, BOB_UID],
      senderId: BOB_UID,
      senderName: "Bob",
      content: "Welcome to Vdaa Talk",
      createdAt: now,
    })
  );

  // Charlie cannot read or write Alice-Bob conversation
  await assertFails(charlieDb.collection("conversations").doc("conv_ab").get());
  await assertFails(
    charlieDb.collection("conversations").doc("conv_ab").collection("messages").doc("m1").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_ab").collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_ab").collection("messages").where("participantIds", "array-contains", ALICE_UID).get()
  );
  // Alice can read messages via aligned participantIds query
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_ab").collection("messages").where("participantIds", "array-contains", ALICE_UID).get()
  );
});

test("Calling & Room Chat Rules: match_queue, direct/random call_sessions, private rooms, and room messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 1000);

  // Alice enters random match_queue
  await assertSucceeds(
    aliceDb.collection("match_queue").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      level: 5,
      language: "en",
      interests: ["Music"],
      status: "waiting",
      callSessionId: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob creates direct or matched call_session and marks Alice's queue doc matched
  await assertSucceeds(
    bobDb.collection("call_sessions").doc("call_ab").set({
      callType: "group",
      conferenceName: "vdaa-call-12345678",
      participantIds: [BOB_UID, ALICE_UID],
      callerId: BOB_UID,
      calleeId: ALICE_UID,
      callerName: "Bob",
      calleeName: "Alice",
      callerAccepted: true,
      calleeAccepted: false,
      status: "pending",
      durationSeconds: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("match_queue").doc(ALICE_UID).update({
      status: "matched",
      callSessionId: "call_ab",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Charlie cannot read or hijack Bob-Alice call session
  await assertFails(charlieDb.collection("call_sessions").doc("call_ab").get());

  // Alice accepts and later ends call
  await assertSucceeds(
    aliceDb.collection("call_sessions").doc("call_ab").update({
      calleeAccepted: true,
      status: "active",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("call_sessions").doc("call_ab").update({
      status: "ended",
      durationSeconds: 120,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Ended call session is immutable
  await assertFails(
    bobDb.collection("call_sessions").doc("call_ab").update({
      status: "active",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Private room visibility & room chat messages
  await assertSucceeds(
    aliceDb.collection("rooms").doc("priv_room").set(
      validRoomPayload(ALICE_UID, { visibility: "private", roomCode: "VD998877" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("rooms").doc("priv_room").get());
  await assertSucceeds(
    aliceDb.collection("rooms").doc("priv_room").collection("messages").doc("rm1").set({
      roomId: "priv_room",
      senderId: ALICE_UID,
      senderName: "Alice",
      senderLevel: 30,
      senderRole: "owner",
      messageType: "text",
      content: "Welcome to private room chat!",
      createdAt: now,
    })
  );
});

test("Room settings, Unfriend delete, and Safety Admin user moderation rules enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Room owner updates title, description, visibility; non-owner fails
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_settings_1").set(validRoomPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_settings_1").update({
      title: "Updated Midnight Studio",
      description: "New chill acoustic session",
      visibility: "private",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("room_settings_1").update({
      title: "Hijacked Title",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Friendship create + participant unfriend delete; outsider delete fails
  await assertSucceeds(
    aliceDb.collection("friendships").doc("alice_bob").set({
      userIds: [ALICE_UID, BOB_UID],
      user1Id: ALICE_UID,
      user1Name: "Alice",
      user2Id: BOB_UID,
      user2Name: "Bob",
      createdAt: now,
    })
  );
  await assertFails(charlieDb.collection("friendships").doc("alice_bob").delete());
  await assertSucceeds(bobDb.collection("friendships").doc("alice_bob").delete());

  // Safety Admin restricts, suspends, and restores Bob's profile; Bob cannot self-restore
  await assertSucceeds(
    bobDb.collection("profiles").doc(BOB_UID).set(validProfilePayload(BOB_UID))
  );
  await assertSucceeds(
    verifiedAdminDb.collection("profiles").doc(BOB_UID).update({
      accountStatus: "restricted",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("profiles").doc(BOB_UID).update({
      accountStatus: "active",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("profiles").doc(BOB_UID).update({
      accountStatus: "active",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Room Bans & Private Room Invites/Redemptions enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 1000);
  const roomId = "priv_invite_room";

  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).set(
      validRoomPayload(ALICE_UID, { visibility: "private", roomCode: "VD551122", bannedUids: [] })
    )
  );

  // Outsider Bob cannot create invite or list invites for Alice's room
  await assertFails(
    bobDb.collection("room_invites").doc("VDINV8881").set({
      roomId,
      roomCode: "VD551122",
      roomTitle: "Midnight Acoustic Lounge",
      createdBy: BOB_UID,
      maxUses: 25,
      uses: 0,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner Alice creates invite
  await assertSucceeds(
    aliceDb.collection("room_invites").doc("VDINV8881").set({
      roomId,
      roomCode: "VD551122",
      roomTitle: "Midnight Acoustic Lounge",
      createdBy: ALICE_UID,
      maxUses: 25,
      uses: 0,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("room_invites").where("roomId", "==", roomId).get());
  await assertSucceeds(bobDb.collection("room_invites").doc("VDINV8881").get());

  // Bob cannot get private room before redeeming invite
  await assertFails(bobDb.collection("rooms").doc(roomId).get());

  // Bob redeems invite and increments uses
  await assertSucceeds(
    bobDb.collection("room_invite_redemptions").doc(`${roomId}_${BOB_UID}`).set({
      roomId,
      userId: BOB_UID,
      inviteCode: "VDINV8881",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("room_invites").doc("VDINV8881").update({
      uses: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now Bob can get and join the private room
  await assertSucceeds(bobDb.collection("rooms").doc(roomId).get());
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner Alice cannot ban users from the room (owners/admins remove from seats only); only BIG BOSS can ban
  const bigBossDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertFails(
    aliceDb.collection("rooms").doc(roomId).update({
      bannedUids: ["charlie_uid"],
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    bigBossDb.collection("rooms").doc(roomId).update({
      bannedUids: ["charlie_uid"],
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID, "charlie_uid"],
      memberCount: 3,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("In-app Notifications, Conversation Unread State, and Platform Settings rules enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Alice sends Bob a friend_request notification with read == false
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").set({
      userId: BOB_UID,
      type: "friend_request",
      title: "New Friend Request",
      body: "Alice sent you a friend request.",
      actorId: ALICE_UID,
      actorName: "Alice",
      read: false,
      createdAt: now,
    })
  );
  // Creating already-read notification rejected
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n2").set({
      userId: BOB_UID,
      type: "friend_request",
      title: "Spoof",
      body: "Should fail",
      actorId: ALICE_UID,
      actorName: "Alice",
      read: true,
      createdAt: now,
    })
  );
  // Actor spoofing rejected for non-admin
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n3").set({
      userId: BOB_UID,
      type: "admin_notice",
      title: "Fake Admin Notice",
      body: "Blocked",
      actorId: ADMIN_UID,
      actorName: "Admin",
      read: false,
      createdAt: now,
    })
  );
  // Verified admin creates admin_notice notification
  await assertSucceeds(
    verifiedAdminDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_admin").set({
      userId: BOB_UID,
      type: "admin_notice",
      title: "Account Notice",
      body: "Safety review complete",
      actorId: ADMIN_UID,
      actorName: "Safety Admin",
      read: false,
      createdAt: now,
    })
  );

  // Alice cannot read or mark Bob's notification read; Bob can
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").update({ read: true })
  );
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").get());
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").update({ read: true })
  );

  // Conversation unread tracking updates allowed for participants
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_unread").set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Ping",
      lastSenderId: ALICE_UID,
      unreadByUids: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_unread").update({
      unreadByUids: [],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Platform settings: only verified admin writes; signed-in users read
  await assertFails(
    aliceDb.collection("platform_settings").doc("runtime").set({
      roomCreationMinLevel: 1,
      maxRoomMembers: 50,
      maxRoomSpeakers: 10,
      updatedBy: ALICE_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("platform_settings").doc("runtime").set({
      roomCreationMinLevel: 15,
      maxRoomMembers: 50,
      maxRoomSpeakers: 10,
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("platform_settings").doc("runtime").get());
});

test("Deterministic existence-check gets (resource == null) and match_queue re-entry preserve security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 2000);
  const pairId = `${ALICE_UID}_${BOB_UID}`;

  // Existence check on non-existent docs in participant-scoped collections must succeed (not PERMISSION_DENIED)
  await assertSucceeds(aliceDb.collection("friendships").doc(pairId).get());
  await assertSucceeds(aliceDb.collection("friend_requests").doc(pairId).get());
  await assertSucceeds(aliceDb.collection("conversations").doc(pairId).get());
  await assertSucceeds(aliceDb.collection("room_invite_redemptions").doc(`room1_${ALICE_UID}`).get());

  // Create real friendship & friend_request docs between Alice and Bob
  await assertSucceeds(
    aliceDb.collection("friend_requests").doc(pairId).set({
      senderId: ALICE_UID,
      senderName: "Alice",
      receiverId: BOB_UID,
      receiverName: "Bob",
      source: "random_call",
      status: "pending",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("friendships").doc(pairId).set({
      userIds: [ALICE_UID, BOB_UID],
      user1Id: ALICE_UID,
      user1Name: "Alice",
      user2Id: BOB_UID,
      user2Name: "Bob",
      createdAt: now,
    })
  );

  // Outsider Charlie must still be denied reading EXISTING friend_requests & friendships
  await assertFails(charlieDb.collection("friend_requests").doc(pairId).get());
  await assertFails(charlieDb.collection("friendships").doc(pairId).get());

  // Re-entering match_queue via .update(...) while preserving createdAt must succeed
  await assertSucceeds(
    aliceDb.collection("match_queue").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      level: 5,
      language: "en",
      interests: ["Music"],
      status: "waiting",
      callSessionId: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("match_queue").doc(ALICE_UID).update({
      username: "Alice",
      level: 6,
      language: "any",
      interests: ["Music", "Tech"],
      status: "waiting",
      callSessionId: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Overwriting createdAt on update must still fail
  await assertFails(
    aliceDb.collection("match_queue").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("BIG BOSS exclusivity, Daily Login Check-In XP, Name Onboarding, and Seat Occupant Lock rules enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const oldAdminDb = testEnv.authenticatedContext("old_admin_uid", {
    email: "smuserd1@gmail.com",
    email_verified: true,
  }).firestore();
  const secondAdminDb = testEnv.authenticatedContext("admin_uid_second", {
    email: ADMIN_EMAIL_SECOND,
    email_verified: true,
  }).firestore();
  const bigBossDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // 1. Old admin email smuserd1@gmail.com MUST be denied Super Admin actions
  await assertFails(
    oldAdminDb.collection("audit_logs").doc("log_denied").set({
      actorId: "old_admin_uid",
      actorEmail: "smuserd1@gmail.com",
      targetId: "",
      roomId: "room_1",
      action: "mute_all",
      reason: "Should be denied",
      createdAt: now,
    })
  );

  // Second authorized Super Admin (smuserd31@gmail.com) MUST be allowed Super Admin actions
  await assertSucceeds(
    secondAdminDb.collection("audit_logs").doc("log_second_admin_ok").set({
      actorId: "admin_uid_second",
      actorEmail: ADMIN_EMAIL_SECOND,
      targetId: "",
      roomId: "room_1",
      action: "mute_all",
      reason: "Verified secondary super admin",
      createdAt: now,
    })
  );

  // Even if a platform_admins doc exists for another user, ONLY authorized super admin emails qualify
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("platform_admins").doc("other_uid").set({ active: true });
  });
  const otherDb = testEnv.authenticatedContext("other_uid", {
    email: "other@gmail.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    otherDb.collection("audit_logs").doc("log_other_denied").set({
      actorId: "other_uid",
      actorEmail: "other@gmail.com",
      targetId: "",
      roomId: "room_1",
      action: "mute_all",
      reason: "Should be denied",
      createdAt: now,
    })
  );

  // 2. Onboarding & Daily Check-In EXP validation
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, {
        onboardingCompleted: false,
        dailyStreak: 0,
        lastCheckInDate: "",
        totalCheckIns: 0,
      })
    )
  );
  // Complete mandatory post-login name onboarding
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      displayName: "Aarav Voice",
      username: "aarav_voice",
      anonymousMode: false,
      onboardingCompleted: true,
      updatedAt: new Date(Date.now() - 900),
    })
  );
  // First daily check-in succeeds (+2 XP on Day 1 -> Level 2)
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 2,
      level: 2,
      dailyStreak: 1,
      lastCheckInDate: "2026-11-19",
      totalCheckIns: 1,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  // Duplicate check-in on the SAME date MUST fail
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 4,
      level: 3,
      dailyStreak: 2,
      lastCheckInDate: "2026-11-19",
      totalCheckIns: 2,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  // Oversized daily XP (> +5 XP) on next day MUST fail
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 12,
      level: 5,
      dailyStreak: 2,
      lastCheckInDate: "2026-11-20",
      totalCheckIns: 2,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // 3. Seat Occupant Lock: Owner/Admin locks Bob on Seat #1 -> Bob CANNOT self-leave; Owner/BIG BOSS can unlock
  const roomId = "room_lock_test";
  await assertSucceeds(aliceDb.collection("rooms").doc(roomId).set(validRoomPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("1").set(
      validSeatPayload(roomId, 1, { occupantLocked: false })
    )
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 3,
      occupantPremium: false,
      micPermission: "allowed",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Room Owner Alice locks Bob on Seat #1
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantLocked: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Bob CANNOT leave his seat while occupantLocked == true
  await assertFails(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      micPermission: "allowed",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // BIG BOSS Super Admin unlocks Bob on Seat #1
  await assertSucceeds(
    bigBossDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantLocked: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Now Bob CAN leave his seat
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      micPermission: "allowed",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Permanent Room Members locked-room access, Platform Ads, and BIG BOSS Takeover/Voice rules enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const bigBossDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const roomId = "locked_members_room";

  // 1. Alice creates a room, locks it, and designates Bob as an approved Room Member
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).set(
      validRoomPayload(ALICE_UID, {
        status: "locked",
        approvedMemberUids: [BOB_UID],
      })
    )
  );

  // Outsider Charlie CANNOT join a locked room
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, "charlie_uid"],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Approved Room Member Bob CAN enter the locked room!
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // 2. BIG BOSS triggers 1-Tap Takeover and "Big Boss Coming" arrival sound; regular user denied
  await assertFails(
    bobDb.collection("rooms").doc(roomId).update({
      bigBossTakeoverActive: true,
      bigBossArrivalNonce: Date.now(),
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertSucceeds(
    bigBossDb.collection("rooms").doc(roomId).update({
      bigBossTakeoverActive: true,
      announcementLocked: true,
      announcementText: "BIG BOSS taking over live!",
      announcementBy: "BIG BOSS",
      bigBossArrivalNonce: Date.now(),
      bigBossArrivalPhrase: "Attention everyone! Big Boss is coming!",
      bigBossArrivalAudioUrl: "",
      bigBossBroadcastAudioUrl: "",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // 3. Platform Ads: BIG BOSS creates/updates/deletes; regular users can read but NEVER write
  const adPayload = {
    adType: "in_style",
    placement: "all",
    title: "Vdaa Grand Voice Finale",
    subtitle: "Hosted live by BIG BOSS",
    mediaUrl: "",
    ctaLabel: "Join Now",
    ctaUrl: "",
    active: true,
    createdBy: ADMIN_EMAIL,
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(aliceDb.collection("platform_ads").doc("ad_1").set(adPayload));
  await assertSucceeds(bigBossDb.collection("platform_ads").doc("ad_1").set(adPayload));
  await assertSucceeds(aliceDb.collection("platform_ads").doc("ad_1").get());
  await assertFails(aliceDb.collection("platform_ads").doc("ad_1").update({ active: false, updatedAt: new Date(Date.now() - 300) }));
  await assertSucceeds(bigBossDb.collection("platform_ads").doc("ad_1").update({ active: false, updatedAt: new Date(Date.now() - 200) }));
  await assertFails(aliceDb.collection("platform_ads").doc("ad_1").delete());
  await assertSucceeds(bigBossDb.collection("platform_ads").doc("ad_1").delete());

  // 4. Platform Settings Big Boss entry voice & stealth defaults
  await assertSucceeds(
    bigBossDb.collection("platform_settings").doc("runtime").set({
      roomCreationMinLevel: 30,
      maxRoomMembers: 50,
      maxRoomSpeakers: 10,
      bigBossEntryPhrase: "Attention everyone! Big Boss is coming!",
      bigBossEntryAudioUrl: "https://cdn.example.com/big-boss.mp3",
      bigBossEntryVoiceEnabled: true,
      bigBossStealthDefault: true,
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );
});

test("Room Background Theme customization & Rich Room Invite Private Messages enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const bigBossDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const roomId = "room_theme_1";

  // 1. Owner creates room with aesthetic backgroundThemeId
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).set(
      validRoomPayload(ALICE_UID, { backgroundThemeId: "aurora_night" })
    )
  );

  // Owner updates backgroundThemeId -> allowed
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).update({
      backgroundThemeId: "royal_gold",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Non-owner Bob cannot change backgroundThemeId -> denied
  await assertFails(
    bobDb.collection("rooms").doc(roomId).update({
      backgroundThemeId: "lofi_rain",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // BIG BOSS Super Admin can customize any room's backgroundThemeId -> allowed
  await assertSucceeds(
    bigBossDb.collection("rooms").doc(roomId).update({
      backgroundThemeId: "cosmic_nebula",
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // 2. Participant sends a rich room_invite PrivateMessage with room metadata
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_invite_ab").set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Invited you to join: Midnight Acoustic Lounge",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_invite_ab").collection("messages").doc("msg_invite_1").set({
      conversationId: "conv_invite_ab",
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Join my live voice room!",
      messageType: "room_invite",
      roomId: roomId,
      roomTitle: "Midnight Acoustic Lounge",
      roomCode: "VD883921",
      roomThemeId: "cosmic_nebula",
      roomCategory: "Music",
      roomMemberCount: 12,
      createdAt: now,
    })
  );

  // Invalid messageType rejected
  await assertFails(
    aliceDb.collection("conversations").doc("conv_invite_ab").collection("messages").doc("msg_invalid").set({
      conversationId: "conv_invite_ab",
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Spoof",
      messageType: "phishing_link",
      createdAt: now,
    })
  );

  // Outsider Charlie cannot send or read room_invite in Alice-Bob conversation
  await assertFails(
    charlieDb.collection("conversations").doc("conv_invite_ab").collection("messages").doc("msg_invite_1").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_invite_ab").collection("messages").doc("msg_hijack").set({
      conversationId: "conv_invite_ab",
      participantIds: [ALICE_UID, BOB_UID],
      senderId: "charlie_uid",
      senderName: "Charlie",
      content: "Unauthorized invite",
      messageType: "room_invite",
      roomId: roomId,
      roomTitle: "Midnight Acoustic Lounge",
      createdAt: now,
    })
  );
});

test("Daily Missions owner-only isolation and anti-cheat monotonic claim rules enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const dateKey = "2026-11-20";
  const aliceMissionRef = aliceDb.collection("users").doc(ALICE_UID).collection("daily_missions").doc(dateKey);
  const bobViewAliceRef = bobDb.collection("users").doc(ALICE_UID).collection("daily_missions").doc(dateKey);

  // Alice creates today's daily mission progress doc
  await assertSucceeds(
    aliceMissionRef.set({
      userId: ALICE_UID,
      dateKey,
      roomsJoined: 1,
      roomsShared: 0,
      roomMessagesSent: 0,
      seatsTaken: 0,
      giftsSent: 0,
      claimedMissionIds: [],
      bonusClaimed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob CANNOT read or modify Alice's daily mission progress
  await assertFails(bobViewAliceRef.get());
  await assertFails(
    bobViewAliceRef.update({
      roomsJoined: 5,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Alice progresses and claims a completed mission
  await assertSucceeds(
    aliceMissionRef.update({
      roomsJoined: 5,
      roomsShared: 3,
      claimedMissionIds: ["join_rooms_5", "share_room_3"],
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Anti-cheat: Alice CANNOT remove a claimed mission ID to re-claim XP
  await assertFails(
    aliceMissionRef.update({
      claimedMissionIds: ["join_rooms_5"],
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Anti-cheat: Alice CANNOT decrease progress counters or delete doc to farm XP
  await assertFails(
    aliceMissionRef.update({
      roomsJoined: 0,
      updatedAt: new Date(Date.now() - 600),
    })
  );
  await assertFails(aliceMissionRef.delete());

  // Bonus claim can flip false -> true, never true -> false
  await assertSucceeds(
    aliceMissionRef.update({
      bonusClaimed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceMissionRef.update({
      bonusClaimed: false,
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Room Owner real-time analytics (peak listeners, seat duration, joins, messages/gifts) enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 2000);
  const roomId = "room_analytics_1";

  // Owner creates room with initial analytics baseline
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).set(
      validRoomPayload(ALICE_UID, {
        peakConcurrentListeners: 1,
        totalRoomJoins: 1,
        totalSeatDurationSeconds: 0,
        completedSeatSessions: 0,
        totalMessagesSent: 0,
        totalGiftsReceived: 0,
        totalGiftCoinsReceived: 0,
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("1").set(
      validSeatPayload(roomId, 1, { seatedAtEpochMs: 0 })
    )
  );

  // Bob joins room -> updates memberCount, peakConcurrentListeners (2), totalRoomJoins (2)
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      peakConcurrentListeners: 2,
      totalRoomJoins: 2,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Bob takes Seat #1 with seatedAtEpochMs timestamp
  const seatedAt = Date.now() - 120000;
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 5,
      occupantPremium: false,
      micPermission: "allowed",
      seatedAtEpochMs: seatedAt,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Bob leaves Seat #1 -> clears seatedAtEpochMs and records 120s seat session on room
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      micPermission: "allowed",
      seatedAtEpochMs: 0,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      speakerCount: 0,
      totalSeatDurationSeconds: 120,
      completedSeatSessions: 1,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Bob increments message & gift engagement telemetry monotonically
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      totalMessagesSent: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      totalGiftsReceived: 1,
      totalGiftCoinsReceived: 50,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Anti-cheat: Decreasing peakConcurrentListeners or forging +500 joins in one update fails
  await assertFails(
    bobDb.collection("rooms").doc(roomId).update({
      peakConcurrentListeners: 1,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc(roomId).update({
      totalRoomJoins: 500,
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // Non-member Charlie cannot mutate room engagement telemetry
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).update({
      totalMessagesSent: 2,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Private inbox message read receipts: recipient-only blue tick enforced & forgery blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 2000);
  const convId = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Hey Bob! 😊",
      lastSenderId: ALICE_UID,
      unreadByUids: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Sender CANNOT forge read: true on message creation
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_forged").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Forged read",
      read: true,
      createdAt: now,
    })
  );

  // Alice sends valid unread message (with emoji)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Hey Bob! 😊🔥",
      read: false,
      createdAt: now,
    })
  );

  // Sender Alice CANNOT mark her own message read
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      read: true,
      readAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider Charlie CANNOT mark Bob's message read
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      read: true,
      readAt: new Date(Date.now() - 900),
    })
  );

  // Recipient Bob CAN mark message read with readAt timestamp (triggers blue double tick)
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      read: true,
      readAt: new Date(Date.now() - 800),
    })
  );

  // Recipient Bob CANNOT edit message content or revert read back to false
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      read: false,
      readAt: new Date(Date.now() - 700),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      content: "Tampered",
      read: true,
      readAt: new Date(Date.now() - 600),
    })
  );
});

test("Regular member seat take & leave parity succeeds on both fresh and legacy seats without PERMISSION_DENIED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const roomId = "room_seat_parity";

  // Owner Alice creates room and a legacy seat document (missing occupantLocked and seatedAtEpochMs)
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).set(validRoomPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("2").set({
      roomId,
      seatNumber: 2,
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      seatLocked: false,
      micPermission: "allowed",
      updatedAt: now,
    })
  );

  // Regular member Bob takes seat #2 while also joining memberUids in same flow
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("2").update({
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 3,
      occupantPremium: false,
      occupantLocked: false,
      micPermission: "allowed",
      seatedAtEpochMs: Date.now() - 60000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      speakerCount: 1,
      peakConcurrentListeners: 2,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Regular member Bob leaves seat #2 (including occupantLocked: false on legacy seat)
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("2").update({
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      occupantLocked: false,
      micPermission: "allowed",
      seatedAtEpochMs: 0,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Bob can also take a seat cleanly when announcement_locked is active
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("2").update({
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 3,
      occupantPremium: false,
      occupantLocked: false,
      micPermission: "announcement_locked",
      seatedAtEpochMs: Date.now() - 30000,
      updatedAt: new Date(Date.now() - 700),
    })
  );
});

test("1-to-1 Voice Call Gifts and Room Chat @mention Notifications rules enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 2000);
  const callId = "call_gift_1";

  await assertSucceeds(
    aliceDb.collection("call_sessions").doc(callId).set({
      callType: "random",
      conferenceName: "vdaa-call-gift1",
      participantIds: [ALICE_UID, BOB_UID],
      callerId: ALICE_UID,
      calleeId: BOB_UID,
      callerName: "Alice",
      calleeName: "Bob",
      callerAccepted: true,
      calleeAccepted: true,
      status: "active",
      durationSeconds: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid gift from Alice to Bob in their active 1-to-1 call succeeds
  const giftPayload = {
    callId,
    participantIds: [ALICE_UID, BOB_UID],
    senderId: ALICE_UID,
    senderName: "Alice",
    receiverId: BOB_UID,
    receiverName: "Bob",
    giftId: "rose_gold",
    giftName: "Golden Rose",
    giftEmoji: "🌹",
    giftCoins: 25,
    xpBonus: 5,
    createdAt: now,
  };
  await assertSucceeds(
    aliceDb.collection("call_sessions").doc(callId).collection("gifts").doc("g1").set(giftPayload)
  );

  // Both participants can query & get call gifts via participantIds filter
  await assertSucceeds(
    bobDb.collection("call_sessions").doc(callId).collection("gifts")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    aliceDb.collection("call_sessions").doc(callId).collection("gifts").doc("g1").get()
  );

  // Outsider Charlie cannot read, list, or inject gifts
  await assertFails(
    charlieDb.collection("call_sessions").doc(callId).collection("gifts").doc("g1").get()
  );
  await assertFails(
    charlieDb.collection("call_sessions").doc(callId).collection("gifts")
      .where("participantIds", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("call_sessions").doc(callId).collection("gifts").doc("g_hack").set({
      ...giftPayload,
      senderId: "charlie_uid",
    })
  );

  // Spoofed senderId or self-gifting rejected
  await assertFails(
    aliceDb.collection("call_sessions").doc(callId).collection("gifts").doc("g_spoof").set({
      ...giftPayload,
      senderId: BOB_UID,
      receiverId: ALICE_UID,
    })
  );
  await assertFails(
    aliceDb.collection("call_sessions").doc(callId).collection("gifts").doc("g_self").set({
      ...giftPayload,
      receiverId: ALICE_UID,
    })
  );

  // Call gifts are immutable append-only records
  await assertFails(
    aliceDb.collection("call_sessions").doc(callId).collection("gifts").doc("g1").update({ coinCost: 0 })
  );
  await assertFails(
    aliceDb.collection("call_sessions").doc(callId).collection("gifts").doc("g1").delete()
  );

  // Room chat @mention notification with roomId succeeds; oversized roomId rejected
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_mention_1").set({
      userId: BOB_UID,
      type: "room_mention",
      title: "Alice mentioned you",
      body: "In Midnight Lounge: @Bob hop on stage!",
      actorId: ALICE_UID,
      actorName: "Alice",
      roomId: "room_midnight_1",
      read: false,
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_mention_bad").set({
      userId: BOB_UID,
      type: "room_mention",
      title: "Alice mentioned you",
      body: "Oversized room id",
      actorId: ALICE_UID,
      actorName: "Alice",
      roomId: "r".repeat(130),
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_mention_1").update({ read: true })
  );
});

test("Kotlin takeSeat with voteUids, 5-vote seat auto-removal, room lock toggle, and live presence rules enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const v1Db = testEnv.authenticatedContext("voter_1").firestore();
  const v2Db = testEnv.authenticatedContext("voter_2").firestore();
  const v3Db = testEnv.authenticatedContext("voter_3").firestore();
  const v4Db = testEnv.authenticatedContext("voter_4").firestore();
  const v5Db = testEnv.authenticatedContext("voter_5").firestore();
  const bigBossDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 5000);
  const roomId = "room_vote_presence_1";
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).set(validRoomPayload(ALICE_UID, { roomLockMode: "open" }))
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("1").set(validSeatPayload(roomId, 1))
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("2").set(validSeatPayload(roomId, 2))
  );

  // Room Lock is disabled by default for owners until BIG BOSS enables roomLockEnabledForOwners
  await assertFails(
    aliceDb.collection("rooms").doc(roomId).update({
      roomLockMode: "full_lock",
      status: "locked",
      updatedAt: new Date(Date.now() - 4000),
    })
  );
  await assertSucceeds(
    bigBossDb.collection("platform_settings").doc("runtime").set({
      roomCreationMinLevel: 30,
      maxRoomMembers: 50,
      maxRoomSpeakers: 10,
      roomLockEnabledForOwners: true,
      updatedBy: ADMIN_UID,
      updatedAt: new Date(Date.now() - 3800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).update({
      roomLockMode: "admins_members_only",
      status: "locked",
      updatedAt: new Date(Date.now() - 3600),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).update({
      roomLockMode: "open",
      status: "active",
      updatedAt: new Date(Date.now() - 3500),
    })
  );

  // Exact Kotlin RoomRepository.takeSeat payload (including voteUids: []) succeeds for regular user Bob
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 3,
      occupantPremium: false,
      occupantLocked: false,
      micPermission: "allowed",
      seatedAtEpochMs: Date.now() - 60000,
      voteUids: [],
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      speakerCount: 1,
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      peakConcurrentListeners: 2,
      updatedAt: new Date(Date.now() - 2900),
    })
  );

  // Bob cannot vote on his own seat
  await assertFails(
    bobDb.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      voteUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 2800),
    })
  );

  // Votes 1..4 by unique users succeed; 5th unique vote auto-removes Bob from seat (NOT from room)
  await assertSucceeds(
    v1Db.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      voteUids: ["voter_1"],
      updatedAt: new Date(Date.now() - 2500),
    })
  );
  await assertSucceeds(
    v2Db.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      voteUids: ["voter_1", "voter_2"],
      updatedAt: new Date(Date.now() - 2400),
    })
  );
  await assertSucceeds(
    v3Db.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      voteUids: ["voter_1", "voter_2", "voter_3"],
      updatedAt: new Date(Date.now() - 2300),
    })
  );
  await assertSucceeds(
    v4Db.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      voteUids: ["voter_1", "voter_2", "voter_3", "voter_4"],
      updatedAt: new Date(Date.now() - 2200),
    })
  );
  await assertSucceeds(
    v5Db.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      occupantLocked: false,
      micPermission: "allowed",
      seatedAtEpochMs: 0,
      voteUids: [],
      updatedAt: new Date(Date.now() - 2100),
    })
  );

  // Live room presence heartbeat create/update/delete for self succeeds; spoofing another user fails
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("presence").doc(BOB_UID).set({
      roomId,
      userId: BOB_UID,
      displayName: "Bob",
      lastActiveEpochMs: Date.now() - 1000,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc(roomId).collection("presence").doc(ALICE_UID).set({
      roomId,
      userId: ALICE_UID,
      displayName: "Spoof",
      lastActiveEpochMs: Date.now() - 1000,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("presence").doc(BOB_UID).delete()
  );
});

test("Legacy/empty room joinRoomById, takeSeat, voted-seat leaveRoom, and owner closeRoom succeed while preserving zero-trust bounds", async () => {
  const ownerDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const memberDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("room_admin_uid").firestore();
  const legacyRoomId = "legacy_room_hihggg";
  const now = new Date(Date.now() - 2000);

  // Seed a legacy room document with empty memberUids, empty roomLockMode, null optional fields, and an extra legacy key
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("rooms").doc(legacyRoomId).set({
      ownerId: ALICE_UID,
      ownerUsername: "Vikash",
      title: "hihggg",
      description: "",
      roomCode: "VD355038",
      category: "Chill",
      backgroundThemeId: null,
      visibility: "public",
      status: "active",
      roomLockMode: "",
      maxMembers: 50,
      maxSpeakers: 10,
      memberCount: 0,
      speakerCount: 0,
      announcementLocked: false,
      announcementText: "",
      announcementBy: "",
      memberUids: [],
      approvedMemberUids: [ALICE_UID, "room_admin_uid"],
      adminUids: ["room_admin_uid"],
      bannedUids: null,
      peakConcurrentListeners: null,
      totalRoomJoins: null,
      legacyExtraFlag: true,
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 5000),
    });
    await db.collection("rooms").doc(legacyRoomId).collection("seats").doc("1").set({
      roomId: legacyRoomId,
      seatNumber: 1,
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      seatLocked: false,
      occupantLocked: null,
      micPermission: "allowed",
      seatedAtEpochMs: null,
      voteUids: null,
      legacySeatField: "v1",
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  // Owner, Room Admin, and Regular Member can all join legacy room even when platform_settings/runtime does NOT exist
  await assertSucceeds(
    ownerDb.collection("rooms").doc(legacyRoomId).update({
      memberUids: [ALICE_UID],
      memberCount: 1,
      peakConcurrentListeners: 1,
      totalRoomJoins: 1,
      updatedAt: new Date(Date.now() - 1800),
    })
  );
  await assertSucceeds(
    adminDb.collection("rooms").doc(legacyRoomId).update({
      memberUids: [ALICE_UID, "room_admin_uid"],
      memberCount: 2,
      peakConcurrentListeners: 2,
      totalRoomJoins: 2,
      updatedAt: new Date(Date.now() - 1600),
    })
  );
  await assertSucceeds(
    memberDb.collection("rooms").doc(legacyRoomId).update({
      memberUids: [ALICE_UID, "room_admin_uid", BOB_UID],
      memberCount: 3,
      peakConcurrentListeners: 3,
      totalRoomJoins: 3,
      updatedAt: new Date(Date.now() - 1400),
    })
  );

  // Regular member cannot inject unknown fields or kick another member from memberUids
  await assertFails(
    memberDb.collection("rooms").doc(legacyRoomId).update({
      injectedBadField: "evil",
      updatedAt: new Date(Date.now() - 1300),
    })
  );
  await assertFails(
    memberDb.collection("rooms").doc(legacyRoomId).update({
      memberUids: [BOB_UID],
      memberCount: 1,
      updatedAt: new Date(Date.now() - 1250),
    })
  );

  // Regular member can take legacy seat #1, receive a vote, and vacate on leaveRoom (clearing voteUids: [])
  await assertSucceeds(
    memberDb.collection("rooms").doc(legacyRoomId).collection("seats").doc("1").update({
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 4,
      occupantPremium: false,
      occupantLocked: false,
      micPermission: "allowed",
      seatedAtEpochMs: Date.now() - 2000,
      voteUids: [],
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  await assertSucceeds(
    ownerDb.collection("rooms").doc(legacyRoomId).collection("seats").doc("1").update({
      voteUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 1100),
    })
  );
  await assertSucceeds(
    memberDb.collection("rooms").doc(legacyRoomId).collection("seats").doc("1").update({
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      occupantLocked: false,
      micPermission: "allowed",
      seatedAtEpochMs: 0,
      voteUids: [],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can still close the room (clearing memberUids) even when roomLockEnabledForOwners is disabled
  await assertSucceeds(
    ownerDb.collection("rooms").doc(legacyRoomId).update({
      status: "closed",
      memberUids: [],
      memberCount: 0,
      speakerCount: 0,
      updatedAt: now,
    })
  );
});

test("Profile online presence, 5-vote 10-min temp ban (owner immune, admin removable, owner unban), seat_offers, and typing indicators enforced", async () => {
  const ownerDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const roomAdminUid = "room_admin_uid";
  const roomAdminDb = testEnv.authenticatedContext(roomAdminUid).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const v1Db = testEnv.authenticatedContext("voter_1").firestore();
  const v2Db = testEnv.authenticatedContext("voter_2").firestore();
  const v3Db = testEnv.authenticatedContext("voter_3").firestore();
  const v4Db = testEnv.authenticatedContext("voter_4").firestore();
  const v5Db = testEnv.authenticatedContext("voter_5").firestore();
  const now = new Date(Date.now() - 2000);

  // 1. Profile online presence update
  await assertSucceeds(
    ownerDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    ownerDb.collection("profiles").doc(ALICE_UID).update({
      online: true,
      lastSeenEpochMs: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({
      online: false,
      lastSeenEpochMs: Date.now() - 400,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 2. Room with Owner (Alice) on Seat 1 and Room Admin on Seat 2
  const roomId = "room_tempban_offers_1";
  await assertSucceeds(
    ownerDb.collection("rooms").doc(roomId).set(
      validRoomPayload(ALICE_UID, {
        adminUids: [roomAdminUid],
        memberUids: [ALICE_UID, roomAdminUid, BOB_UID],
        memberCount: 3,
        speakerCount: 2,
      })
    )
  );
  await assertSucceeds(
    ownerDb.collection("rooms").doc(roomId).collection("seats").doc("1").set(
      validSeatPayload(roomId, 1, {
        occupantId: ALICE_UID,
        occupantName: "Alice",
        occupantLevel: 30,
        voteUids: [],
      })
    )
  );
  await assertSucceeds(
    ownerDb.collection("rooms").doc(roomId).collection("seats").doc("2").set(
      validSeatPayload(roomId, 2, {
        occupantId: roomAdminUid,
        occupantName: "AdminOne",
        occupantLevel: 12,
        voteUids: ["voter_1", "voter_2", "voter_3", "voter_4"],
      })
    )
  );

  // Room Owner CANNOT be voted out
  await assertFails(
    v1Db.collection("rooms").doc(roomId).collection("seats").doc("1").update({
      voteUids: ["voter_1"],
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertFails(
    v5Db.collection("rooms").doc(roomId).update({
      tempBans: { [ALICE_UID]: Date.now() + 600000 },
      tempBanNames: { [ALICE_UID]: "Alice" },
      memberUids: [roomAdminUid, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Room Admin CAN be voted out on 5th vote -> clears seat + 10-min temp ban on room
  await assertSucceeds(
    v5Db.collection("rooms").doc(roomId).collection("seats").doc("2").update({
      occupantId: "",
      occupantName: "",
      occupantLevel: 0,
      occupantPremium: false,
      occupantLocked: false,
      micPermission: "allowed",
      seatedAtEpochMs: 0,
      voteUids: [],
      updatedAt: new Date(Date.now() - 1400),
    })
  );
  const banExpiry = Date.now() + 600000;
  await assertSucceeds(
    v5Db.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      speakerCount: 1,
      tempBans: { [roomAdminUid]: banExpiry },
      tempBanNames: { [roomAdminUid]: "AdminOne" },
      updatedAt: new Date(Date.now() - 1300),
    })
  );

  // Temp-banned user CANNOT rejoin while ban is active
  await assertFails(
    roomAdminDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID, roomAdminUid],
      memberCount: 3,
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Room Owner removes the temp ban early -> user can rejoin
  await assertSucceeds(
    ownerDb.collection("rooms").doc(roomId).update({
      tempBans: {},
      tempBanNames: {},
      updatedAt: new Date(Date.now() - 1100),
    })
  );
  await assertSucceeds(
    roomAdminDb.collection("rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID, roomAdminUid],
      memberCount: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3. Seat Offers: Owner/Admin can offer seat to Bob; non-admin cannot; Bob can read & delete own offer
  const offerPayload = {
    roomId,
    targetUserId: BOB_UID,
    targetName: "Bob",
    offeredByUid: roomAdminUid,
    offeredByName: "AdminOne",
    seatNumber: 2,
    createdAtEpochMs: Date.now() - 900,
    createdAt: now,
  };
  await assertFails(
    bobDb.collection("rooms").doc(roomId).collection("seat_offers").doc(BOB_UID).set({
      ...offerPayload,
      offeredByUid: BOB_UID,
    })
  );
  await assertSucceeds(
    roomAdminDb.collection("rooms").doc(roomId).collection("seat_offers").doc(BOB_UID).set(offerPayload)
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seat_offers").doc(BOB_UID).get()
  );
  await assertFails(
    v1Db.collection("rooms").doc(roomId).collection("seat_offers").doc(BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("seat_offers").doc(BOB_UID).delete()
  );

  // 4. Room Typing Indicators: self write/delete allowed, spoofing denied
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("typing").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      typing: true,
      updatedAtEpochMs: Date.now() - 500,
      updatedAt: now,
    })
  );
  await assertFails(
    v1Db.collection("rooms").doc(roomId).collection("typing").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Spoof",
      typing: true,
      updatedAtEpochMs: Date.now() - 500,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("typing").doc(BOB_UID).delete()
  );
});

test("Inbox image & screenshot_alert messages, DM typing indicators, and blocked-friend one-last-chance message enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 2000);
  const convId = "conv_features_ab";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Hello",
      lastSenderId: ALICE_UID,
      unreadByUids: [BOB_UID],
      blockedByUid: "",
      blockedByName: "",
      lastChanceUsed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 1. Image message & screenshot_alert message succeed for participants
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("img_1").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Photo",
      messageType: "image",
      imageDataBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8/5+hHgAHggJ/PchI7wAAAABJRU5ErkJggg==",
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("ss_1").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: BOB_UID,
      senderName: "Bob",
      content: "Screenshot taken by Bob",
      messageType: "screenshot_alert",
      read: false,
      createdAt: now,
    })
  );

  // 2. DM Typing indicator: participants can write own & list; outsider Charlie denied
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("typing").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      typing: true,
      updatedAtEpochMs: Date.now() - 500,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("typing").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("typing").get()
  );

  // 3. Alice blocks Bob -> Bob gets exactly 1 last-chance message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      blockedByUid: ALICE_UID,
      blockedByName: "Alice",
      lastChanceUsed: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Bob cannot spoof unblock
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      blockedByUid: "",
      blockedByName: "",
      lastChanceUsed: false,
      updatedAt: new Date(Date.now() - 900),
    })
  );
  // Bob sends 1 last-chance message -> flips lastChanceUsed: false -> true
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      lastMessage: "Sorry, take care!",
      lastSenderId: BOB_UID,
      unreadByUids: [ALICE_UID],
      lastChanceUsed: true,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  // Second last-chance update by Bob MUST fail because lastChanceUsed is already true
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      lastMessage: "One more message",
      lastSenderId: BOB_UID,
      unreadByUids: [ALICE_UID],
      lastChanceUsed: true,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  // Alice unblocks Bob -> allowed
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      blockedByUid: "",
      blockedByName: "",
      lastChanceUsed: false,
      updatedAt: new Date(Date.now() - 600),
    })
  );
});

test("Play Store account deletion: user can delete own profile & private data, cross-user deletion blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      linkedProvider: "google.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("wallet").set({
      userId: ALICE_UID,
      coinBalance: 500,
      totalSpentCoins: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob CANNOT delete Alice's profile or private account
  await assertFails(bobDb.collection("profiles").doc(ALICE_UID).delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").delete()
  );

  // Alice CAN delete her own private account, wallet, and profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("wallet").delete()
  );
  await assertSucceeds(aliceDb.collection("profiles").doc(ALICE_UID).delete());
});

test("1-Active-Room-Per-User lock, Device Multi-Account Ban (4th+ account), Vote-to-Admin, and Mutual Call Reconnect rules enforced", async () => {
  const u1Db = testEnv.authenticatedContext("dev_user_1").firestore();
  const u2Db = testEnv.authenticatedContext("dev_user_2").firestore();
  const u3Db = testEnv.authenticatedContext("dev_user_3").firestore();
  const u4Db = testEnv.authenticatedContext("dev_user_4").firestore();
  const v1Db = testEnv.authenticatedContext("admin_voter_1").firestore();
  const outsiderDb = testEnv.authenticatedContext("outsider_uid").firestore();
  const bigBossDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const deviceHash = "sha256_device_fingerprint_99887766554433221100";

  // 1. Seed profiles for 4 accounts on same device
  for (const [uid, db] of [
    ["dev_user_1", u1Db],
    ["dev_user_2", u2Db],
    ["dev_user_3", u3Db],
    ["dev_user_4", u4Db],
  ]) {
    await assertSucceeds(
      db.collection("profiles").doc(uid).set(validProfilePayload(uid, { deviceIdHash: deviceHash }))
    );
  }

  // Register 1st, 2nd, 3rd accounts in device_registry -> allowed
  const t0 = Date.now() - 5000;
  await assertSucceeds(
    u1Db.collection("device_registry").doc(deviceHash).set({
      deviceHash,
      accountUids: ["dev_user_1"],
      accountFirstSeenMs: { dev_user_1: t0 },
      bannedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    u2Db.collection("device_registry").doc(deviceHash).update({
      accountUids: ["dev_user_1", "dev_user_2"],
      accountFirstSeenMs: { dev_user_1: t0, dev_user_2: t0 + 100 },
      bannedUids: [],
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    u3Db.collection("device_registry").doc(deviceHash).update({
      accountUids: ["dev_user_1", "dev_user_2", "dev_user_3"],
      accountFirstSeenMs: { dev_user_1: t0, dev_user_2: t0 + 100, dev_user_3: t0 + 200 },
      bannedUids: [],
      updatedAt: new Date(Date.now() - 1400),
    })
  );

  // 4th account registers -> appended to accountUids AND bannedUids; profile marked roomBanned = true
  await assertSucceeds(
    u4Db.collection("device_registry").doc(deviceHash).update({
      accountUids: ["dev_user_1", "dev_user_2", "dev_user_3", "dev_user_4"],
      accountFirstSeenMs: { dev_user_1: t0, dev_user_2: t0 + 100, dev_user_3: t0 + 200, dev_user_4: t0 + 300 },
      bannedUids: ["dev_user_4"],
      updatedAt: new Date(Date.now() - 1300),
    })
  );
  await assertSucceeds(
    u4Db.collection("profiles").doc("dev_user_4").update({
      roomBanned: true,
      roomBanReason: "More than 3 accounts detected on this device.",
      updatedAt: new Date(Date.now() - 1250),
    })
  );

  // 4th account CANNOT self-unban itself from rooms!
  await assertFails(
    u4Db.collection("profiles").doc("dev_user_4").update({
      roomBanned: false,
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  // 4th account CANNOT remove itself from device_registry.bannedUids!
  await assertFails(
    u4Db.collection("device_registry").doc(deviceHash).update({
      bannedUids: [],
      updatedAt: new Date(Date.now() - 1150),
    })
  );

  // 2. 1-Active-Room-Per-User Lock: dev_user_1 creates room_one + active lock
  await assertSucceeds(
    u1Db.collection("rooms").doc("room_one").set(validRoomPayload("dev_user_1"))
  );
  await assertSucceeds(
    u1Db.collection("user_active_rooms").doc("dev_user_1").set({
      ownerId: "dev_user_1",
      roomId: "room_one",
      deviceIdHash: deviceHash,
      active: true,
      createdAt: now,
      updatedAt: new Date(Date.now() - 1100),
    })
  );
  await assertSucceeds(
    u1Db.collection("rooms").doc("room_one").collection("seats").doc("1").set(validSeatPayload("room_one", 1))
  );

  // While room_one is active, dev_user_1 CANNOT create a 2nd room!
  await assertFails(
    u1Db.collection("rooms").doc("room_two").set(validRoomPayload("dev_user_1", { roomCode: "VD999111" }))
  );
  // And dev_user_1 CANNOT spoof-clear user_active_rooms while room_one is still active!
  await assertFails(
    u1Db.collection("user_active_rooms").doc("dev_user_1").update({
      active: false,
      roomId: "",
      updatedAt: new Date(Date.now() - 1050),
    })
  );

  // Banned 4th account CANNOT create a room AND CANNOT join room_one!
  await assertFails(
    u4Db.collection("rooms").doc("room_u4").set(validRoomPayload("dev_user_4", { roomCode: "VD444111" }))
  );
  await assertFails(
    u4Db.collection("rooms").doc("room_one").update({
      memberUids: ["dev_user_1", "dev_user_4"],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3. Vote-to-Admin: dev_user_2 & admin_voter_1 join room_one; outsider CANNOT vote; member voter casts vote & grants 30m tempAdmins + 1h cooldown
  await assertSucceeds(
    u2Db.collection("rooms").doc("room_one").update({
      memberUids: ["dev_user_1", "dev_user_2"],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 950),
    })
  );
  // Outsider who is NOT in room_one cannot cast a Vote-to-Admin update
  await assertFails(
    outsiderDb.collection("rooms").doc("room_one").update({
      adminVoteMap: { dev_user_2: ["outsider_uid"] },
      updatedAt: new Date(Date.now() - 940),
    })
  );
  await assertSucceeds(
    v1Db.collection("rooms").doc("room_one").update({
      memberUids: ["dev_user_1", "dev_user_2", "admin_voter_1"],
      memberCount: 3,
      updatedAt: new Date(Date.now() - 920),
    })
  );
  const futureExpiry = Date.now() + 30 * 60 * 1000;
  const futureCooldown = Date.now() + 90 * 60 * 1000;
  await assertSucceeds(
    v1Db.collection("rooms").doc("room_one").update({
      adminVoteMap: { dev_user_2: ["admin_voter_1"] },
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertSucceeds(
    v1Db.collection("rooms").doc("room_one").update({
      adminVoteMap: {},
      tempAdmins: { dev_user_2: futureExpiry },
      tempAdminCooldowns: { dev_user_2: futureCooldown },
      updatedAt: new Date(Date.now() - 850),
    })
  );
  // Temp Admin dev_user_2 can now moderate Seat #1 (e.g. lock seat) while tempAdmins is active!
  await assertSucceeds(
    u2Db.collection("rooms").doc("room_one").collection("seats").doc("1").update({
      seatLocked: true,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Once dev_user_1 closes room_one, they CAN clear user_active_rooms and create room_two
  await assertSucceeds(
    u1Db.collection("rooms").doc("room_one").update({
      status: "closed",
      memberUids: [],
      memberCount: 0,
      speakerCount: 0,
      updatedAt: new Date(Date.now() - 750),
    })
  );
  await assertSucceeds(
    u1Db.collection("user_active_rooms").doc("dev_user_1").update({
      active: false,
      roomId: "",
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertSucceeds(
    u1Db.collection("rooms").doc("room_two").set(validRoomPayload("dev_user_1", { roomCode: "VD999222" }))
  );

  // BIG BOSS can unban dev_user_4 if ever needed
  await assertSucceeds(
    bigBossDb.collection("profiles").doc("dev_user_4").update({
      roomBanned: false,
      updatedAt: new Date(Date.now() - 650),
    })
  );

  // 4. Mutual Call Reconnects: participants can read/write; outsider denied
  const pairId = "dev_user_1_dev_user_2";
  await assertSucceeds(
    u1Db.collection("call_reconnects").doc(pairId).set({
      participantIds: ["dev_user_1", "dev_user_2"],
      requesterUids: ["dev_user_1"],
      user1Id: "dev_user_1",
      user1Name: "User 1",
      user2Id: "dev_user_2",
      user2Name: "User 2",
      callSessionId: "",
      expiresAtEpochMs: Date.now() + 120000,
      createdAt: now,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    u2Db.collection("call_reconnects").doc(pairId).update({
      requesterUids: ["dev_user_1", "dev_user_2"],
      callSessionId: "reconnected_call_1",
      expiresAtEpochMs: Date.now() + 120000,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(outsiderDb.collection("call_reconnects").doc(pairId).get());
  await assertFails(
    outsiderDb.collection("call_reconnects").doc(pairId).update({
      callSessionId: "hijack",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Voice rooms: YouTube watch-together playback is strictly Room Owner/Admin on Seat #1, setting-gated, and validated", async () => {
  const ownerId = "yt_owner_1";
  const roomAdminId = "yt_room_admin_1";
  const memberId = "yt_member_1";
  const roomId = "yt_room_1";

  const seatOneDoc = (occupantId, occupied) => ({
    roomId,
    seatNumber: 1,
    occupantId: occupied ? occupantId : "",
    occupantName: occupied ? occupantId : "",
    occupantLevel: occupied ? 10 : 0,
    occupantPremium: false,
    seatLocked: false,
    occupantLocked: false,
    micPermission: "allowed",
    seatedAtEpochMs: occupied ? Date.now() - 2000 : 0,
    voteUids: [],
    updatedAt: new Date(Date.now() - 2000),
  });

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("rooms").doc(roomId).set(
      validRoomPayload(ownerId, {
        roomCode: "YT777111",
        adminUids: [roomAdminId],
        memberUids: [ownerId, roomAdminId, memberId],
        memberCount: 3,
      })
    );
    await db.collection("rooms").doc(roomId).collection("seats").doc("1").set(seatOneDoc("", false));
  });

  const ownerDb = testEnv.authenticatedContext(ownerId).firestore();
  const roomAdminDb = testEnv.authenticatedContext(roomAdminId).firestore();
  const memberDb = testEnv.authenticatedContext(memberId).firestore();
  const bigBossDb = testEnv.authenticatedContext("bigboss_yt", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Owner CANNOT play a video while youtubeEnabled is still false
  await assertFails(
    ownerDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "dQw4w9WgXcQ",
      youtubeVideoTitle: "Sample Video",
      youtubePlaying: true,
      youtubePositionSeconds: 0,
      youtubeUpdatedAtEpochMs: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Room Admin and regular Member CANNOT enable YouTube setting
  await assertFails(
    roomAdminDb.collection("rooms").doc(roomId).update({
      youtubeEnabled: true,
      updatedAt: new Date(Date.now() - 1400),
    })
  );
  await assertFails(
    memberDb.collection("rooms").doc(roomId).update({
      youtubeEnabled: true,
      updatedAt: new Date(Date.now() - 1350),
    })
  );

  // Room Owner CAN enable YouTube playback from Room Settings (even while not seated on Seat #1)
  await assertSucceeds(
    ownerDb.collection("rooms").doc(roomId).update({
      youtubeEnabled: true,
      updatedAt: new Date(Date.now() - 1300),
    })
  );

  // Owner NOT seated on Seat #1 CANNOT start/change songs (and cannot bypass by bundling title)
  await assertFails(
    ownerDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "dQw4w9WgXcQ",
      youtubeVideoTitle: "Owner Not On Seat 1",
      youtubePlaying: true,
      youtubePositionSeconds: 0,
      youtubeUpdatedAtEpochMs: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1280),
    })
  );
  await assertFails(
    ownerDb.collection("rooms").doc(roomId).update({
      title: "Sneaky Bypass Title",
      youtubeVideoId: "dQw4w9WgXcQ",
      youtubePlaying: true,
      updatedAt: new Date(Date.now() - 1270),
    })
  );

  // Room Admin NOT seated on Seat #1 CANNOT load or control YouTube videos
  await assertFails(
    roomAdminDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "dQw4w9WgXcQ",
      youtubeVideoTitle: "Admin Not On Seat 1",
      youtubePlaying: true,
      updatedAt: new Date(Date.now() - 1250),
    })
  );

  // Regular Member EVEN WHEN seated on Seat #1 CANNOT control YouTube videos
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc(roomId).collection("seats").doc("1").set(seatOneDoc(memberId, true));
  });
  await assertFails(
    memberDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "dQw4w9WgXcQ",
      youtubeVideoTitle: "Member On Seat 1",
      youtubePlaying: true,
      youtubePositionSeconds: 0,
      youtubeUpdatedAtEpochMs: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Seat Owner on Seat #1 -> Invalid videoId/thumbnail still rejected, valid playback succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc(roomId).collection("seats").doc("1").set(seatOneDoc(ownerId, true));
  });
  await assertFails(
    ownerDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "javascript:alert(1)",
      youtubeVideoTitle: "Bad ID",
      youtubePlaying: true,
      updatedAt: new Date(Date.now() - 1150),
    })
  );
  await assertFails(
    ownerDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "dQw4w9WgXcQ",
      youtubeThumbnailUrl: "http://127.0.0.1/evil.jpg",
      updatedAt: new Date(Date.now() - 1120),
    })
  );
  await assertSucceeds(
    ownerDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "dQw4w9WgXcQ",
      youtubeVideoTitle: "Official Music Video",
      youtubeChannelTitle: "Music Channel",
      youtubeThumbnailUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
      youtubePlaying: true,
      youtubePositionSeconds: 0,
      youtubeUpdatedAtEpochMs: Date.now() - 1000,
      youtubeStartedBy: "RoomOwner",
      updatedAt: new Date(Date.now() - 1100),
    })
  );
  await assertSucceeds(
    ownerDb.collection("rooms").doc(roomId).update({
      youtubePlaying: false,
      youtubePositionSeconds: 42,
      youtubeUpdatedAtEpochMs: Date.now() - 950,
      updatedAt: new Date(Date.now() - 1050),
    })
  );

  // Seat Room Admin on Seat #1 -> Room Admin CAN change, pause, and stop songs
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc(roomId).collection("seats").doc("1").set(seatOneDoc(roomAdminId, true));
  });
  await assertSucceeds(
    roomAdminDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "kJQP7kiw5Fk",
      youtubeVideoTitle: "Second Song By Room Admin",
      youtubeChannelTitle: "Music Channel",
      youtubeThumbnailUrl: "https://i.ytimg.com/vi/kJQP7kiw5Fk/hqdefault.jpg",
      youtubePlaying: true,
      youtubePositionSeconds: 0,
      youtubeUpdatedAtEpochMs: Date.now() - 920,
      youtubeStartedBy: "RoomAdmin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    roomAdminDb.collection("rooms").doc(roomId).update({
      youtubePlaying: false,
      youtubePositionSeconds: 15,
      youtubeUpdatedAtEpochMs: Date.now() - 910,
      updatedAt: new Date(Date.now() - 980),
    })
  );
  // Owner (now off Seat #1) CANNOT pause while Room Admin is on Seat #1
  await assertFails(
    ownerDb.collection("rooms").doc(roomId).update({
      youtubePlaying: true,
      youtubePositionSeconds: 16,
      youtubeUpdatedAtEpochMs: Date.now() - 905,
      updatedAt: new Date(Date.now() - 960),
    })
  );

  // Even BIG BOSS Safety Admin CANNOT start/change songs while NOT seated on Seat #1
  await assertFails(
    bigBossDb.collection("rooms").doc(roomId).update({
      youtubeVideoId: "BddP6PYo2gs",
      youtubeVideoTitle: "BigBoss Off Seat 1",
      youtubePlaying: true,
      youtubePositionSeconds: 0,
      youtubeUpdatedAtEpochMs: Date.now() - 903,
      updatedAt: new Date(Date.now() - 940),
    })
  );

  // BIG BOSS Safety Admin CAN emergency-stop/disable YouTube for moderation override
  await assertSucceeds(
    bigBossDb.collection("rooms").doc(roomId).update({
      youtubeEnabled: false,
      youtubeVideoId: "",
      youtubeVideoTitle: "",
      youtubeChannelTitle: "",
      youtubeThumbnailUrl: "",
      youtubePlaying: false,
      youtubePositionSeconds: 0,
      youtubeUpdatedAtEpochMs: 0,
      youtubeStartedBy: "",
      updatedAt: new Date(Date.now() - 900),
    })
  );
});

test("Inbox Shared TV Co-Browse enforces explicit peer acceptance, URL validation, and participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_cobrowse").firestore();
  const now = new Date(Date.now() - 5000);
  const convId = "conv_cobrowse_ab";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Hey!",
      blockedByUid: "",
      blockedByName: "",
      lastChanceUsed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 1. Alice CANNOT self-accept a TV session directly without Bob accepting
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "accepted",
      coBrowseInitiatorId: ALICE_UID,
      coBrowseInitiatorName: "Alice",
      coBrowseAcceptedBy: ALICE_UID,
      coBrowseUrl: "https://www.google.com/",
      coBrowseUpdatedBy: ALICE_UID,
      coBrowseUpdatedByName: "Alice",
      coBrowseNonce: Date.now(),
      updatedAt: new Date(Date.now() - 1800),
    })
  );

  // 2. Dangerous non-HTTP(S) schemes (javascript:, file:) are rejected
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "pending",
      coBrowseInitiatorId: ALICE_UID,
      coBrowseInitiatorName: "Alice",
      coBrowseAcceptedBy: "",
      coBrowseUrl: "javascript:alert(1)",
      coBrowseUpdatedBy: ALICE_UID,
      coBrowseUpdatedByName: "Alice",
      coBrowseNonce: Date.now(),
      updatedAt: new Date(Date.now() - 1700),
    })
  );

  // 3. Alice initiates a valid pending TV browser request
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "pending",
      coBrowseInitiatorId: ALICE_UID,
      coBrowseInitiatorName: "Alice",
      coBrowseAcceptedBy: "",
      coBrowseUrl: "https://www.google.com/search?q=lofi+beats",
      coBrowseUpdatedBy: ALICE_UID,
      coBrowseUpdatedByName: "Alice",
      coBrowseNonce: Date.now(),
      coBrowsePlaying: false,
      coBrowsePositionSec: 0,
      updatedAt: new Date(Date.now() - 1600),
    })
  );

  // 4. Alice still CANNOT self-accept her own pending request
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "accepted",
      coBrowseAcceptedBy: ALICE_UID,
      coBrowseNonce: Date.now(),
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // 5. Outsider Charlie CANNOT accept or read Alice-Bob TV session
  await assertFails(
    charlieDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "accepted",
      coBrowseAcceptedBy: "charlie_cobrowse",
      coBrowseNonce: Date.now(),
      updatedAt: new Date(Date.now() - 1450),
    })
  );

  // 6. Bob explicitly accepts the pending TV session -> succeeds!
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "accepted",
      coBrowseAcceptedBy: BOB_UID,
      coBrowseUpdatedBy: BOB_UID,
      coBrowseUpdatedByName: "Bob",
      coBrowseNonce: Date.now(),
      updatedAt: new Date(Date.now() - 1400),
    })
  );

  // 7. Once accepted, ONLY the host (Alice) can search/navigate/control playback — Bob is strictly viewer-only!
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      coBrowseUrl: "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
      coBrowseUpdatedBy: BOB_UID,
      coBrowseUpdatedByName: "Bob",
      coBrowseNonce: Date.now(),
      coBrowsePlaying: true,
      coBrowsePositionSec: 15,
      updatedAt: new Date(Date.now() - 1300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      coBrowseUrl: "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
      coBrowseUpdatedBy: ALICE_UID,
      coBrowseUpdatedByName: "Alice",
      coBrowseNonce: Date.now(),
      coBrowsePlaying: true,
      coBrowsePositionSec: 15,
      updatedAt: new Date(Date.now() - 1250),
    })
  );

  // 8. Either participant (including viewer Bob) can leave/close the TV session -> resets cleanly to off
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "off",
      coBrowseInitiatorId: "",
      coBrowseInitiatorName: "",
      coBrowseAcceptedBy: "",
      coBrowseUrl: "",
      coBrowseUpdatedBy: BOB_UID,
      coBrowseUpdatedByName: "Bob",
      coBrowseNonce: Date.now(),
      coBrowsePlaying: false,
      coBrowsePositionSec: 0,
      updatedAt: new Date(Date.now() - 1100),
    })
  );

  // 9. Vice versa: Bob turns TV ON and Alice accepts -> now ONLY Bob operates TV and Alice is viewer-only!
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "pending",
      coBrowseInitiatorId: BOB_UID,
      coBrowseInitiatorName: "Bob",
      coBrowseAcceptedBy: "",
      coBrowseUrl: "https://www.google.com/",
      coBrowseUpdatedBy: BOB_UID,
      coBrowseUpdatedByName: "Bob",
      coBrowseNonce: Date.now(),
      coBrowsePlaying: false,
      coBrowsePositionSec: 0,
      updatedAt: new Date(Date.now() - 1050),
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      coBrowseStatus: "accepted",
      coBrowseAcceptedBy: ALICE_UID,
      coBrowseUpdatedBy: ALICE_UID,
      coBrowseUpdatedByName: "Alice",
      coBrowseNonce: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      coBrowseUrl: "https://en.m.wikipedia.org/wiki/Music",
      coBrowseUpdatedBy: ALICE_UID,
      coBrowseUpdatedByName: "Alice",
      coBrowseNonce: Date.now(),
      updatedAt: new Date(Date.now() - 950),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      coBrowseUrl: "https://en.m.wikipedia.org/wiki/Music",
      coBrowseUpdatedBy: BOB_UID,
      coBrowseUpdatedByName: "Bob",
      coBrowseNonce: Date.now(),
      updatedAt: new Date(Date.now() - 900),
    })
  );
});

test("Inbox Voice Messages: participants can send valid AAC voice notes, oversized/outsider writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 2000);
  const convId = "conv_voice_alice_bob";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Hey!",
      lastSenderId: ALICE_UID,
      unreadByUids: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // 1. Valid voice note succeeds
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("vm_1").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Voice message (0:08)",
      messageType: "voice",
      audioDataBase64: "AAAAHGZ0eXBNNEIgAAAAAE00QiBtcDQyaXNvbQ==",
      audioDurationMs: 8000,
      audioMimeType: "audio/mp4",
      read: false,
      createdAt: new Date(Date.now() - 1500),
    })
  );

  // 2. Recipient Bob can read the voice message
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("vm_1").get()
  );

  // 3. Outsider Charlie cannot read or write voice messages
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("vm_1").get()
  );

  // 4. Duration exceeding 65,000 ms is rejected
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("vm_too_long").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Voice message (2:00)",
      messageType: "voice",
      audioDataBase64: "AAAAHGZ0eXBNNEI=",
      audioDurationMs: 120000,
      audioMimeType: "audio/mp4",
      read: false,
      createdAt: new Date(Date.now() - 1400),
    })
  );

  // 5. Audio payload exceeding 340,000 chars is rejected
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("vm_oversize").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Voice message (0:59)",
      messageType: "voice",
      audioDataBase64: "A".repeat(340001),
      audioDurationMs: 59000,
      audioMimeType: "audio/mp4",
      read: false,
      createdAt: new Date(Date.now() - 1300),
    })
  );
});

test("Daily Missions & Daily Check-In claims succeed atomically and reject tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const dateKey = "2026-12-04";

  // Seed Alice profile with legacy null optional fields to verify null-tolerant rules
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_vox",
      displayName: "Alice",
      bio: "Testing daily claims",
      avatarColorIndex: 2,
      anonymousMode: false,
      level: 1,
      totalXp: 0,
      premiumMember: false,
      accountStatus: "active",
      lastCheckInDate: null,
      roomBanReason: null,
      deviceIdHash: null,
      createdAt: created,
      updatedAt: created,
    });
  });

  // 1. Alice claims Daily Login Check-In (+2 XP, streak 1)
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 2,
      level: 2,
      dailyStreak: 1,
      lastCheckInDate: dateKey,
      totalCheckIns: 1,
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // 2. Alice creates today's daily mission progress doc
  const missionRef = aliceDb.collection("users").doc(ALICE_UID).collection("daily_missions").doc(dateKey);
  await assertSucceeds(
    missionRef.set({
      userId: ALICE_UID,
      dateKey,
      roomsJoined: 5,
      roomsShared: 3,
      roomMessagesSent: 10,
      seatsTaken: 2,
      giftsSent: 2,
      claimedMissionIds: [],
      bonusClaimed: false,
      createdAt: new Date(Date.now() - 3500),
      updatedAt: new Date(Date.now() - 3500),
    })
  );

  // 3. Alice claims a completed mission (+5 XP, capped level update <= +10)
  await assertSucceeds(
    missionRef.update({
      claimedMissionIds: ["join_rooms_5"],
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 7,
      level: 4,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // 4. Alice claims All-Clear Bonus
  await assertSucceeds(
    missionRef.update({
      bonusClaimed: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // 5. Reject un-claiming a previously claimed mission or tampering with level > +10
  await assertFails(
    missionRef.update({
      claimedMissionIds: [],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 12,
      level: 20,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 6. Cross-user Bob cannot read or update Alice's daily missions
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("daily_missions").doc(dateKey).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("daily_missions").doc(dateKey).update({
      bonusClaimed: true,
      updatedAt: new Date(Date.now() - 900),
    })
  );
});

test("Room Gift Sends (Free + Paid) succeed on legacy/drifted profiles and wallets, and reject tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 120000);
  const roomId = "room_gift_verify_1";

  // Seed a legacy/drifted high-level profile (extra legacy field + missing optional fields)
  // and a legacy wallet (extra legacy field) + active room
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "okk",
      displayName: "okk",
      bio: "",
      avatarColorIndex: 1,
      anonymousMode: false,
      level: 129,
      totalXp: 52000,
      premiumMember: false,
      accountStatus: "active",
      legacyExtraField: "from_older_version",
      createdAt: created,
      updatedAt: created,
    });
    await adminDb.collection("users").doc(ALICE_UID).collection("private").doc("wallet").set({
      userId: ALICE_UID,
      coinBalance: 500,
      totalSpentCoins: 100,
      legacyWalletTag: true,
      createdAt: created,
      updatedAt: created,
    });
    await adminDb.collection("rooms").doc(roomId).set(validRoomPayload(ALICE_UID));
  });

  // 1. Free gift in room: profile XP/level partial update + room gift message creation
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 52001,
      level: 129,
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("messages").doc("gift_msg_free_1").set({
      roomId,
      senderId: ALICE_UID,
      senderName: "okk",
      senderLevel: 129,
      senderRole: "owner",
      messageType: "gift",
      content: "👏 Sent Thunder Applause to Vikas (+1 XP)",
      giftName: "Thunder Applause",
      giftCoins: 0,
      createdAt: new Date(Date.now() - 3000),
    })
  );

  // 2. Paid gift in room: wallet deduction + wallet_transactions entry + profile XP update + gift message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("wallet").update({
      coinBalance: 475,
      totalSpentCoins: 125,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet_transactions").doc("tx_gift_1").set({
      userId: ALICE_UID,
      txType: "gift_sent",
      amount: -25,
      description: "Sent 🌹 Neon Rose to Vikas",
      createdAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 52004,
      level: 129,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("messages").doc("gift_msg_paid_1").set({
      roomId,
      senderId: ALICE_UID,
      senderName: "okk",
      senderLevel: 129,
      senderRole: "owner",
      messageType: "gift",
      content: "🌹 Sent Neon Rose to Vikas (+3 XP)",
      giftName: "Neon Rose",
      giftCoins: 25,
      createdAt: new Date(Date.now() - 2000),
    })
  );

  // 3. Reject excessive XP jump (> +25), negative wallet balance, or spoofed senderId
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      totalXp: 52500,
      level: 129,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("wallet").update({
      coinBalance: -10,
      totalSpentCoins: 135,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc(roomId).collection("messages").doc("spoof_gift_1").set({
      roomId,
      senderId: ALICE_UID,
      senderName: "okk",
      senderLevel: 129,
      senderRole: "owner",
      messageType: "gift",
      content: "Spoofed gift",
      giftName: "Neon Rose",
      giftCoins: 25,
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("wallet").update({
      coinBalance: 0,
      totalSpentCoins: 500,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("In-Room Social Games (Rapid Fire, Truth & Dare, Debatable Topics) rules enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const now = new Date(Date.now() - 3000);
  const roomId = "room_social_games_test";

  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).set(
      validRoomPayload(ALICE_UID, {
        memberUids: [ALICE_UID, BOB_UID, "charlie_uid"],
        memberCount: 3,
      })
    )
  );
  // Seed Seat #1 occupied by Bob
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("seats").doc("1").set({
      roomId,
      seatNumber: 1,
      occupantId: BOB_UID,
      occupantName: "Bob",
      occupantLevel: 5,
      occupantPremium: false,
      seatLocked: false,
      occupantLocked: false,
      micPermission: "allowed",
      seatedAtEpochMs: Date.now() - 5000,
      voteUids: [],
      updatedAt: now,
    })
  );

  // 1. Non-host, non-Seat-#1 Charlie CANNOT start a game
  const rapidFirePayload = {
    type: "rapid_fire",
    subMode: "",
    promptId: "rf_001",
    promptCategory: "bollywood",
    promptText: "Best comfort food at 2 AM?",
    optionA: "",
    optionB: "",
    targetUserId: BOB_UID,
    targetUserName: "Bob",
    targetSeatNumber: 1,
    score: 0,
    roundNumber: 1,
    timerDurationSec: 30,
    timerEndsAtEpochMs: Date.now() + 30000,
    startedByUid: ALICE_UID,
    startedByName: "Alice",
    usedPromptIds: ["rf_001"],
  };
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).update({
      activeGame: rapidFirePayload,
      debateVotes: {},
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // 2. Room Owner Alice CAN start Rapid Fire
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).update({
      activeGame: rapidFirePayload,
      debateVotes: {},
      updatedAt: new Date(Date.now() - 2400),
    })
  );

  // 3. Seat #1 occupant Bob CAN switch to Truth & Dare targeting Charlie
  const truthDarePayload = {
    type: "truth_dare",
    subMode: "truth",
    promptId: "td_t_001",
    promptCategory: "funny",
    promptText: "Sabse funny excuse jo tumne college/office mein diya?",
    optionA: "",
    optionB: "",
    targetUserId: "charlie_uid",
    targetUserName: "Charlie",
    targetSeatNumber: 2,
    score: 0,
    roundNumber: 1,
    timerDurationSec: 0,
    timerEndsAtEpochMs: 0,
    startedByUid: BOB_UID,
    startedByName: "Bob",
    usedPromptIds: ["td_t_001"],
  };
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      activeGame: truthDarePayload,
      debateVotes: {},
      updatedAt: new Date(Date.now() - 2300),
    })
  );

  // 4. Spotlighted speaker Charlie CAN pick Dare for their own turn (keeping type & targetUserId)
  await assertSucceeds(
    charlieDb.collection("rooms").doc(roomId).update({
      activeGame: {
        ...truthDarePayload,
        subMode: "dare",
        promptId: "td_d_001",
        promptText: "Sing 10 seconds of a Bollywood song on mic!",
        roundNumber: 2,
        usedPromptIds: ["td_t_001", "td_d_001"],
      },
      updatedAt: new Date(Date.now() - 2200),
    })
  );

  // Charlie CANNOT close the game (only host/admin/Seat #1 can)
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).update({
      activeGame: null,
      updatedAt: new Date(Date.now() - 2100),
    })
  );

  // 5. Alice starts a Debate topic; any non-banned user can cast ONLY their own A/B vote
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).update({
      activeGame: {
        type: "debate",
        subMode: "",
        promptId: "db_001",
        promptCategory: "chai_vs_coffee",
        promptText: "Late night exam prep: Cutting Chai or Black Coffee?",
        optionA: "Cutting Chai",
        optionB: "Black Coffee",
        targetUserId: "",
        targetUserName: "",
        targetSeatNumber: 0,
        score: 0,
        roundNumber: 1,
        timerDurationSec: 0,
        timerEndsAtEpochMs: 0,
        startedByUid: ALICE_UID,
        startedByName: "Alice",
        usedPromptIds: ["db_001"],
      },
      debateVotes: {},
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Charlie votes A -> allowed
  await assertSucceeds(
    charlieDb.collection("rooms").doc(roomId).update({
      debateVotes: { charlie_uid: "A" },
      updatedAt: new Date(Date.now() - 1900),
    })
  );

  // Bob votes B while preserving Charlie's vote -> allowed
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      debateVotes: { charlie_uid: "A", [BOB_UID]: "B" },
      updatedAt: new Date(Date.now() - 1800),
    })
  );

  // Charlie CANNOT tamper with Bob's vote -> denied
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).update({
      debateVotes: { charlie_uid: "A", [BOB_UID]: "A" },
      updatedAt: new Date(Date.now() - 1700),
    })
  );

  // Invalid vote side "C" -> denied
  await assertFails(
    aliceDb.collection("rooms").doc(roomId).update({
      debateVotes: { charlie_uid: "A", [BOB_UID]: "B", [ALICE_UID]: "C" },
      updatedAt: new Date(Date.now() - 1600),
    })
  );

  // 6. Owner Alice closes game cleanly and resets debateVotes -> allowed
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).update({
      activeGame: null,
      debateVotes: {},
      updatedAt: new Date(Date.now() - 1500),
    })
  );
});

test("Phase 3 & 4: directCallDnd, autoWipeChatMinutes, voiceProvider failover lock, youtube_queue, and hand_raises", async () => {
  const roomId = "room_phase34_suite";
  const now = new Date(Date.now() - 4000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, { username: "alice_p34", displayName: "Alice" }));
    await db.collection("profiles").doc(BOB_UID).set(validProfilePayload(BOB_UID, { username: "bob_p34", displayName: "Bob" }));
    await db.collection("profiles").doc("charlie_uid").set(validProfilePayload("charlie_uid", { username: "charlie_p34", displayName: "Charlie" }));
    await db.collection("rooms").doc(roomId).set(validRoomPayload(ALICE_UID, {
      title: "Phase 3 & 4 Room",
      roomCode: "P3488",
      memberUids: [ALICE_UID, BOB_UID, "charlie_uid"],
      memberCount: 3,
      adminUids: [BOB_UID],
      youtubeEnabled: true,
      autoWipeChatMinutes: 0,
      voiceProvider: "LIVEKIT",
      voiceProviderEpoch: 1,
      voiceChannelId: "vdaa-room-p3488",
      createdAt: now,
      updatedAt: now,
    }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();

  // 1. Profile directCallDnd: self-update allowed, cross-user update denied
  await assertSucceeds(
    bobDb.collection("profiles").doc(BOB_UID).update({
      directCallDnd: true,
      updatedAt: new Date(Date.now() - 3500),
    })
  );
  await assertFails(
    charlieDb.collection("profiles").doc(BOB_UID).update({
      directCallDnd: false,
      updatedAt: new Date(Date.now() - 3400),
    })
  );

  // 2. Room autoWipeChatMinutes: Owner can set [0, 5, 15, 60]; invalid value or non-owner denied
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).update({
      autoWipeChatMinutes: 15,
      updatedAt: new Date(Date.now() - 3300),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc(roomId).update({
      autoWipeChatMinutes: 42,
      updatedAt: new Date(Date.now() - 3200),
    })
  );
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).update({
      autoWipeChatMinutes: 5,
      updatedAt: new Date(Date.now() - 3100),
    })
  );

  // 3. Cascading voiceProvider epoch lock: Owner/Admin monotonic advance allowed; rollback or non-admin denied
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).update({
      voiceProvider: "AGORA",
      voiceProviderEpoch: 2,
      voiceChannelId: "vdaa-room-p3488",
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  // Epoch rollback (2 -> 1) denied
  await assertFails(
    bobDb.collection("rooms").doc(roomId).update({
      voiceProvider: "LIVEKIT",
      voiceProviderEpoch: 1,
      updatedAt: new Date(Date.now() - 2900),
    })
  );
  // Listener Charlie cannot hijack room voiceProvider
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).update({
      voiceProvider: "JITSI",
      voiceProviderEpoch: 3,
      updatedAt: new Date(Date.now() - 2800),
    })
  );

  // 4. Collaborative YouTube queue: listener suggests pending song, self-only upvote works, spoof fails, host approves
  const songDoc = {
    roomId,
    videoId: "dQw4w9WgXcQ",
    title: "Midnight Lo-Fi Beats",
    channelTitle: "Lo-Fi Radio",
    thumbnailUrl: "https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
    requestedByUid: "charlie_uid",
    requestedByName: "Charlie",
    upvoteUids: ["charlie_uid"],
    status: "pending",
    createdAtEpochMs: Date.now() - 2700,
    createdAt: new Date(Date.now() - 2700),
  };

  // Listener cannot self-approve on create
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).collection("youtube_queue").doc("song_bad").set({
      ...songDoc,
      status: "approved",
    })
  );

  // Listener CAN suggest pending song
  await assertSucceeds(
    charlieDb.collection("rooms").doc(roomId).collection("youtube_queue").doc("song_1").set(songDoc)
  );

  // Bob CAN upvote (adding only Bob's UID)
  await assertSucceeds(
    bobDb.collection("rooms").doc(roomId).collection("youtube_queue").doc("song_1").update({
      upvoteUids: ["charlie_uid", BOB_UID],
    })
  );

  // Charlie CANNOT spoof Alice's upvote or remove Bob's upvote
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).collection("youtube_queue").doc("song_1").update({
      upvoteUids: ["charlie_uid", ALICE_UID],
    })
  );

  // Listener Charlie CANNOT approve the song
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).collection("youtube_queue").doc("song_1").update({
      status: "approved",
    })
  );

  // Owner Alice CAN approve the song
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("youtube_queue").doc("song_1").update({
      status: "approved",
    })
  );

  // Requester Charlie CAN delete their own song request
  await assertSucceeds(
    charlieDb.collection("rooms").doc(roomId).collection("youtube_queue").doc("song_1").delete()
  );

  // 5. Raise-hand waitlist: listener raises own hand, cannot spoof another UID, owner can dismiss
  await assertSucceeds(
    charlieDb.collection("rooms").doc(roomId).collection("hand_raises").doc("charlie_uid").set({
      roomId,
      userId: "charlie_uid",
      displayName: "Charlie",
      level: 7,
      createdAtEpochMs: Date.now() - 2500,
      createdAt: new Date(Date.now() - 2500),
    })
  );

  // Charlie cannot raise hand on behalf of Bob
  await assertFails(
    charlieDb.collection("rooms").doc(roomId).collection("hand_raises").doc(BOB_UID).set({
      roomId,
      userId: BOB_UID,
      displayName: "Bob",
      level: 5,
      createdAtEpochMs: Date.now() - 2400,
      createdAt: new Date(Date.now() - 2400),
    })
  );

  // Owner Alice can dismiss Charlie's raised hand
  await assertSucceeds(
    aliceDb.collection("rooms").doc(roomId).collection("hand_raises").doc("charlie_uid").delete()
  );
});

test("Velvet Sofa Lounge, Couple Sanctuary, One-Bond 24h Cooling-Off Unlink, and Lounge Notifications enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();
  const nowMs = Date.now() - 2000;
  const now = new Date(nowMs);
  const bondId = `${ALICE_UID}_${BOB_UID}`;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, { displayName: "Alice" }));
    await db.collection("profiles").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bob" }));
    await db.collection("profiles").doc("charlie_uid").set(validProfilePayload("charlie_uid", { displayName: "Charlie" }));
  });

  // 1. Alice creates a pending PartnerBond with Bob (outsider Charlie cannot read)
  await assertSucceeds(
    aliceDb.collection("partner_bonds").doc(bondId).set({
      participantIds: [ALICE_UID, BOB_UID],
      requesterId: ALICE_UID,
      requesterName: "Alice",
      partnerId: BOB_UID,
      partnerName: "Bob",
      status: "pending",
      sanctuaryRoomId: "",
      unlinkRequestedBy: "",
      unlinkRequestedAtEpochMs: 0,
      unlinkEffectiveAtEpochMs: 0,
      shieldOffByUid: "",
      shieldOffAtEpochMs: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(charlieDb.collection("partner_bonds").doc(bondId).get());

  // Requester Alice CANNOT self-accept the bond
  await assertFails(
    aliceDb.collection("partner_bonds").doc(bondId).update({
      status: "active",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partner Bob accepts the bond
  await assertSucceeds(
    bobDb.collection("partner_bonds").doc(bondId).update({
      status: "active",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // 2. Sudden Status Unlink Delay (24h Grace Period): Alice CANNOT jump straight active -> ended
  await assertFails(
    aliceDb.collection("partner_bonds").doc(bondId).update({
      status: "ended",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Initiating cooling-off with < 24h window MUST fail
  await assertFails(
    aliceDb.collection("partner_bonds").doc(bondId).update({
      status: "cooling_off",
      unlinkRequestedBy: ALICE_UID,
      unlinkRequestedAtEpochMs: nowMs,
      unlinkEffectiveAtEpochMs: nowMs + 60000,
      updatedAt: new Date(Date.now() - 750),
    })
  );

  // Initiating cooling-off with full >= 24h window succeeds
  await assertSucceeds(
    aliceDb.collection("partner_bonds").doc(bondId).update({
      status: "cooling_off",
      unlinkRequestedBy: ALICE_UID,
      unlinkRequestedAtEpochMs: nowMs,
      unlinkEffectiveAtEpochMs: nowMs + 86400000,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Alice CANNOT prematurely force-end before 24h elapsed
  await assertFails(
    aliceDb.collection("partner_bonds").doc(bondId).update({
      status: "ended",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Partner Bob CAN mutually finalize the unlink immediately (Mutual Unlink Rule)
  await assertSucceeds(
    bobDb.collection("partner_bonds").doc(bondId).update({
      status: "ended",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 3. Profile Trust/Bond/Presence self-updates succeed; cross-user blocked
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      relationshipStatus: "single",
      bondId: "",
      bondedPartnerId: "",
      bondedPartnerName: "",
      bondStartedEpochMs: 0,
      unlinkRequestedAtEpochMs: 0,
      unlinkEffectiveAtEpochMs: 0,
      recentlyUnlinkedUntilEpochMs: nowMs + 7 * 86400000,
      bondShieldOff: false,
      loyalStreakDays: 0,
      sanctuaryRoomId: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      online: true,
      lastSeenEpochMs: Date.now() - 300,
      activityPresence: "in_social_lounge",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    charlieDb.collection("profiles").doc(ALICE_UID).update({
      activityPresence: "in_couple_room",
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // 4. Bond & Lounge alerts allowed in notifications
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("lounge_alert_1").set({
      userId: BOB_UID,
      type: "lounge_whisper_alert",
      title: "Single-Sofa Bond Alert",
      body: "Aapke partner ne lounge mein kisi aur ke saath private interaction shuru kiya hai.",
      actorId: ALICE_UID,
      actorName: "Alice",
      read: false,
      createdAt: now,
    })
  );

  // 5. Velvet Sofa Lounge shared room updates (Mood, Sofa Color, Chemistry 100% -> 5-min VIP Sofa, Spicy Card)
  const loungeId = "velvet_sofa_lounge_1";
  await assertSucceeds(
    aliceDb.collection("rooms").doc(loungeId).set(
      validRoomPayload(ALICE_UID, {
        title: "ValTalk — Velvet Sofa Lounge",
        roomExperienceType: "velvet_lounge",
        sofaColorId: "velvet_crimson",
        moodLightingId: "midnight_velvet",
        memberUids: [ALICE_UID, BOB_UID],
        memberCount: 2,
      })
    )
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(loungeId).update({
      moodLightingId: "rose_glow",
      chemistryScore: 100,
      chemistryPartnerUids: [ALICE_UID, BOB_UID],
      vipSofaUnlockedUntilEpochMs: Date.now() + 300000,
      vipSofaPairUids: [ALICE_UID, BOB_UID],
      spicyCardState: {
        cardId: "sp_1",
        cardType: "truth",
        promptText: "Aapki sabse bold romantic fantasy kya hai?",
        requestedByUid: ALICE_UID,
        agreedUids: [ALICE_UID, BOB_UID],
        active: true,
        isMidnightExclusive: false,
      },
      roleplayPromptText: "Stranger at a Midnight Velvet Jazz Bar",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 6. Couple Sanctuary Room isolation: only approved pair can read/join
  const sanctuaryId = "couple_sanctuary_ab";
  await assertSucceeds(
    aliceDb.collection("rooms").doc(sanctuaryId).set(
      validRoomPayload(ALICE_UID, {
        title: "Alice & Bob Sanctuary",
        visibility: "private",
        status: "locked",
        roomExperienceType: "couple_sanctuary",
        approvedMemberUids: [ALICE_UID, BOB_UID],
      })
    )
  );
  await assertFails(charlieDb.collection("rooms").doc(sanctuaryId).get());
  await assertSucceeds(bobDb.collection("rooms").doc(sanctuaryId).get());
  await assertSucceeds(
    bobDb.collection("rooms").doc(sanctuaryId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Inbox Mutual GIF Approval and 5-Minute Sender Edit / Delete for Everyone Rules Enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const convId = `${ALICE_UID}_${BOB_UID}_gif_edit`;
  const recentMs = Date.now() - 60_000; // 1 minute ago (within 5-min window)
  const expiredMs = Date.now() - 360_000; // 6 minutes ago (beyond 5-min window)

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Started chat",
      lastSenderId: ALICE_UID,
      unreadByUids: [],
      gifApprovalStatus: "off",
      gifRequesterId: "",
      gifRequesterName: "",
      gifApprovedById: "",
      createdAt: new Date(recentMs),
      updatedAt: new Date(recentMs),
    })
  );

  // 1. GIFs DENIED when gifApprovalStatus is "off"
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("gif_off").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Laughing",
      messageType: "gif",
      gifUrl: "https://media.giphy.com/media/abc/giphy.gif",
      read: false,
      createdAt: new Date(recentMs),
    })
  );

  // 2. Friend A (Alice) requests GIF approval ("pending"), self-approval denied, still blocked for GIF sends
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      gifApprovalStatus: "pending",
      gifRequesterId: ALICE_UID,
      gifRequesterName: "Alice",
      gifApprovedById: "",
      updatedAt: new Date(Date.now() - 5000),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      gifApprovalStatus: "accepted",
      gifRequesterId: ALICE_UID,
      gifApprovedById: ALICE_UID,
      updatedAt: new Date(Date.now() - 4000),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("gif_pending").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Laughing",
      messageType: "gif",
      gifUrl: "https://media.giphy.com/media/abc/giphy.gif",
      read: false,
      createdAt: new Date(recentMs),
    })
  );

  // 3. Friend B (Bob) approves -> BOTH Alice and Bob can send GIFs
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      gifApprovalStatus: "accepted",
      gifRequesterId: ALICE_UID,
      gifApprovedById: BOB_UID,
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("gif_alice").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Party",
      messageType: "gif",
      gifUrl: "https://media.giphy.com/media/abc/giphy.gif",
      read: false,
      createdAt: new Date(recentMs),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("gif_bob").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: BOB_UID,
      senderName: "Bob",
      content: "Cheers",
      messageType: "gif",
      gifUrl: "https://media.giphy.com/media/def/giphy.gif",
      read: false,
      createdAt: new Date(recentMs),
    })
  );

  // 4. 5-Minute Sender Edit & Delete for Everyone
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_recent").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Original hello",
      messageType: "text",
      read: false,
      createdAt: new Date(recentMs),
    })
  );
  // Seed expired (>5 min) message with rules disabled so we verify timestamp cutoff enforcement
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("conversations").doc(convId).collection("messages").doc("m_expired").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Old hello",
      messageType: "text",
      read: false,
      createdAt: new Date(expiredMs),
    });
  });

  // Peer Bob cannot edit Alice's recent message
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_recent").update({
      content: "Hijacked edit",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Sender Alice CAN edit her recent message (< 5 min)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_recent").update({
      content: "Edited hello",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Sender Alice CANNOT edit expired message (> 5 min)
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_expired").update({
      content: "Late edit",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Sender Alice CANNOT delete-for-everyone expired message (> 5 min)
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_expired").update({
      content: "This message was deleted",
      messageType: "text",
      imageDataBase64: "",
      gifUrl: "",
      audioDataBase64: "",
      audioDurationMs: 0,
      roomId: "",
      roomTitle: "",
      roomCode: "",
      deletedForEveryone: true,
      deletedAt: new Date(),
    })
  );

  // Sender Alice CAN delete-for-everyone her recent message (< 5 min)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_recent").update({
      content: "This message was deleted",
      messageType: "text",
      imageDataBase64: "",
      gifUrl: "",
      audioDataBase64: "",
      audioDurationMs: 0,
      roomId: "",
      roomTitle: "",
      roomCode: "",
      deletedForEveryone: true,
      deletedAt: new Date(),
    })
  );

  // Already-deleted message CANNOT be edited afterwards
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_recent").update({
      content: "Sneaky edit",
      edited: true,
      editedAt: new Date(),
    })
  );
});

test("Velvet Lounge & Couple Sanctuary creation parity, stale user_active_rooms lock recovery, and device_registry ban enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // 1. Seed a stale user_active_rooms lock pointing to a closed room + an empty/missing room
  const closedRoomId = "closed_room_stale_1";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc(closedRoomId).set(
      validRoomPayload(ALICE_UID, { status: "closed", memberUids: [], memberCount: 0 })
    );
    await ctx.firestore().collection("user_active_rooms").doc(ALICE_UID).set({
      ownerId: ALICE_UID,
      roomId: closedRoomId,
      deviceIdHash: "",
      active: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Alice CAN create Velvet Lounge using exact Kotlin createOrOpenVelvetLoungeRoom payload even before stale lock is cleared
  const loungeId = "velvet_lounge_exact_1";
  await assertSucceeds(
    aliceDb.collection("rooms").doc(loungeId).set({
      ownerId: ALICE_UID,
      ownerUsername: "Alice",
      title: "ValTalk — Velvet Sofa Lounge",
      description: "Ambient sofas, Spicy Cards, Chemistry Meter & Midnight Mystery Window.",
      roomCode: "VLV654321",
      category: "Velvet Lounge",
      backgroundThemeId: "midnight_obsidian",
      visibility: "public",
      status: "active",
      roomLockMode: "open",
      maxMembers: 50,
      maxSpeakers: 10,
      memberCount: 1,
      speakerCount: 0,
      announcementLocked: false,
      announcementText: "",
      announcementBy: "",
      memberUids: [ALICE_UID],
      approvedMemberUids: [],
      adminUids: [],
      bannedUids: [],
      tempBans: {},
      tempBanNames: {},
      adminVoteMap: {},
      tempAdmins: {},
      tempAdminCooldowns: {},
      bigBossTakeoverActive: false,
      bigBossBroadcastAudioUrl: "",
      bigBossArrivalNonce: 0,
      bigBossArrivalPhrase: "",
      bigBossArrivalAudioUrl: "",
      peakConcurrentListeners: 1,
      totalRoomJoins: 1,
      totalSeatDurationSeconds: 0,
      completedSeatSessions: 0,
      totalMessagesSent: 0,
      totalGiftsReceived: 0,
      totalGiftCoinsReceived: 0,
      roomExperienceType: "velvet_lounge",
      sofaColorId: "velvet_crimson",
      moodLightingId: "midnight_velvet",
      chemistryScore: 0,
      chemistryPartnerUids: [],
      vipSofaUnlockedUntilEpochMs: 0,
      vipSofaPairUids: [],
      roleplayPromptText: "",
      whisperModeEnabled: false,
      blindfoldFlirtEnabled: false,
      whisperPairUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(loungeId).collection("seats").doc("1").set(validSeatPayload(loungeId, 1))
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc(loungeId).collection("messages").doc("sys_1").set({
      roomId: loungeId,
      senderId: ALICE_UID,
      senderName: "Alice",
      senderLevel: 1,
      senderRole: "owner",
      messageType: "system",
      content: "🛋️ ValTalk — Velvet Sofa Lounge is live! Pick a sofa color, lighting & build chemistry.",
      createdAt: now,
    })
  );

  // 2. When user_active_rooms points to a LIVE active room, creating a second room is blocked
  await assertSucceeds(
    aliceDb.collection("user_active_rooms").doc(ALICE_UID).update({
      ownerId: ALICE_UID,
      roomId: loungeId,
      deviceIdHash: "",
      active: true,
      createdAt: now,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("second_room_blocked").set(validRoomPayload(ALICE_UID))
  );

  // 3. Exact Couple Sanctuary creation payload succeeds when no active lock blocks Bob
  const sanctuaryId = "couple_sanctuary_exact_1";
  await assertSucceeds(
    bobDb.collection("rooms").doc(sanctuaryId).set({
      ownerId: BOB_UID,
      ownerUsername: "Bob",
      title: "💖 Bob & Alice Sanctuary",
      description: "Private 2-seat Couple Sanctuary — strictly for bonded partners only.",
      roomCode: "CS123456",
      category: "Sanctuary",
      backgroundThemeId: "crimson_velvet",
      visibility: "private",
      status: "locked",
      roomLockMode: "admins_members_only",
      maxMembers: 50,
      maxSpeakers: 10,
      memberCount: 1,
      speakerCount: 0,
      announcementLocked: false,
      announcementText: "",
      announcementBy: "",
      memberUids: [BOB_UID],
      approvedMemberUids: [BOB_UID, ALICE_UID],
      adminUids: [ALICE_UID],
      bannedUids: [],
      tempBans: {},
      tempBanNames: {},
      adminVoteMap: {},
      tempAdmins: {},
      tempAdminCooldowns: {},
      bigBossTakeoverActive: false,
      bigBossBroadcastAudioUrl: "",
      bigBossArrivalNonce: 0,
      bigBossArrivalPhrase: "",
      bigBossArrivalAudioUrl: "",
      peakConcurrentListeners: 1,
      totalRoomJoins: 1,
      totalSeatDurationSeconds: 0,
      completedSeatSessions: 0,
      totalMessagesSent: 0,
      totalGiftsReceived: 0,
      totalGiftCoinsReceived: 0,
      roomExperienceType: "couple_sanctuary",
      sofaColorId: "velvet_crimson",
      moodLightingId: "rose_glow",
      chemistryScore: 0,
      chemistryPartnerUids: [BOB_UID, ALICE_UID],
      vipSofaUnlockedUntilEpochMs: 0,
      vipSofaPairUids: [],
      roleplayPromptText: "",
      whisperModeEnabled: false,
      blindfoldFlirtEnabled: false,
      whisperPairUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Device registry ban blocks room creation even if profile.roomBanned is false
  const bannedGuestUid = "banned_guest_uid_4";
  const bannedGuestDb = testEnv.authenticatedContext(bannedGuestUid).firestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("device_registry").doc("devhash_4acc_test").set({
      deviceHash: "devhash_4acc_test",
      accountUids: ["u1", "u2", "u3", bannedGuestUid],
      accountFirstSeenMs: { u1: 1, u2: 2, u3: 3, [bannedGuestUid]: 4 },
      bannedUids: [bannedGuestUid],
      createdAt: now,
      updatedAt: now,
    });
    await ctx.firestore().collection("profiles").doc(bannedGuestUid).set({
      userId: bannedGuestUid,
      username: "GuestBanned",
      displayName: "GuestBanned",
      bio: "",
      avatarColorIndex: 0,
      anonymousMode: true,
      level: 1,
      totalXp: 0,
      premiumMember: false,
      accountStatus: "active",
      roomBanned: false,
      deviceIdHash: "devhash_4acc_test",
      createdAt: now,
      updatedAt: now,
    });
  });
  await assertFails(
    bannedGuestDb.collection("rooms").doc("blocked_by_registry").set(validRoomPayload(bannedGuestUid))
  );
});

test("One-sided unfollow preserves peer friendship, block deletes both sides, and post-unfollow 3-message limit is strictly enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const pairId = [ALICE_UID, BOB_UID].sort().join("_");
  const friendshipRef = (db) => db.collection("friendships").doc(pairId);
  const convRef = (db) => db.collection("conversations").doc(pairId);
  const msgRef = (db, id) => convRef(db).collection("messages").doc(id);

  // Setup mutual friendship and conversation
  await assertSucceeds(
    friendshipRef(aliceDb).set({
      userIds: [ALICE_UID, BOB_UID],
      user1Id: ALICE_UID,
      user1Name: "Alice",
      user2Id: BOB_UID,
      user2Name: "Bob",
      unfollowedByUids: [],
      createdAt: now,
    })
  );
  await assertSucceeds(
    convRef(aliceDb).set({
      participantIds: [ALICE_UID, BOB_UID],
      user1Name: "Alice",
      user2Name: "Bob",
      lastMessage: "Hi!",
      lastSenderId: ALICE_UID,
      unreadByUids: [],
      unfollowedByUids: [],
      postUnfollowMsgCounts: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice CANNOT mark Bob as having unfollowed (only own UID can be toggled)
  await assertFails(
    friendshipRef(aliceDb).update({
      unfollowedByUids: [BOB_UID],
    })
  );

  // Alice performs ONE-SIDED unfollow -> updates friendship & conversation for Alice only
  await assertSucceeds(
    friendshipRef(aliceDb).update({
      unfollowedByUids: [ALICE_UID],
    })
  );
  await assertSucceeds(
    convRef(aliceDb).update({
      unfollowedByUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 1800),
    })
  );

  // Bob STILL reads the friendship intact with only Alice in unfollowedByUids
  const bobFriendSnap = await assertSucceeds(friendshipRef(bobDb).get());
  assert.deepEqual(bobFriendSnap.data().unfollowedByUids, [ALICE_UID]);

  // Helper to send a batched message + postUnfollowMsgCounts increment
  const sendBatchedMsg = async (db, senderUid, msgId, nextCount) => {
    const batch = db.batch();
    batch.set(msgRef(db, msgId), {
      conversationId: pairId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: senderUid,
      senderName: senderUid === ALICE_UID ? "Alice" : "Bob",
      content: `Msg ${msgId}`,
      messageType: "text",
      read: false,
      createdAt: new Date(Date.now() - 1000),
    });
    batch.update(convRef(db), {
      lastMessage: `Msg ${msgId}`,
      lastSenderId: senderUid,
      unreadByUids: [senderUid === ALICE_UID ? BOB_UID : ALICE_UID],
      postUnfollowMsgCounts: { [senderUid]: nextCount },
      updatedAt: new Date(Date.now() - 900),
    });
    return batch.commit();
  };

  // Standalone message bypassing postUnfollowMsgCounts increment is DENIED while unfollowed
  await assertFails(
    msgRef(aliceDb, "bypass_1").set({
      conversationId: pairId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Bypass attempt",
      messageType: "text",
      read: false,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Messages 1, 2, 3 succeed for Alice; 4th message is DENIED
  await assertSucceeds(sendBatchedMsg(aliceDb, ALICE_UID, "u_msg_1", 1));
  await assertSucceeds(sendBatchedMsg(aliceDb, ALICE_UID, "u_msg_2", 2));
  await assertSucceeds(sendBatchedMsg(aliceDb, ALICE_UID, "u_msg_3", 3));
  await assertFails(sendBatchedMsg(aliceDb, ALICE_UID, "u_msg_4", 4));

  // Alice re-follows -> clears unfollowedByUids and resets postUnfollowMsgCounts to {}
  await assertSucceeds(
    friendshipRef(aliceDb).update({
      unfollowedByUids: [],
    })
  );
  await assertSucceeds(
    convRef(aliceDb).update({
      unfollowedByUids: [],
      postUnfollowMsgCounts: {},
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Unlimited messaging restored after re-follow
  await assertSucceeds(
    msgRef(aliceDb, "after_refollow").set({
      conversationId: pairId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Back to following!",
      messageType: "text",
      read: false,
      createdAt: new Date(Date.now() - 700),
    })
  );

  // Blocking removes friendship from BOTH sides
  await assertSucceeds(friendshipRef(aliceDb).delete());
  const bobAfterBlock = await assertSucceeds(friendshipRef(bobDb).get());
  assert.equal(bobAfterBlock.exists, false);
});






