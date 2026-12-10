import test, { after, before, beforeEach } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import { createRequire } from "node:module";

const require = createRequire("/usr/local/lib/node_modules/@firebase/rules-unit-testing/package.json");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const {
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  addDoc,
  collection,
  query,
  where,
  orderBy,
  limit,
  writeBatch,
  serverTimestamp,
  Bytes,
} = require("firebase/firestore");

const PROJECT_ID = "gen-lang-client-0233924539";

let testEnv;

function dbFor(uid) {
  return testEnv.authenticatedContext(uid).firestore();
}

function unauthDb() {
  return testEnv.unauthenticatedContext().firestore();
}

function sortedChatId(uid1, uid2) {
  return [uid1, uid2].sort().join("_");
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

test("unauthenticated access is denied everywhere", async () => {
  const anon = unauthDb();
  await assertFails(getDoc(doc(anon, "handles", "shishir")));
  await assertFails(getDoc(doc(anon, "users", "userA")));
  await assertFails(getDoc(doc(anon, "storyRoomCodes", "SKY742")));
  await assertFails(getDoc(doc(anon, "storyRooms", "room_1")));
  await assertFails(getDocs(query(collection(anon, "users"), where("discoverable", "==", true))));
  await assertFails(
    setDoc(doc(anon, "users", "userA"), {
      uid: "userA",
      displayName: "Anon",
      statusVibe: "Available to ping",
      discoverable: true,
      showOnline: true,
      presenceActive: true,
      lastActiveAt: serverTimestamp(),
      photoUrl: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test("handle locking and live presence updates follow security rules", async () => {
  const dbA = dbFor("userA");
  const dbB = dbFor("userB");

  await assertSucceeds(
    setDoc(doc(dbA, "users", "userA"), {
      uid: "userA",
      handle: null,
      handleLower: null,
      displayName: "Shishir Khan",
      statusVibe: "Available to ping",
      discoverable: true,
      showOnline: true,
      presenceActive: true,
      lastActiveAt: serverTimestamp(),
      photoUrl: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // User A can update live presence heartbeat & go offline cleanly; User B cannot spoof User A's presence
  await assertSucceeds(
    updateDoc(doc(dbA, "users", "userA"), {
      presenceActive: false,
      lastActiveAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    updateDoc(doc(dbB, "users", "userA"), {
      presenceActive: false,
      updatedAt: serverTimestamp(),
    })
  );

  // Atomic handle claim succeeds
  const batchA = writeBatch(dbA);
  batchA.set(doc(dbA, "handles", "shishir"), {
    ownerUid: "userA",
    handle: "Shishir",
    createdAt: serverTimestamp(),
  });
  batchA.update(doc(dbA, "users", "userA"), {
    handle: "Shishir",
    handleLower: "shishir",
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(batchA.commit());

  await assertFails(getDocs(collection(dbB, "handles")));
  await assertFails(
    updateDoc(doc(dbA, "users", "userA"), {
      handle: "Shishir2",
      handleLower: "shishir2",
      updatedAt: serverTimestamp(),
    })
  );
});

test("cross-device discoverable user search respects privacy toggle", async () => {
  const dbA = dbFor("userA");
  const dbB = dbFor("userB");

  const b1 = writeBatch(dbA);
  b1.set(doc(dbA, "handles", "shishir"), {
    ownerUid: "userA",
    handle: "Shishir",
    createdAt: serverTimestamp(),
  });
  b1.set(doc(dbA, "users", "userA"), {
    uid: "userA",
    handle: "Shishir",
    handleLower: "shishir",
    displayName: "Shishir",
    statusVibe: "Available to ping",
    discoverable: true,
    showOnline: true,
    photoUrl: "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(b1.commit());

  const b2 = writeBatch(dbB);
  b2.set(doc(dbB, "handles", "kaiyum"), {
    ownerUid: "userB",
    handle: "Kaiyum",
    createdAt: serverTimestamp(),
  });
  b2.set(doc(dbB, "users", "userB"), {
    uid: "userB",
    handle: "Kaiyum",
    handleLower: "kaiyum",
    displayName: "Kaiyum",
    statusVibe: "Available to ping",
    discoverable: true,
    showOnline: true,
    photoUrl: "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(b2.commit());

  const discoverSnap = await assertSucceeds(
    getDocs(query(collection(dbA, "users"), where("discoverable", "==", true), limit(100)))
  );
  assert.ok(discoverSnap.docs.some((d) => d.data().handle === "Kaiyum"));

  await assertSucceeds(
    updateDoc(doc(dbB, "users", "userB"), {
      discoverable: false,
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(getDoc(doc(dbA, "users", "userB")));
});

test("sender message edit & delete enforce ownership while reactions remain collaborative", async () => {
  const dbA = dbFor("userA");
  const dbB = dbFor("userB");
  const dbC = dbFor("userC");
  const chatId = sortedChatId("userA", "userB");
  const memberUids = ["userA", "userB"].sort();

  await assertSucceeds(
    setDoc(doc(dbA, "chats", chatId), {
      memberUids,
      memberHandles: { userA: "Shishir", userB: "Kaiyum" },
      lastMessage: "Hello",
      lastMessageType: "text",
      lastSenderUid: "userA",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const msgRef = await assertSucceeds(
    addDoc(collection(dbA, "chats", chatId, "messages"), {
      senderUid: "userA",
      senderHandle: "Shishir",
      memberUids,
      type: "text",
      text: "Original message",
      createdAt: serverTimestamp(),
    })
  );

  // Sender A can edit own text message with edited=true and editedAt
  await assertSucceeds(
    updateDoc(msgRef, {
      text: "Updated message text",
      edited: true,
      editedAt: serverTimestamp(),
    })
  );

  // Peer B cannot edit User A's text, nor can User A spoof another edit without edited=true
  await assertFails(
    updateDoc(doc(dbB, "chats", chatId, "messages", msgRef.id), {
      text: "Hijacked by B",
      edited: true,
      editedAt: serverTimestamp(),
    })
  );
  await assertFails(updateDoc(msgRef, { text: "Tampered" }));

  // Peer B can react; intruder C cannot read/edit/delete
  await assertSucceeds(updateDoc(doc(dbB, "chats", chatId, "messages", msgRef.id), { "reactions.userB": "💙" }));
  await assertFails(getDoc(doc(dbC, "chats", chatId, "messages", msgRef.id)));
  await assertFails(deleteDoc(doc(dbC, "chats", chatId, "messages", msgRef.id)));

  // Sender A can delete own message
  await assertSucceeds(deleteDoc(msgRef));
});

test("group story rooms support 5+ listeners, code join, synced audio, media, and chat", async () => {
  const dbA = dbFor("userA");
  const dbB = dbFor("userB");
  const dbC = dbFor("userC");
  const dbD = dbFor("userD");
  const dbE = dbFor("userE");
  const dbOutsider = dbFor("outsider");

  const roomId = "room_midnight_01";
  const roomCode = "NGT504";

  await assertSucceeds(
    setDoc(doc(dbA, "storyRooms", roomId), {
      roomCode,
      title: "Cold Night Pond Story",
      hostUid: "userA",
      hostHandle: "Shishir",
      memberUids: ["userA"],
      memberHandles: { userA: "Shishir" },
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(dbA, "storyRoomCodes", roomCode), {
      roomId,
      hostUid: "userA",
      title: "Cold Night Pond Story",
      createdAt: serverTimestamp(),
    })
  );

  // Listing /storyRoomCodes globally is blocked, direct code get succeeds
  await assertFails(getDocs(collection(dbB, "storyRoomCodes")));
  const codeSnap = await assertSucceeds(getDoc(doc(dbB, "storyRoomCodes", roomCode)));
  assert.equal(codeSnap.data().roomId, roomId);

  // Users B, C, D, E join one by one (5 total listeners)
  await assertSucceeds(
    updateDoc(doc(dbB, "storyRooms", roomId), {
      memberUids: ["userA", "userB"],
      "memberHandles.userB": "Kaiyum",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(dbC, "storyRooms", roomId), {
      memberUids: ["userA", "userB", "userC"],
      "memberHandles.userC": "Arif",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(dbD, "storyRooms", roomId), {
      memberUids: ["userA", "userB", "userC", "userD"],
      "memberHandles.userD": "Nadia",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(dbE, "storyRooms", roomId), {
      memberUids: ["userA", "userB", "userC", "userD", "userE"],
      "memberHandles.userE": "Tania",
      updatedAt: serverTimestamp(),
    })
  );

  // Member query succeeds for member E, fails unfiltered for outsider
  const eRooms = await assertSucceeds(
    getDocs(query(collection(dbE, "storyRooms"), where("memberUids", "array-contains", "userE")))
  );
  assert.equal(eRooms.docs.length, 1);
  await assertFails(getDocs(collection(dbOutsider, "storyRooms")));

  // Member B uploads room audio chunk & publishes audioSync; Outsider cannot touch room messages or media
  const mediaId = "story_aud_1";
  await assertSucceeds(
    setDoc(doc(dbB, "storyRooms", roomId, "media", mediaId, "chunks", "0"), {
      index: 0,
      uploaderUid: "userB",
      data: Bytes.fromUint8Array(new Uint8Array([10, 20, 30])),
    })
  );
  await assertSucceeds(
    setDoc(doc(dbB, "storyRooms", roomId, "media", mediaId), {
      mediaId,
      uploaderUid: "userB",
      kind: "audio",
      fileName: "bhoot_golpo.mp3",
      mimeType: "audio/mpeg",
      byteSize: 3,
      chunkCount: 1,
      chunkSize: 655360,
      width: 0,
      height: 0,
      durationSec: 1800,
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(dbE, "storyRooms", roomId), {
      audioSync: {
        trackId: mediaId,
        trackTitle: "Midnight Pond Golpo",
        audioUrl: "",
        mediaId,
        fileName: "bhoot_golpo.mp3",
        byteSize: 3,
        durationSec: 1800,
        isPlaying: true,
        currentTime: 12.0,
        updatedAt: Date.now(),
        serverUpdatedAt: serverTimestamp(),
        controlledBy: "Tania",
        sharedBy: "Kaiyum",
      },
      updatedAt: serverTimestamp(),
    })
  );

  const roomMsgRef = await assertSucceeds(
    addDoc(collection(dbE, "storyRooms", roomId, "messages"), {
      senderUid: "userE",
      senderHandle: "Tania",
      type: "text",
      text: "Ki shundor golpo ta!",
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(roomMsgRef, {
      text: "Ki shundor night pond golpo ta!",
      edited: true,
      editedAt: serverTimestamp(),
    })
  );

  await assertFails(getDocs(collection(dbOutsider, "storyRooms", roomId, "messages")));
  await assertFails(getDoc(doc(dbOutsider, "storyRooms", roomId, "media", mediaId, "chunks", "0")));
});
