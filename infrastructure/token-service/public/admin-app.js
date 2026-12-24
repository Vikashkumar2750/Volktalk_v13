import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import * as fs from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";
import {
  $,
  esc,
  safeHttpUrl,
  isValidHexColor,
  formatTs,
  downloadCsv,
  showToast,
  openDrawer,
  closeDrawer,
  createRoomStageController,
} from "./admin-core.js";
import { createLearnCmsController } from "./admin-learn.js";
import { createEconomyAndMonitorController } from "./admin-economy.js";
import { createLiveRoomConsole } from "./admin-room-console.js";

const DEFAULT_FIREBASE_CONFIG = {
  apiKey: "AIzaSyBkbXUR-qWBJvHcT2kNmZAz2XP9wgms1Wg",
  authDomain: "gen-lang-client-0098159683.firebaseapp.com",
  projectId: "gen-lang-client-0098159683",
  storageBucket: "gen-lang-client-0098159683.firebasestorage.app",
  messagingSenderId: "782456524263",
  appId: "1:782456524263:android:d1253f153d35d46de38142",
};

let runtimeConfig = {
  firebase: { ...DEFAULT_FIREBASE_CONFIG },
  firestoreDatabaseId: "ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d",
  railwayApiUrl: "",
};

try {
  const cfgResp = await fetch("/api/admin-config", { cache: "no-store" });
  if (cfgResp.ok) {
    const remoteCfg = await cfgResp.json();
    runtimeConfig = {
      ...runtimeConfig,
      ...remoteCfg,
      firebase: { ...DEFAULT_FIREBASE_CONFIG, ...(remoteCfg.firebase || {}) },
    };
  }
} catch (_) {
  // Fallback uses public Firebase Web config
}

const app = initializeApp(runtimeConfig.firebase);
const auth = getAuth(app);
const db = fs.getFirestore(app, runtimeConfig.firestoreDatabaseId);

let unsubscribers = [];
let currentUser = null;
let cachedRooms = [];
let cachedProfiles = [];
let cachedReports = [];
let cachedAds = [];
let cachedAuditLogs = [];
let cachedDevices = [];
let cachedLocks = [];
let cachedSettings = {
  roomCreationMinLevel: 30,
  maxRoomMembers: 50,
  maxRoomSpeakers: 10,
  bigBossEntryPhrase: "Attention everyone! Big Boss is coming!",
  bigBossEntryAudioUrl: "",
  bigBossEntryAudioName: "",
  bigBossEntryVoiceEnabled: true,
  bigBossStealthDefault: false,
  roomLockEnabledForOwners: false,
};

let roomFilter = "live";
let userFilter = "all";
let reportFilter = "open";

function getActiveBackendBaseUrl() {
  const raw = ($("railwayUrlInput")?.value || runtimeConfig.railwayApiUrl || "").trim().replace(/\/+$/, "");
  if (raw) {
    return safeHttpUrl(raw) ? new URL(raw).origin : "";
  }
  return window.location.origin;
}

if ($("railwayUrlInput")) {
  $("railwayUrlInput").value = runtimeConfig.railwayApiUrl || "";
}

async function writeAuditLog(action, roomId = "", targetId = "", reason = "") {
  if (!currentUser) return;
  const safeReason = String(reason || action).trim().slice(0, 200) || "Web Super Admin action";
  const safeAction = String(action || "admin_action").trim().slice(0, 60);
  try {
    await fs.addDoc(fs.collection(db, "audit_logs"), {
      actorId: currentUser.uid,
      actorEmail: (currentUser.email || "").trim().toLowerCase(),
      targetId: String(targetId || "").slice(0, 128),
      roomId: String(roomId || "").slice(0, 128),
      action: safeAction.length >= 2 ? safeAction : "admin_action",
      reason: safeReason.length >= 2 ? safeReason : "Action executed",
      createdAt: fs.serverTimestamp(),
    });
  } catch (err) {
    console.warn("Audit log write skipped:", err);
  }

  const base = getActiveBackendBaseUrl();
  if (base && base !== window.location.origin) {
    try {
      const idToken = await currentUser.getIdToken();
      await fetch(`${base}/api/admin/audit-mirror`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${idToken}` },
        body: JSON.stringify({ action: safeAction, roomId, targetId, reason: safeReason }),
      });
    } catch (_) {}
  }
}

const roomStage = createRoomStageController({
  getTokenApiBase: getActiveBackendBaseUrl,
  getCurrentUser: () => currentUser,
  onTriggerArrival: (roomId) => handleRoomQuickAction("arrival", roomId),
  onTriggerTakeover: (roomId) => handleRoomQuickAction("takeover", roomId),
  onReleaseTakeover: (roomId) => handleRoomQuickAction("release", roomId),
  onMuteAll: (roomId) => handleRoomQuickAction("muteall", roomId),
  onStageChange: () => renderRooms(),
});

const learnCms = createLearnCmsController({
  fs,
  getDb: () => db,
  getUser: () => currentUser,
  writeAuditLog,
});

const liveRoomConsole = createLiveRoomConsole({
  fs,
  getDb: () => db,
  getUser: () => currentUser,
  writeAuditLog,
  onQuickAction: (act, rId) => handleRoomQuickAction(act, rId),
  onInspectUser: (uid) => openUserInspector(uid),
  onInspectRoom: (rId, tab) => openRoomInspector(rId, tab),
  onOpenAudioBridge: async (room, stealth) => {
    await roomStage.enterRoom(room, { stealth, fireArrival: false });
    renderRooms();
  },
  onExitConsole: () => {
    switchTab("rooms");
    renderRooms();
  },
});

const economyMonitor = createEconomyAndMonitorController({
  getBackendBaseUrl: getActiveBackendBaseUrl,
  getCurrentUser: () => currentUser,
  onEnterRoom: async (room, stealth) => {
    liveRoomConsole.enterRoom(room, { stealth });
    switchTab("live-room");
    renderRooms();
  },
  onInspectRoom: (roomId) => openRoomInspector(roomId, "controls"),
});

function switchTab(tabName) {
  document.querySelectorAll(".nav-item[data-tab]").forEach((b) => {
    b.classList.toggle("active", b.dataset.tab === tabName || (tabName === "live-room" && b.dataset.tab === "rooms"));
  });
  document.querySelectorAll(".tab-panel").forEach((p) => p.classList.add("hidden"));
  const target = $("tab-" + tabName);
  if (target) target.classList.remove("hidden");
  if (tabName === "infra") refreshInfraStatus();
  if (tabName === "learn") learnCms.ensureLoaded();
  if (tabName === "economy") economyMonitor.loadGiftEconomyConfig();
  if (tabName === "monitor") economyMonitor.refreshJitsiMonitor(cachedRooms);
}

function profileNameById(uid) {
  const p = cachedProfiles.find((u) => u.id === uid);
  return p ? (p.displayName || p.username || uid) : uid;
}

// --- Drawer close bindings ---
$("drawerCloseBtn")?.addEventListener("click", closeDrawer);
$("drawerBackdrop")?.addEventListener("click", (e) => {
  if (e.target === $("drawerBackdrop")) closeDrawer();
});
document.addEventListener("keydown", (e) => {
  if (e.key === "Escape") closeDrawer();
});

// --- Navigation Tabs ---
document.querySelectorAll(".nav-item[data-tab]").forEach((btn) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.tab));
});

// --- Auth ---
$("googleSignInBtn").addEventListener("click", async () => {
  $("authErrorBox").classList.add("hidden");
  try {
    const provider = new GoogleAuthProvider();
    provider.setCustomParameters({ prompt: "select_account" });
    await signInWithPopup(auth, provider);
  } catch (err) {
    $("authErrorBox").textContent =
      err?.code === "auth/unauthorized-domain"
        ? `Domain (${window.location.hostname}) is not authorized in Firebase Auth → Settings → Authorized domains.`
        : `Sign-In failed: ${err?.message || "Authentication error"}`;
    $("authErrorBox").classList.remove("hidden");
  }
});

$("signOutBtn").addEventListener("click", async () => {
  stopListeners();
  economyMonitor.stopTimers();
  liveRoomConsole.leaveRoom();
  roomStage.leaveRoom();
  await signOut(auth);
});

function stopListeners() {
  unsubscribers.forEach((fn) => { try { fn(); } catch (_) {} });
  unsubscribers = [];
}

onAuthStateChanged(auth, async (user) => {
  stopListeners();
  if (!user) {
    currentUser = null;
    $("authGate").classList.remove("hidden");
    $("adminApp").classList.add("hidden");
    $("userPill").classList.add("hidden");
    $("signOutBtn").classList.add("hidden");
    $("connectionPill").textContent = "Disconnected";
    $("connectionPill").className = "pill pill-muted";
    return;
  }

  let verifiedAdmin = false;
  try {
    const idToken = await user.getIdToken();
    const resp = await fetch("/api/admin/verify", {
      method: "POST",
      headers: { Authorization: `Bearer ${idToken}` },
    });
    if (resp.ok) {
      const data = await resp.json();
      verifiedAdmin = data.authorized === true;
    }
  } catch (_) {
    verifiedAdmin = false;
  }

  if (!verifiedAdmin || !user.emailVerified) {
    await signOut(auth);
    $("authErrorBox").textContent = "Access Denied: This Google account is not authorized for Super Admin access.";
    $("authErrorBox").classList.remove("hidden");
    return;
  }

  currentUser = user;
  const email = (user.email || "").trim().toLowerCase();
  $("authGate").classList.add("hidden");
  $("adminApp").classList.remove("hidden");
  $("userPill").textContent = `BIG BOSS · ${email}`;
  $("userPill").classList.remove("hidden");
  $("signOutBtn").classList.remove("hidden");
  $("connectionPill").textContent = "Firestore Live";
  $("connectionPill").className = "pill pill-success";
  startLiveListeners();
  updateAdPreview();
});

// --- Firestore Real-Time Listeners ---
function startLiveListeners() {
  unsubscribers.push(
    fs.onSnapshot(
      fs.query(fs.collection(db, "rooms"), fs.limit(150)),
      (snap) => {
        cachedRooms = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        const liveRooms = cachedRooms.filter((r) => r.status === "active" || r.status === "locked");
        const listeners = liveRooms.reduce((sum, r) => sum + (Number(r.memberCount) || 0), 0);
        $("kpiRooms").textContent = String(liveRooms.length);
        $("kpiRoomsSub").textContent = `${cachedRooms.length} total rooms in database`;
        $("kpiListeners").textContent = String(listeners);
        $("navRoomsCount").textContent = String(liveRooms.length);
        renderRooms();
      },
      (err) => {
        $("roomsContainer").innerHTML = `<div class="error-box">Failed to load rooms: ${esc(err.message)}</div>`;
      }
    )
  );

  unsubscribers.push(
    fs.onSnapshot(
      fs.query(fs.collection(db, "profiles"), fs.limit(200)),
      (snap) => {
        cachedProfiles = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        const online = cachedProfiles.filter((u) => u.online === true).length;
        const vip = cachedProfiles.filter((u) => u.premiumMember === true).length;
        $("kpiUsers").textContent = String(cachedProfiles.length);
        $("kpiUsersSub").textContent = `${online} online · ${vip} VIP`;
        renderUsers();
      },
      (err) => {
        $("usersContainer").innerHTML = `<div class="error-box">Failed to load profiles: ${esc(err.message)}</div>`;
      }
    )
  );

  unsubscribers.push(
    fs.onSnapshot(
      fs.query(fs.collection(db, "reports"), fs.limit(120)),
      (snap) => {
        cachedReports = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .sort((a, b) => (b.createdAt?.seconds || 0) - (a.createdAt?.seconds || 0));
        const openCount = cachedReports.filter((r) => r.status === "open").length;
        $("kpiReports").textContent = String(openCount);
        $("navReportsCount").textContent = String(openCount);
        renderReports();
      },
      (err) => {
        $("reportsContainer").innerHTML = `<div class="error-box">Failed to load reports: ${esc(err.message)}</div>`;
      }
    )
  );

  unsubscribers.push(
    fs.onSnapshot(
      fs.query(fs.collection(db, "platform_ads"), fs.limit(100)),
      (snap) => {
        cachedAds = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .sort((a, b) => (b.createdAt?.seconds || 0) - (a.createdAt?.seconds || 0));
        const activeAds = cachedAds.filter((a) => a.active).length;
        $("kpiAds").textContent = String(activeAds);
        $("navAdsCount").textContent = String(activeAds);
        renderAds();
      },
      (err) => {
        $("adsContainer").innerHTML = `<div class="error-box">Failed to load ads: ${esc(err.message)}</div>`;
      }
    )
  );

  unsubscribers.push(
    fs.onSnapshot(fs.doc(db, "platform_settings", "runtime"), (snap) => {
      if (!snap.exists()) return;
      const d = snap.data();
      cachedSettings = { ...cachedSettings, ...d };
      $("minRoomLevel").value = String(d.roomCreationMinLevel ?? 30);
      $("maxRoomMembers").value = String(d.maxRoomMembers ?? 50);
      $("maxRoomSpeakers").value = String(d.maxRoomSpeakers ?? 10);
      $("entryPhrase").value = d.bigBossEntryPhrase || "Attention everyone! Big Boss is coming!";
      $("entryAudioUrl").value = d.bigBossEntryAudioUrl || "";
      $("entryAudioName").value = d.bigBossEntryAudioName || "";
      $("entryAudioEnabled").checked = d.bigBossEntryVoiceEnabled !== false;
      $("stealthDefault").checked = Boolean(d.bigBossStealthDefault);
      $("roomLockEnabledForOwners").checked = Boolean(d.roomLockEnabledForOwners);
    })
  );

  unsubscribers.push(
    fs.onSnapshot(
      fs.query(fs.collection(db, "audit_logs"), fs.orderBy("createdAt", "desc"), fs.limit(100)),
      (snap) => {
        cachedAuditLogs = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        renderAuditLogs();
      },
      (err) => {
        $("auditContainer").innerHTML = `<div class="error-box">Failed to load audit logs: ${esc(err.message)}</div>`;
      }
    )
  );

  unsubscribers.push(
    fs.onSnapshot(
      fs.query(fs.collection(db, "user_active_rooms"), fs.limit(100)),
      (snap) => {
        cachedLocks = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        const activeLocks = cachedLocks.filter((l) => l.active === true).length;
        $("navLocksCount").textContent = String(activeLocks);
        renderLocks();
      },
      (err) => {
        $("locksContainer").innerHTML = `<div class="error-box">Failed to load room locks: ${esc(err.message)}</div>`;
      }
    )
  );

  unsubscribers.push(
    fs.onSnapshot(
      fs.query(fs.collection(db, "device_registry"), fs.limit(100)),
      (snap) => {
        cachedDevices = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        renderDevices();
      },
      (err) => {
        $("devicesContainer").innerHTML = `<div class="error-box">Failed to load device registry: ${esc(err.message)}</div>`;
      }
    )
  );
}

// =========================================================================
// 1. ROOMS & LIVE IN-BROWSER ENTRY + DEEP INSPECTOR
// =========================================================================
document.querySelectorAll("#roomStatusFilters .chip").forEach((chip) => {
  chip.addEventListener("click", () => {
    document.querySelectorAll("#roomStatusFilters .chip").forEach((c) => c.classList.remove("active"));
    chip.classList.add("active");
    roomFilter = chip.dataset.roomFilter;
    renderRooms();
  });
});
$("roomVisFilter")?.addEventListener("change", renderRooms);
$("roomSearchInput")?.addEventListener("input", renderRooms);

function renderRooms() {
  const root = $("roomsContainer");
  if (!root) return;
  const q = ($("roomSearchInput")?.value || "").trim().toLowerCase();
  const vis = $("roomVisFilter")?.value || "all";

  const list = cachedRooms
    .filter((r) => {
      const st = r.status || "active";
      if (roomFilter === "live" && st !== "active" && st !== "locked") return false;
      if (roomFilter !== "live" && roomFilter !== "all" && st !== roomFilter) return false;
      if (vis !== "all" && (r.visibility || "public") !== vis) return false;
      if (!q) return true;
      return (
        (r.title || "").toLowerCase().includes(q) ||
        (r.roomCode || "").toLowerCase().includes(q) ||
        (r.ownerUsername || "").toLowerCase().includes(q) ||
        (r.category || "").toLowerCase().includes(q)
      );
    })
    .sort((a, b) => (Number(b.memberCount) || 0) - (Number(a.memberCount) || 0));

  $("roomsCountPill").textContent = `${list.length} shown`;

  if (!list.length) {
    root.innerHTML = `<div class="empty-box">No voice rooms match this filter. Try switching status pill to <strong>All</strong>.</div>`;
    return;
  }

  root.innerHTML = list.map((r) => {
    const st = r.status || "active";
    const stClass = st === "active" ? "pill-success" : st === "locked" ? "pill-gold" : st === "suspended" ? "pill-danger" : "pill-muted";
    const inStage = roomStage.getActiveRoomId() === r.id || liveRoomConsole.getActiveRoomId() === r.id;
    return `
      <div class="row-card">
        <div class="row-top">
          <div style="min-width:0;flex:1;">
            <div class="flex-wrap" style="gap:6px;margin-bottom:5px;">
              <span class="pill ${stClass}">${esc(st.toUpperCase())}</span>
              <span class="pill pill-muted">${esc((r.visibility || "public").toUpperCase())}</span>
              <span class="pill pill-blue">${esc((r.voiceProvider || "JITSI").toUpperCase())}</span>
              ${r.roomLockMode && r.roomLockMode !== "open" ? `<span class="pill pill-gold">${esc(r.roomLockMode.toUpperCase())}</span>` : ""}
              ${r.bigBossTakeoverActive ? `<span class="pill pill-danger">TAKEOVER LIVE</span>` : ""}
              ${r.youtubeVideoId ? `<span class="pill pill-teal">YT PLAYING</span>` : ""}
              ${inStage ? `<span class="pill pill-success">YOU ARE IN ROOM</span>` : ""}
              <span class="mono" style="color:var(--teal);">${esc(r.roomCode || r.id)}</span>
            </div>
            <div style="font-size:15px;font-weight:700;">${esc(r.title || "Untitled Room")}</div>
            <div class="small text-2">
              Host: <strong>${esc(r.ownerUsername || "Unknown")}</strong> · ${esc(r.category || "Chat")} ·
              ${Number(r.memberCount) || 0}/${Number(r.maxMembers) || 50} present ·
              ${Number(r.speakerCount) || 0}/${Number(r.maxSpeakers) || 10} speakers ·
              ${(r.approvedMemberUids || []).length} members · ${(r.bannedUids || []).length} banned
            </div>
          </div>
          <div class="row-actions">
            <button class="btn btn-gold btn-sm" data-r-action="enter" data-id="${esc(r.id)}">Enter Room</button>
            <button class="btn btn-teal btn-sm" data-r-action="stealth" data-id="${esc(r.id)}">Stealth Join</button>
            <button class="btn btn-sm" data-r-action="manage" data-id="${esc(r.id)}">Manage</button>
            ${r.bigBossTakeoverActive
              ? `<button class="btn btn-danger btn-sm" data-r-action="release" data-id="${esc(r.id)}">Release</button>`
              : `<button class="btn btn-sm" data-r-action="takeover" data-id="${esc(r.id)}">Takeover</button>`}
            <button class="btn btn-sm" data-r-action="arrival" data-id="${esc(r.id)}">Arrival SFX</button>
            ${st !== "closed" && st !== "suspended"
              ? `<button class="btn btn-danger btn-sm" data-r-action="suspend" data-id="${esc(r.id)}">Suspend</button>`
              : `<button class="btn btn-teal btn-sm" data-r-action="restore" data-id="${esc(r.id)}">Restore</button>`}
          </div>
        </div>
      </div>
    `;
  }).join("");

  root.querySelectorAll("button[data-r-action]").forEach((btn) => {
    btn.addEventListener("click", () => handleRoomQuickAction(btn.dataset.rAction, btn.dataset.id));
  });
}

async function handleRoomQuickAction(action, roomId) {
  const room = cachedRooms.find((r) => r.id === roomId);
  if (!room) return;
  const roomRef = fs.doc(db, "rooms", roomId);

  try {
    if (action === "enter") {
      const fireArrival = Boolean($("entryFireSoundChk")?.checked);
      liveRoomConsole.enterRoom(room, { stealth: false });
      switchTab("live-room");
      if (fireArrival) {
        const phrase = (cachedSettings.bigBossEntryPhrase || "Attention everyone! Big Boss is coming!").trim();
        const audioUrl = safeHttpUrl(cachedSettings.bigBossEntryAudioUrl || "");
        await fs.updateDoc(roomRef, {
          bigBossArrivalNonce: Date.now(),
          bigBossArrivalPhrase: phrase.slice(0, 200),
          bigBossArrivalAudioUrl: audioUrl,
          updatedAt: fs.serverTimestamp(),
        }).catch(() => {});
      }
      await writeAuditLog("enter_room_web", roomId, "", "Super Admin entered live room console from Web");
      showToast(`Entered ${room.title || room.roomCode} live room.`);
      renderRooms();
    } else if (action === "stealth") {
      liveRoomConsole.enterRoom(room, { stealth: true });
      switchTab("live-room");
      await writeAuditLog("stealth_enter_web", roomId, "", "Super Admin stealth-entered live room console");
      showToast(`Stealth-entered ${room.title || room.roomCode} (invisible in app).`);
      renderRooms();
    } else if (action === "manage") {
      await openRoomInspector(roomId, "controls");
    } else if (action === "arrival") {
      const phrase = (cachedSettings.bigBossEntryPhrase || "Attention everyone! Big Boss is coming!").trim();
      const audioUrl = safeHttpUrl(cachedSettings.bigBossEntryAudioUrl || "");
      await fs.updateDoc(roomRef, {
        bigBossArrivalNonce: Date.now(),
        bigBossArrivalPhrase: phrase.slice(0, 200),
        bigBossArrivalAudioUrl: audioUrl,
        updatedAt: fs.serverTimestamp(),
      });
      await writeAuditLog("big_boss_arrival", roomId, "", "Triggered Big Boss Coming sound from Web");
      showToast("Played 'Big Boss Coming' arrival sound in room.");
    } else if (action === "takeover") {
      const text = ($("takeoverText").value || "BIG BOSS has taken over the room. All speakers muted.").trim().slice(0, 200);
      const audioUrl = safeHttpUrl($("takeoverAudioUrl").value || "");
      const seatsSnap = await fs.getDocs(fs.query(fs.collection(db, "rooms", roomId, "seats"), fs.where("roomId", "==", roomId)));
      const batch = fs.writeBatch(db);
      seatsSnap.docs.forEach((s) => {
        if (s.data().occupantId) {
          batch.update(s.ref, { micPermission: "announcement_locked", updatedAt: fs.serverTimestamp() });
        }
      });
      batch.update(roomRef, {
        announcementLocked: true,
        announcementText: text,
        announcementBy: "BIG BOSS (Web)",
        bigBossTakeoverActive: true,
        bigBossBroadcastAudioUrl: audioUrl,
        updatedAt: fs.serverTimestamp(),
      });
      await batch.commit();
      await writeAuditLog("big_boss_takeover", roomId, "", text);
      showToast("Takeover LIVE — all seated speakers muted!");
    } else if (action === "release") {
      const seatsSnap = await fs.getDocs(fs.query(fs.collection(db, "rooms", roomId, "seats"), fs.where("roomId", "==", roomId)));
      const batch = fs.writeBatch(db);
      seatsSnap.docs.forEach((s) => {
        if (s.data().occupantId && s.data().micPermission === "announcement_locked") {
          batch.update(s.ref, { micPermission: "allowed", updatedAt: fs.serverTimestamp() });
        }
      });
      batch.update(roomRef, {
        announcementLocked: false,
        announcementText: "",
        announcementBy: "",
        bigBossTakeoverActive: false,
        bigBossBroadcastAudioUrl: "",
        updatedAt: fs.serverTimestamp(),
      });
      await batch.commit();
      await writeAuditLog("big_boss_release_takeover", roomId, "", "Released takeover from Web");
      showToast("Takeover released and mics restored.");
    } else if (action === "muteall") {
      const seatsSnap = await fs.getDocs(fs.query(fs.collection(db, "rooms", roomId, "seats"), fs.where("roomId", "==", roomId)));
      const batch = fs.writeBatch(db);
      seatsSnap.docs.forEach((s) => {
        if (s.data().occupantId) {
          batch.update(s.ref, { micPermission: "platform_muted", updatedAt: fs.serverTimestamp() });
        }
      });
      await batch.commit();
      await writeAuditLog("mute_all", roomId, "", "Platform-muted all speakers from Web");
      showToast("Muted all speakers in room.");
    } else if (action === "suspend") {
      if (!confirm(`Suspend "${room.title}" immediately?`)) return;
      await fs.updateDoc(roomRef, { status: "suspended", updatedAt: fs.serverTimestamp() });
      await writeAuditLog("suspend_room", roomId, "", "Suspended via Web Super Admin");
      showToast("Room suspended.");
    } else if (action === "restore") {
      await fs.updateDoc(roomRef, { status: "active", roomLockMode: "open", updatedAt: fs.serverTimestamp() });
      await writeAuditLog("restore_room", roomId, "", "Restored room to active via Web");
      showToast("Room restored to active.");
    }
  } catch (err) {
    showToast(err.message || "Room command failed", true);
  }
}

async function openRoomInspector(roomId, tab = "controls") {
  const room = cachedRooms.find((r) => r.id === roomId);
  if (!room) return;

  const tabsHtml = `
    <div class="drawer-tabs">
      <button class="chip ${tab === "controls" ? "active" : ""}" data-rdtab="controls">Controls</button>
      <button class="chip ${tab === "seats" ? "active" : ""}" data-rdtab="seats">Seats</button>
      <button class="chip ${tab === "people" ? "active" : ""}" data-rdtab="people">People &amp; Bans</button>
      <button class="chip ${tab === "queue" ? "active" : ""}" data-rdtab="queue">Queue &amp; Raises</button>
    </div>
  `;

  let innerHtml = `<div class="skeleton"></div>`;
  openDrawer(room.title || "Room Inspector", `Code: ${room.roomCode || room.id} · Host: ${room.ownerUsername || "—"}`, tabsHtml + innerHtml);

  const wireTabs = () => {
    document.querySelectorAll("[data-rdtab]").forEach((btn) => {
      btn.addEventListener("click", () => openRoomInspector(roomId, btn.dataset.rdtab));
    });
  };
  wireTabs();

  const roomRef = fs.doc(db, "rooms", roomId);

  if (tab === "controls") {
    innerHtml = `
      <div class="flex-wrap mb-12">
        <button class="btn btn-gold btn-sm" id="riEnterBtn">Enter Room (Audio)</button>
        <button class="btn btn-teal btn-sm" id="riStealthBtn">Stealth Join</button>
        <button class="btn btn-sm" id="riClearYtBtn">Force Clear YouTube</button>
        <button class="btn btn-sm" id="riClearGameBtn">Clear Active Game</button>
      </div>
      <form id="riEditForm">
        <div class="field"><label>Title</label><input id="riTitle" minlength="3" maxlength="80" value="${esc(room.title)}" /></div>
        <div class="field"><label>Description</label><textarea id="riDesc" maxlength="300">${esc(room.description)}</textarea></div>
        <div class="form-grid">
          <div class="field"><label>Category</label><input id="riCat" maxlength="30" value="${esc(room.category || "Chat")}" /></div>
          <div class="field">
            <label>Visibility</label>
            <select id="riVis">
              <option value="public" ${room.visibility === "public" ? "selected" : ""}>Public</option>
              <option value="private" ${room.visibility === "private" ? "selected" : ""}>Private</option>
            </select>
          </div>
          <div class="field">
            <label>Room Status</label>
            <select id="riStatus">
              <option value="active" ${room.status === "active" ? "selected" : ""}>Active</option>
              <option value="locked" ${room.status === "locked" ? "selected" : ""}>Locked</option>
              <option value="closed" ${room.status === "closed" ? "selected" : ""}>Closed</option>
              <option value="suspended" ${room.status === "suspended" ? "selected" : ""}>Suspended</option>
            </select>
          </div>
          <div class="field">
            <label>Lock Mode</label>
            <select id="riLockMode">
              <option value="open" ${(room.roomLockMode || "open") === "open" ? "selected" : ""}>Open</option>
              <option value="admins_members_only" ${room.roomLockMode === "admins_members_only" ? "selected" : ""}>Admins &amp; Members Only</option>
              <option value="full_lock" ${room.roomLockMode === "full_lock" ? "selected" : ""}>Full Lock</option>
            </select>
          </div>
          <div class="field">
            <label>Voice Provider</label>
            <select id="riVoiceProvider">
              <option value="JITSI" ${(room.voiceProvider || "JITSI") === "JITSI" ? "selected" : ""}>JITSI</option>
              <option value="LIVEKIT" ${room.voiceProvider === "LIVEKIT" ? "selected" : ""}>LIVEKIT</option>
              <option value="AGORA" ${room.voiceProvider === "AGORA" ? "selected" : ""}>AGORA</option>
            </select>
          </div>
          <div class="field">
            <label>Auto-Wipe Chat (min)</label>
            <select id="riAutoWipe">
              ${[0, 5, 15, 60].map((m) => `<option value="${m}" ${(Number(room.autoWipeChatMinutes) || 0) === m ? "selected" : ""}>${m === 0 ? "Off" : `${m} min`}</option>`).join("")}
            </select>
          </div>
        </div>
        <div class="field">
          <label>Pinned Announcement Banner</label>
          <input id="riAnnText" maxlength="200" value="${esc(room.announcementText)}" placeholder="Leave blank to clear announcement" />
        </div>
        <label class="checkbox-row">
          <input id="riYtEnabled" type="checkbox" ${room.youtubeEnabled ? "checked" : ""} />
          <span><strong>Enable Shared YouTube</strong> in this room</span>
        </label>
        <div class="flex-wrap mt-12">
          <button type="submit" class="btn btn-gold">Save Room Settings</button>
          <button type="button" class="btn btn-danger" id="riDeleteBtn">Delete Room Permanently</button>
        </div>
      </form>
    `;
    $("drawerBody").innerHTML = tabsHtml + innerHtml;
    wireTabs();

    $("riEnterBtn")?.addEventListener("click", () => handleRoomQuickAction("enter", roomId));
    $("riStealthBtn")?.addEventListener("click", () => handleRoomQuickAction("stealth", roomId));
    $("riClearYtBtn")?.addEventListener("click", async () => {
      try {
        await fs.updateDoc(roomRef, {
          youtubeEnabled: false,
          youtubeVideoId: "",
          youtubeVideoTitle: "",
          youtubeChannelTitle: "",
          youtubeThumbnailUrl: "",
          youtubePlaying: false,
          youtubePositionSeconds: 0,
          youtubeStartedBy: "",
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog("force_clear_youtube", roomId, "", "Emergency clear YouTube from Web");
        showToast("Cleared YouTube playback.");
      } catch (err) { showToast(err.message, true); }
    });
    $("riClearGameBtn")?.addEventListener("click", async () => {
      try {
        await fs.updateDoc(roomRef, { activeGame: null, debateVotes: {}, updatedAt: fs.serverTimestamp() });
        await writeAuditLog("clear_room_game", roomId, "", "Cleared active game from Web");
        showToast("Cleared active room game.");
      } catch (err) { showToast(err.message, true); }
    });
    $("riEditForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      try {
        const nextProvider = $("riVoiceProvider").value;
        const bumpEpoch = nextProvider !== (room.voiceProvider || "JITSI");
        const annText = $("riAnnText").value.trim();
        await fs.updateDoc(roomRef, {
          title: $("riTitle").value.trim(),
          description: $("riDesc").value.trim(),
          category: $("riCat").value.trim() || "Chat",
          visibility: $("riVis").value,
          status: $("riStatus").value,
          roomLockMode: $("riLockMode").value,
          voiceProvider: nextProvider,
          voiceProviderEpoch: (Number(room.voiceProviderEpoch) || 0) + (bumpEpoch ? 1 : 0),
          autoWipeChatMinutes: parseInt($("riAutoWipe").value, 10) || 0,
          announcementText: annText,
          announcementBy: annText ? "BIG BOSS (Web)" : "",
          announcementLocked: Boolean(annText && room.announcementLocked),
          youtubeEnabled: $("riYtEnabled").checked,
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog("update_room_controls", roomId, "", `Status=${$("riStatus").value}, Provider=${nextProvider}`);
        showToast("Room controls saved live.");
      } catch (err) { showToast(err.message, true); }
    });
    $("riDeleteBtn")?.addEventListener("click", async () => {
      if (!confirm(`PERMANENTLY DELETE room "${room.title}"? This cannot be undone.`)) return;
      try {
        await fs.deleteDoc(roomRef);
        await writeAuditLog("delete_room", roomId, "", `Deleted ${room.title}`);
        closeDrawer();
        showToast("Room deleted.");
      } catch (err) { showToast(err.message, true); }
    });
    return;
  }

  if (tab === "seats") {
    try {
      const seatsSnap = await fs.getDocs(fs.query(fs.collection(db, "rooms", roomId, "seats"), fs.where("roomId", "==", roomId)));
      const seats = seatsSnap.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => Number(a.seatNumber || a.id) - Number(b.seatNumber || b.id));
      innerHtml = seats.length
        ? `<div class="list">${seats.map((s) => `
            <div class="row-card" style="padding:10px 12px;">
              <div class="between">
                <div>
                  <strong>Seat ${esc(s.seatNumber || s.id)}</strong> ·
                  ${s.occupantId ? `<span>${esc(s.occupantName || profileNameById(s.occupantId))}</span>` : `<span class="muted">Empty</span>`}
                  <div class="small muted">Mic: ${esc(s.micPermission || "allowed")} ${s.seatLocked ? "· Locked" : "· Open"}</div>
                </div>
                <div class="row-actions">
                  <button class="btn btn-sm" data-seat-lock="${esc(s.id)}" data-locked="${s.seatLocked ? "1" : "0"}">${s.seatLocked ? "Unlock Seat" : "Lock Seat"}</button>
                  ${s.occupantId ? `
                    <button class="btn btn-sm" data-seat-mic="allowed" data-sid="${esc(s.id)}">Unmute</button>
                    <button class="btn btn-danger btn-sm" data-seat-mic="platform_muted" data-sid="${esc(s.id)}">Mute</button>
                    <button class="btn btn-danger btn-sm" data-seat-kick="${esc(s.id)}">Clear Seat</button>` : ""}
                </div>
              </div>
            </div>`).join("")}</div>`
        : `<div class="empty-box">No seat documents found for this room.</div>`;
      $("drawerBody").innerHTML = tabsHtml + innerHtml;
      wireTabs();
      $("drawerBody").querySelectorAll("button[data-seat-lock]").forEach((btn) => {
        btn.addEventListener("click", async () => {
          const nextLocked = btn.dataset.locked !== "1";
          try {
            await fs.updateDoc(fs.doc(db, "rooms", roomId, "seats", btn.dataset.seatLock), {
              seatLocked: nextLocked,
              updatedAt: fs.serverTimestamp(),
            });
            showToast(`Seat ${btn.dataset.seatLock} ${nextLocked ? "locked" : "unlocked"}.`);
            openRoomInspector(roomId, "seats");
          } catch (err) { showToast(err.message, true); }
        });
      });
      $("drawerBody").querySelectorAll("button[data-seat-mic]").forEach((btn) => {
        btn.addEventListener("click", async () => {
          try {
            await fs.updateDoc(fs.doc(db, "rooms", roomId, "seats", btn.dataset.sid), {
              micPermission: btn.dataset.seatMic,
              updatedAt: fs.serverTimestamp(),
            });
            showToast(`Seat ${btn.dataset.sid} mic -> ${btn.dataset.seatMic}.`);
            openRoomInspector(roomId, "seats");
          } catch (err) { showToast(err.message, true); }
        });
      });
      $("drawerBody").querySelectorAll("button[data-seat-kick]").forEach((btn) => {
        btn.addEventListener("click", async () => {
          try {
            await fs.updateDoc(fs.doc(db, "rooms", roomId, "seats", btn.dataset.seatKick), {
              occupantId: "",
              occupantName: "",
              occupantLevel: 0,
              occupantPremium: false,
              micPermission: "allowed",
              seatedAtEpochMs: 0,
              voteUids: [],
              updatedAt: fs.serverTimestamp(),
            });
            await writeAuditLog("kick_seat", roomId, btn.dataset.seatKick, "Cleared speaker seat from Web");
            showToast(`Cleared seat ${btn.dataset.seatKick}.`);
            openRoomInspector(roomId, "seats");
          } catch (err) { showToast(err.message, true); }
        });
      });
    } catch (err) {
      $("drawerBody").innerHTML = tabsHtml + `<div class="error-box">${esc(err.message)}</div>`;
      wireTabs();
    }
    return;
  }

  if (tab === "people") {
    const members = room.memberUids || [];
    const admins = room.adminUids || [];
    const banned = room.bannedUids || [];
    const tempBans = room.tempBans || {};
    innerHtml = `
      <div class="field">
        <label>Quick Add Ban / Admin by UID</label>
        <div class="flex-wrap">
          <input id="riUidInput" class="search-input" placeholder="Paste user UID…" />
          <button class="btn btn-danger btn-sm" id="riBanUidBtn">Perm Ban UID</button>
          <button class="btn btn-teal btn-sm" id="riAdminUidBtn">Add Room Admin</button>
        </div>
      </div>
      <div class="panel" style="padding:12px;">
        <strong>Present Members (${members.length})</strong>
        <div class="list mt-8">
          ${members.length ? members.map((uid) => `
            <div class="between small">
              <span>${esc(profileNameById(uid))} <span class="mono muted">${esc(uid.slice(0, 12))}</span></span>
              <div class="row-actions">
                <button class="btn btn-sm" data-ri-kick="${esc(uid)}">Kick</button>
                <button class="btn btn-danger btn-sm" data-ri-ban="${esc(uid)}">Ban</button>
              </div>
            </div>`).join("") : `<div class="small muted">No active members.</div>`}
        </div>
      </div>
      <div class="panel" style="padding:12px;">
        <strong>Room Admins (${admins.length})</strong>
        <div class="list mt-8">
          ${admins.length ? admins.map((uid) => `
            <div class="between small">
              <span>${esc(profileNameById(uid))}</span>
              <button class="btn btn-sm" data-ri-unadmin="${esc(uid)}">Remove Admin</button>
            </div>`).join("") : `<div class="small muted">No co-admins assigned.</div>`}
        </div>
      </div>
      <div class="panel" style="padding:12px;">
        <strong>Banned UIDs (${banned.length}) · Temp Bans (${Object.keys(tempBans).length})</strong>
        <div class="list mt-8">
          ${banned.map((uid) => `
            <div class="between small">
              <span>${esc(profileNameById(uid))}</span>
              <button class="btn btn-teal btn-sm" data-ri-unban="${esc(uid)}">Unban</button>
            </div>`).join("")}
          ${Object.keys(tempBans).map((uid) => `
            <div class="between small">
              <span>${esc(profileNameById(uid))} (temp ban)</span>
              <button class="btn btn-teal btn-sm" data-ri-cleartemp="${esc(uid)}">Clear Temp</button>
            </div>`).join("")}
          ${!banned.length && !Object.keys(tempBans).length ? `<div class="small muted">No bans in this room.</div>` : ""}
        </div>
      </div>
    `;
    $("drawerBody").innerHTML = tabsHtml + innerHtml;
    wireTabs();

    $("riBanUidBtn")?.addEventListener("click", async () => {
      const uid = $("riUidInput").value.trim();
      if (!uid) return;
      try {
        await fs.updateDoc(roomRef, {
          bannedUids: fs.arrayUnion(uid),
          memberUids: fs.arrayRemove(uid),
          adminUids: fs.arrayRemove(uid),
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog("room_ban_user", roomId, uid, "Perm-banned from room via Web");
        showToast("User banned from room.");
        openRoomInspector(roomId, "people");
      } catch (err) { showToast(err.message, true); }
    });
    $("riAdminUidBtn")?.addEventListener("click", async () => {
      const uid = $("riUidInput").value.trim();
      if (!uid) return;
      try {
        await fs.updateDoc(roomRef, { adminUids: fs.arrayUnion(uid), updatedAt: fs.serverTimestamp() });
        await writeAuditLog("room_add_admin", roomId, uid, "Promoted room admin via Web");
        showToast("Added room admin.");
        openRoomInspector(roomId, "people");
      } catch (err) { showToast(err.message, true); }
    });
    $("drawerBody").querySelectorAll("button[data-ri-kick]").forEach((b) => {
      b.addEventListener("click", async () => {
        const uid = b.dataset.riKick;
        await fs.updateDoc(roomRef, {
          memberUids: fs.arrayRemove(uid),
          memberCount: Math.max(0, (Number(room.memberCount) || 1) - 1),
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog("room_kick_user", roomId, uid, "Kicked from room via Web");
        showToast("Removed from room.");
        openRoomInspector(roomId, "people");
      });
    });
    $("drawerBody").querySelectorAll("button[data-ri-ban]").forEach((b) => {
      b.addEventListener("click", async () => {
        const uid = b.dataset.riBan;
        await fs.updateDoc(roomRef, {
          bannedUids: fs.arrayUnion(uid),
          memberUids: fs.arrayRemove(uid),
          adminUids: fs.arrayRemove(uid),
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog("room_ban_user", roomId, uid, "Banned from room via Web");
        showToast("User perm-banned from room.");
        openRoomInspector(roomId, "people");
      });
    });
    $("drawerBody").querySelectorAll("button[data-ri-unban]").forEach((b) => {
      b.addEventListener("click", async () => {
        await fs.updateDoc(roomRef, { bannedUids: fs.arrayRemove(b.dataset.riUnban), updatedAt: fs.serverTimestamp() });
        showToast("Unbanned user.");
        openRoomInspector(roomId, "people");
      });
    });
    $("drawerBody").querySelectorAll("button[data-ri-unadmin]").forEach((b) => {
      b.addEventListener("click", async () => {
        await fs.updateDoc(roomRef, { adminUids: fs.arrayRemove(b.dataset.riUnadmin), updatedAt: fs.serverTimestamp() });
        showToast("Removed room admin.");
        openRoomInspector(roomId, "people");
      });
    });
    $("drawerBody").querySelectorAll("button[data-ri-cleartemp]").forEach((b) => {
      b.addEventListener("click", async () => {
        const nextTemp = { ...(room.tempBans || {}) };
        delete nextTemp[b.dataset.riCleartemp];
        await fs.updateDoc(roomRef, { tempBans: nextTemp, updatedAt: fs.serverTimestamp() });
        showToast("Temp ban cleared.");
        openRoomInspector(roomId, "people");
      });
    });
    return;
  }

  // Queue & Hand Raises
  try {
    const [ytSnap, hrSnap] = await Promise.all([
      fs.getDocs(fs.collection(db, "rooms", roomId, "youtube_queue")),
      fs.getDocs(fs.collection(db, "rooms", roomId, "hand_raises")),
    ]);
    const ytItems = ytSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    const raises = hrSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    innerHtml = `
      <div class="panel" style="padding:12px;">
        <strong>Hand Raises (${raises.length})</strong>
        <div class="list mt-8">
          ${raises.length ? raises.map((h) => `
            <div class="between small">
              <span>${esc(h.displayName || h.userId)} · Lv.${h.level || 1}</span>
              <button class="btn btn-sm" data-hr-del="${esc(h.id)}">Dismiss</button>
            </div>`).join("") : `<div class="small muted">No pending hand raises.</div>`}
        </div>
      </div>
      <div class="panel" style="padding:12px;">
        <strong>YouTube Song Queue (${ytItems.length})</strong>
        <div class="list mt-8">
          ${ytItems.length ? ytItems.map((q) => `
            <div class="between small">
              <div><strong>${esc(q.title)}</strong><div class="muted">${esc(q.status)} · ${esc(q.requestedByName || "")}</div></div>
              <div class="row-actions">
                <button class="btn btn-teal btn-sm" data-yt-status="approved" data-qid="${esc(q.id)}">Approve</button>
                <button class="btn btn-danger btn-sm" data-yt-del="${esc(q.id)}">Remove</button>
              </div>
            </div>`).join("") : `<div class="small muted">Queue is empty.</div>`}
        </div>
      </div>
    `;
    $("drawerBody").innerHTML = tabsHtml + innerHtml;
    wireTabs();
    $("drawerBody").querySelectorAll("button[data-hr-del]").forEach((b) => {
      b.addEventListener("click", async () => {
        await fs.deleteDoc(fs.doc(db, "rooms", roomId, "hand_raises", b.dataset.hrDel));
        showToast("Hand raise dismissed.");
        openRoomInspector(roomId, "queue");
      });
    });
    $("drawerBody").querySelectorAll("button[data-yt-status]").forEach((b) => {
      b.addEventListener("click", async () => {
        await fs.updateDoc(fs.doc(db, "rooms", roomId, "youtube_queue", b.dataset.qid), { status: b.dataset.ytStatus });
        showToast("Song approved.");
        openRoomInspector(roomId, "queue");
      });
    });
    $("drawerBody").querySelectorAll("button[data-yt-del]").forEach((b) => {
      b.addEventListener("click", async () => {
        await fs.deleteDoc(fs.doc(db, "rooms", roomId, "youtube_queue", b.dataset.ytDel));
        showToast("Removed from queue.");
        openRoomInspector(roomId, "queue");
      });
    });
  } catch (err) {
    $("drawerBody").innerHTML = tabsHtml + `<div class="error-box">${esc(err.message)}</div>`;
    wireTabs();
  }
}

// =========================================================================
// 2. USERS, SAFETY REPORTS & USER INSPECTOR
// =========================================================================
document.querySelectorAll("#userFilters .chip").forEach((chip) => {
  chip.addEventListener("click", () => {
    document.querySelectorAll("#userFilters .chip").forEach((c) => c.classList.remove("active"));
    chip.classList.add("active");
    userFilter = chip.dataset.userFilter;
    renderUsers();
  });
});
$("userSearchInput")?.addEventListener("input", renderUsers);

function renderUsers() {
  const root = $("usersContainer");
  if (!root) return;
  const q = ($("userSearchInput")?.value || "").trim().toLowerCase();
  const list = cachedProfiles.filter((u) => {
    if (userFilter === "online" && u.online !== true) return false;
    if (userFilter === "vip" && u.premiumMember !== true) return false;
    if (userFilter === "restricted" && u.accountStatus !== "restricted") return false;
    if (userFilter === "suspended" && u.accountStatus !== "suspended") return false;
    if (userFilter === "room_banned" && u.roomBanned !== true) return false;
    if (!q) return true;
    return (
      (u.displayName || "").toLowerCase().includes(q) ||
      (u.username || "").toLowerCase().includes(q) ||
      (u.id || "").toLowerCase().includes(q)
    );
  });

  $("usersCountPill").textContent = `${list.length} users`;

  if (!list.length) {
    root.innerHTML = `<div class="empty-box">No matching users found.</div>`;
    return;
  }

  root.innerHTML = `
    <table>
      <thead>
        <tr>
          <th>User</th>
          <th>Level / XP</th>
          <th>Flags</th>
          <th>Status</th>
          <th>Actions</th>
        </tr>
      </thead>
      <tbody>
        ${list.slice(0, 100).map((u) => `
          <tr>
            <td>
              <strong>${esc(u.displayName || u.username || "User")}</strong>
              <div class="mono muted">${esc(u.username || "")} · ${esc(u.id.slice(0, 14))}</div>
            </td>
            <td>Lv.${u.level || 1} · ${(Number(u.totalXp) || 0).toLocaleString()} XP<div class="small muted">${u.dailyStreak || 0}/30d streak</div></td>
            <td>
              <div class="flex-wrap" style="gap:4px;">
                ${u.online ? `<span class="pill pill-success">ONLINE</span>` : ""}
                ${u.premiumMember ? `<span class="pill pill-gold">VIP</span>` : ""}
                ${u.roomBanned ? `<span class="pill pill-danger">ROOM BAN</span>` : ""}
              </div>
            </td>
            <td>
              <span class="pill ${u.accountStatus === "suspended" ? "pill-danger" : u.accountStatus === "restricted" ? "pill-gold" : "pill-success"}">
                ${esc((u.accountStatus || "active").toUpperCase())}
              </span>
            </td>
            <td>
              <div class="row-actions">
                <button class="btn btn-gold btn-sm" data-u-inspect="${esc(u.id)}">Inspect</button>
                <button class="btn btn-sm" data-u-status="active" data-uid="${esc(u.id)}">Active</button>
                <button class="btn btn-danger btn-sm" data-u-status="suspended" data-uid="${esc(u.id)}">Suspend</button>
              </div>
            </td>
          </tr>
        `).join("")}
      </tbody>
    </table>
  `;

  root.querySelectorAll("button[data-u-inspect]").forEach((btn) => {
    btn.addEventListener("click", () => openUserInspector(btn.dataset.uInspect));
  });
  root.querySelectorAll("button[data-u-status]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const uid = btn.dataset.uid;
      const status = btn.dataset.uStatus;
      try {
        await fs.updateDoc(fs.doc(db, "profiles", uid), {
          accountStatus: status,
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog(`user_${status}`, "", uid, `Account status -> ${status} via Web`);
        showToast(`User status updated to ${status}.`);
      } catch (err) {
        showToast(err.message || "Status update failed", true);
      }
    });
  });
}

function openUserInspector(uid) {
  const u = cachedProfiles.find((p) => p.id === uid);
  if (!u) {
    showToast("User profile not loaded yet.", true);
    return;
  }
  const userReports = cachedReports.filter((r) => r.targetId === uid || r.targetUserId === uid);
  const lock = cachedLocks.find((l) => l.id === uid && l.active);

  const html = `
    <div class="flex-wrap mb-12">
      <span class="pill ${u.accountStatus === "suspended" ? "pill-danger" : u.accountStatus === "restricted" ? "pill-gold" : "pill-success"}">${esc((u.accountStatus || "active").toUpperCase())}</span>
      ${u.premiumMember ? `<span class="pill pill-gold">VIP MEMBER</span>` : ""}
      ${u.roomBanned ? `<span class="pill pill-danger">ROOM BANNED</span>` : ""}
      ${u.online ? `<span class="pill pill-success">ONLINE</span>` : `<span class="pill pill-muted">OFFLINE</span>`}
    </div>
    <div class="flex-wrap mb-12" style="justify-content:space-between;">
      <button class="btn btn-teal btn-sm" id="uiManageWalletBtn">Manage Wallet / Coins</button>
      <span class="small muted">Server-verified via <code>/api/admin/user-ban</code> when service account is active</span>
    </div>

    <div class="panel" style="padding:14px;">
      <strong>Account Status, VIP &amp; Room Ban</strong>
      <div class="form-grid mt-8">
        <div class="field">
          <label>Account Status</label>
          <select id="uiStatus">
            <option value="active" ${u.accountStatus === "active" ? "selected" : ""}>Active</option>
            <option value="restricted" ${u.accountStatus === "restricted" ? "selected" : ""}>Restricted</option>
            <option value="suspended" ${u.accountStatus === "suspended" ? "selected" : ""}>Suspended</option>
          </select>
        </div>
        <div class="field">
          <label>Room Ban Reason</label>
          <input id="uiBanReason" maxlength="160" value="${esc(u.roomBanReason || "")}" placeholder="Policy violation" />
        </div>
      </div>
      <label class="checkbox-row">
        <input id="uiVip" type="checkbox" ${u.premiumMember ? "checked" : ""} />
        <span><strong>VIP / Premium Member</strong> badge enabled</span>
      </label>
      <label class="checkbox-row">
        <input id="uiRoomBanned" type="checkbox" ${u.roomBanned ? "checked" : ""} />
        <span><strong>Global Room Ban</strong> — block joining/creating any voice room</span>
      </label>
      <div class="flex-wrap">
        <button class="btn btn-gold btn-sm" id="uiSaveModBtn">Save Moderation Changes</button>
        <button class="btn btn-danger btn-sm" id="uiQuickGlobalBanBtn">Server Global Ban + Clear Lock</button>
        ${u.deviceIdHash ? `<button class="btn btn-danger btn-sm" id="uiBanDeviceBtn">Ban Device (${esc(u.deviceIdHash.slice(0, 8))}…)</button>` : ""}
        ${lock ? `<button class="btn btn-teal btn-sm" id="uiClearLockBtn">Clear Active Room Lock</button>` : ""}
      </div>
    </div>

    <div class="panel" style="padding:14px;">
      <strong>Level &amp; XP Override</strong>
      <div class="form-grid mt-8">
        <div class="field"><label>Level (1–200)</label><input id="uiLevel" type="number" min="1" max="200" value="${Number(u.level) || 1}" /></div>
        <div class="field"><label>Total XP</label><input id="uiXp" type="number" min="0" max="10000000" value="${Number(u.totalXp) || 0}" /></div>
      </div>
      <button class="btn btn-sm" id="uiSaveXpBtn">Update Level &amp; XP</button>
    </div>

    <div class="panel" style="padding:14px;">
      <strong>Send Official Admin Notice</strong>
      <div class="field mt-8"><label>Title</label><input id="uiNoticeTitle" maxlength="80" value="Notice from Voktalk Support" /></div>
      <div class="field"><label>Message Body</label><textarea id="uiNoticeBody" maxlength="240" placeholder="Write an official warning or update to this user…"></textarea></div>
      <button class="btn btn-teal btn-sm" id="uiSendNoticeBtn">Send Notification</button>
    </div>

    <div class="panel" style="padding:14px;">
      <strong>Safety Reports Against User (${userReports.length})</strong>
      <div class="list mt-8">
        ${userReports.length ? userReports.map((r) => `<div class="small"><span class="pill ${r.status === "open" ? "pill-danger" : "pill-success"}">${esc(r.status)}</span> ${esc(r.reason)}</div>`).join("") : `<div class="small muted">No reports against this user.</div>`}
      </div>
    </div>
  `;

  openDrawer(u.displayName || u.username || "User Inspector", `@${u.username || "—"} · UID: ${uid}`, html);

  $("uiSaveModBtn")?.addEventListener("click", async () => {
    try {
      const profileRef = fs.doc(db, "profiles", uid);
      const snap = await fs.getDoc(profileRef);
      if (!snap.exists()) throw new Error("Profile doc missing.");
      const data = snap.data();
      const nextStatus = $("uiStatus").value;
      const nextVip = $("uiVip").checked;
      const nextBanned = $("uiRoomBanned").checked;
      const nextReason = $("uiBanReason").value.trim().slice(0, 160);
      await fs.updateDoc(profileRef, {
        ...data,
        accountStatus: nextStatus,
        premiumMember: nextVip,
        roomBanned: nextBanned,
        roomBanReason: nextBanned ? nextReason : "",
        updatedAt: fs.serverTimestamp(),
      });
      await writeAuditLog("user_moderation_update", "", uid, `status=${nextStatus}, vip=${nextVip}, roomBan=${nextBanned}`);
      showToast("Saved user moderation changes.");
      closeDrawer();
    } catch (err) { showToast(err.message || "Update failed", true); }
  });

  $("uiSaveXpBtn")?.addEventListener("click", async () => {
    try {
      const level = Math.max(1, Math.min(200, parseInt($("uiLevel").value, 10) || 1));
      const totalXp = Math.max(0, Math.min(10000000, parseInt($("uiXp").value, 10) || 0));
      await fs.updateDoc(fs.doc(db, "profiles", uid), { level, totalXp, updatedAt: fs.serverTimestamp() });
      await writeAuditLog("user_xp_override", "", uid, `Set Lv.${level} / ${totalXp} XP`);
      showToast("Updated Level & XP.");
    } catch (err) { showToast(err.message, true); }
  });

  $("uiManageWalletBtn")?.addEventListener("click", () => {
    closeDrawer();
    switchTab("economy");
    economyMonitor.lookupWallet(uid);
  });

  $("uiQuickGlobalBanBtn")?.addEventListener("click", async () => {
    const reason = $("uiBanReason").value.trim().slice(0, 160) || "Suspended via Super Admin global ban";
    if (!confirm(`Execute global ban for ${u.displayName || uid}${u.deviceIdHash ? " (including device ban)" : ""}?`)) return;
    try {
      const idToken = await currentUser.getIdToken();
      const resp = await fetch(`${getActiveBackendBaseUrl()}/api/admin/user-ban`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${idToken}` },
        body: JSON.stringify({
          action: "ban_global",
          targetUid: uid,
          deviceHash: u.deviceIdHash || "",
          banDevice: Boolean(u.deviceIdHash),
          clearRoomLock: true,
          reason,
        }),
      });
      if (resp.ok) {
        showToast("Server-verified global ban applied & audited.");
        closeDrawer();
        return;
      }
      // Graceful fallback to direct Firestore isAdmin() write when service account isn't set yet
      const profileRef = fs.doc(db, "profiles", uid);
      const snap = await fs.getDoc(profileRef);
      if (!snap.exists()) throw new Error("Profile doc missing.");
      await fs.updateDoc(profileRef, {
        ...snap.data(),
        accountStatus: "suspended",
        roomBanned: true,
        roomBanReason: reason,
        updatedAt: fs.serverTimestamp(),
      });
      if (u.deviceIdHash) {
        await fs.updateDoc(fs.doc(db, "device_registry", u.deviceIdHash), {
          bannedUids: fs.arrayUnion(uid),
          updatedAt: fs.serverTimestamp(),
        }).catch(() => {});
      }
      await fs.deleteDoc(fs.doc(db, "user_active_rooms", uid)).catch(() => {});
      await writeAuditLog("ban_global_direct", "", uid, reason);
      showToast("Global ban applied via direct Firestore rules.");
      closeDrawer();
    } catch (err) {
      showToast(err.message || "Global ban failed", true);
    }
  });

  $("uiBanDeviceBtn")?.addEventListener("click", async () => {
    if (!u.deviceIdHash) return;
    try {
      const idToken = await currentUser.getIdToken();
      const resp = await fetch(`${getActiveBackendBaseUrl()}/api/admin/user-ban`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${idToken}` },
        body: JSON.stringify({ action: "ban_device", deviceHash: u.deviceIdHash, targetUid: uid, reason: "Device banned via Web Console" }),
      });
      if (resp.ok) {
        showToast("Server-verified device ban applied.");
        return;
      }
      await fs.updateDoc(fs.doc(db, "device_registry", u.deviceIdHash), {
        bannedUids: fs.arrayUnion(uid),
        updatedAt: fs.serverTimestamp(),
      });
      await writeAuditLog("device_ban_uid", "", u.deviceIdHash, `Banned UID ${uid} on device`);
      showToast("Added user to device ban list.");
    } catch (err) { showToast(err.message, true); }
  });

  $("uiClearLockBtn")?.addEventListener("click", async () => {
    try {
      const idToken = await currentUser.getIdToken();
      const resp = await fetch(`${getActiveBackendBaseUrl()}/api/admin/user-ban`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${idToken}` },
        body: JSON.stringify({ action: "clear_room_lock", targetUid: uid, reason: "Cleared active room lock via Web" }),
      });
      if (resp.ok) {
        showToast("Active room lock cleared via server.");
        return;
      }
      await fs.deleteDoc(fs.doc(db, "user_active_rooms", uid));
      await writeAuditLog("clear_room_lock", "", uid, "Cleared active room lock from Web");
      showToast("Active room lock cleared.");
    } catch (err) { showToast(err.message, true); }
  });

  $("uiSendNoticeBtn")?.addEventListener("click", async () => {
    const title = $("uiNoticeTitle").value.trim().slice(0, 80);
    const body = $("uiNoticeBody").value.trim().slice(0, 240);
    if (!title || !body) {
      showToast("Enter both title and message.", true);
      return;
    }
    try {
      await fs.addDoc(fs.collection(db, "users", uid, "notifications"), {
        userId: uid,
        type: "admin_notice",
        title,
        body,
        actorId: currentUser.uid,
        actorName: "BIG BOSS",
        read: false,
        createdAt: fs.serverTimestamp(),
      });
      await writeAuditLog("send_admin_notice", "", uid, title);
      $("uiNoticeBody").value = "";
      showToast("Official notice sent to user.");
    } catch (err) { showToast(err.message, true); }
  });
}

document.querySelectorAll("#reportFilters .chip").forEach((chip) => {
  chip.addEventListener("click", () => {
    document.querySelectorAll("#reportFilters .chip").forEach((c) => c.classList.remove("active"));
    chip.classList.add("active");
    reportFilter = chip.dataset.reportFilter;
    renderReports();
  });
});

function renderReports() {
  const root = $("reportsContainer");
  if (!root) return;
  const list = cachedReports.filter((r) => reportFilter === "all" || r.status === reportFilter);
  if (!list.length) {
    root.innerHTML = `<div class="empty-box">No ${esc(reportFilter === "all" ? "" : reportFilter)} safety reports.</div>`;
    return;
  }
  root.innerHTML = list.map((r) => {
    const targetId = r.targetId || r.targetUserId || "";
    return `
      <div class="row-card">
        <div class="row-top">
          <div>
            <div class="flex-wrap" style="gap:6px;">
              <span class="pill ${r.status === "open" ? "pill-danger" : "pill-success"}">${esc((r.status || "open").toUpperCase())}</span>
              <span class="mono muted">${esc(formatTs(r.createdAt))}</span>
            </div>
            <div style="margin-top:6px;font-weight:600;">${esc(r.reason)}</div>
            <div class="mono muted">Target: ${esc(targetId || "—")} · Room: ${esc(r.roomId || "N/A")}</div>
          </div>
          <div class="row-actions">
            ${targetId ? `<button class="btn btn-sm" data-rep-inspect="${esc(targetId)}">Inspect Target</button>` : ""}
            ${r.roomId ? `<button class="btn btn-sm" data-rep-room="${esc(r.roomId)}">Open Room</button>` : ""}
            <button class="btn btn-teal btn-sm" data-rep-toggle="${esc(r.id)}" data-next="${r.status === "open" ? "resolved" : "open"}">
              ${r.status === "open" ? "Mark Resolved" : "Reopen"}
            </button>
          </div>
        </div>
      </div>
    `;
  }).join("");

  root.querySelectorAll("button[data-rep-inspect]").forEach((b) => {
    b.addEventListener("click", () => openUserInspector(b.dataset.repInspect));
  });
  root.querySelectorAll("button[data-rep-room]").forEach((b) => {
    b.addEventListener("click", () => openRoomInspector(b.dataset.repRoom, "controls"));
  });
  root.querySelectorAll("button[data-rep-toggle]").forEach((b) => {
    b.addEventListener("click", async () => {
      const next = b.dataset.next;
      try {
        await fs.updateDoc(fs.doc(db, "reports", b.dataset.repToggle), {
          status: next,
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog(`report_${next}`, "", b.dataset.repToggle, `Report set to ${next} via Web`);
        showToast(`Report marked ${next}.`);
      } catch (err) { showToast(err.message, true); }
    });
  });
}

// =========================================================================
// 3. DEVICES & ACTIVE ROOM LOCKS
// =========================================================================
function renderLocks() {
  const root = $("locksContainer");
  if (!root) return;
  if (!cachedLocks.length) {
    root.innerHTML = `<div class="empty-box">No active room host locks.</div>`;
    return;
  }
  root.innerHTML = `
    <table>
      <thead><tr><th>Owner</th><th>Room ID</th><th>Lock Status</th><th>Updated</th><th>Action</th></tr></thead>
      <tbody>
        ${cachedLocks.map((l) => `
          <tr>
            <td><strong>${esc(profileNameById(l.id))}</strong><div class="mono muted">${esc(l.id)}</div></td>
            <td class="mono">${esc(l.roomId || "—")}</td>
            <td><span class="pill ${l.active ? "pill-gold" : "pill-muted"}">${l.active ? "LOCKED" : "RELEASED"}</span></td>
            <td class="mono muted">${esc(formatTs(l.updatedAt))}</td>
            <td><button class="btn btn-teal btn-sm" data-lock-del="${esc(l.id)}">Clear Lock</button></td>
          </tr>
        `).join("")}
      </tbody>
    </table>
  `;
  root.querySelectorAll("button[data-lock-del]").forEach((b) => {
    b.addEventListener("click", async () => {
      try {
        await fs.deleteDoc(fs.doc(db, "user_active_rooms", b.dataset.lockDel));
        await writeAuditLog("clear_room_lock", "", b.dataset.lockDel, "Cleared host lock from Devices tab");
        showToast("Host room lock cleared.");
      } catch (err) { showToast(err.message, true); }
    });
  });
}

function renderDevices() {
  const root = $("devicesContainer");
  if (!root) return;
  if (!cachedDevices.length) {
    root.innerHTML = `<div class="empty-box">No device registry records yet.</div>`;
    return;
  }
  root.innerHTML = `
    <table>
      <thead><tr><th>Device Hash</th><th>Linked Accounts</th><th>Banned UIDs</th><th>Updated</th><th>Action</th></tr></thead>
      <tbody>
        ${cachedDevices.map((d) => {
          const accts = d.accountUids || [];
          const banned = d.bannedUids || [];
          const flagged = accts.length >= 3;
          return `
            <tr>
              <td class="mono">${esc(d.id.slice(0, 16))}… ${flagged ? `<span class="pill pill-danger">MULTI</span>` : ""}</td>
              <td>${accts.length} accounts</td>
              <td>${banned.length ? `<span class="pill pill-danger">${banned.length} banned</span>` : `<span class="muted">0</span>`}</td>
              <td class="mono muted">${esc(formatTs(d.updatedAt))}</td>
              <td>
                <div class="row-actions">
                  ${banned.length ? `<button class="btn btn-teal btn-sm" data-dev-clear="${esc(d.id)}">Clear Bans</button>` : ""}
                  <button class="btn btn-danger btn-sm" data-dev-del="${esc(d.id)}">Delete</button>
                </div>
              </td>
            </tr>
          `;
        }).join("")}
      </tbody>
    </table>
  `;
  root.querySelectorAll("button[data-dev-clear]").forEach((b) => {
    b.addEventListener("click", async () => {
      try {
        await fs.updateDoc(fs.doc(db, "device_registry", b.dataset.devClear), {
          bannedUids: [],
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog("device_clear_bans", "", b.dataset.devClear, "Cleared device bans");
        showToast("Cleared device bans.");
      } catch (err) { showToast(err.message, true); }
    });
  });
  root.querySelectorAll("button[data-dev-del]").forEach((b) => {
    b.addEventListener("click", async () => {
      if (!confirm("Delete this device registry entry?")) return;
      try {
        await fs.deleteDoc(fs.doc(db, "device_registry", b.dataset.devDel));
        await writeAuditLog("device_delete", "", b.dataset.devDel, "Deleted device registry record");
        showToast("Device record deleted.");
      } catch (err) { showToast(err.message, true); }
    });
  });
}

// =========================================================================
// 4. PLATFORM FEATURES & BIG BOSS VOICE
// =========================================================================
$("testEntryVoiceBtn")?.addEventListener("click", () => {
  const url = safeHttpUrl($("entryAudioUrl").value || "");
  const phrase = $("entryPhrase").value.trim() || "Attention everyone! Big Boss is coming!";
  if (url) {
    new Audio(url).play().catch(() => {
      if ("speechSynthesis" in window) window.speechSynthesis.speak(new SpeechSynthesisUtterance(phrase));
    });
    showToast("Playing custom entry audio preview…");
  } else if ("speechSynthesis" in window) {
    window.speechSynthesis.cancel();
    const u = new SpeechSynthesisUtterance(phrase);
    u.pitch = 0.85;
    u.rate = 0.92;
    window.speechSynthesis.speak(u);
    showToast("Previewing built-in entry voice…");
  } else {
    showToast("Browser speech preview unavailable.", true);
  }
});

$("settingsForm")?.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    const audioUrl = $("entryAudioUrl").value.trim();
    if (audioUrl && !safeHttpUrl(audioUrl)) {
      showToast("Entry audio URL must start with https:// or http://.", true);
      return;
    }
    await fs.setDoc(fs.doc(db, "platform_settings", "runtime"), {
      roomCreationMinLevel: Math.max(1, Math.min(100, parseInt($("minRoomLevel").value, 10) || 30)),
      maxRoomMembers: Math.max(2, Math.min(50, parseInt($("maxRoomMembers").value, 10) || 50)),
      maxRoomSpeakers: Math.max(2, Math.min(10, parseInt($("maxRoomSpeakers").value, 10) || 10)),
      bigBossEntryPhrase: ($("entryPhrase").value.trim() || "Attention everyone! Big Boss is coming!").slice(0, 200),
      bigBossEntryAudioUrl: audioUrl,
      bigBossEntryAudioName: $("entryAudioName").value.trim().slice(0, 120),
      bigBossEntryVoiceEnabled: $("entryAudioEnabled").checked,
      bigBossStealthDefault: $("stealthDefault").checked,
      roomLockEnabledForOwners: $("roomLockEnabledForOwners").checked,
      updatedBy: (currentUser?.email || "").trim().toLowerCase(),
      updatedAt: fs.serverTimestamp(),
    });
    await writeAuditLog("update_platform_settings", "", "runtime", "Updated feature flags & voice settings via Web");
    showToast("App feature flags & BIG BOSS voice settings saved!");
  } catch (err) {
    showToast(err.message || "Failed to save settings", true);
  }
});

// =========================================================================
// 5. PLATFORM ADS STUDIO (FULL CRUD + LIVE PREVIEW)
// =========================================================================
function updateAdPreview() {
  const el = $("adPreviewBox");
  if (!el) return;
  const accent = isValidHexColor($("adAccent")?.value) ? $("adAccent").value.trim() : "#f5b942";
  const title = $("adTitle")?.value.trim() || "Voktalk Live Voice Championship Tonight";
  const subtitle = $("adSubtitle")?.value.trim() || "Join the voice arena with BIG BOSS at 9 PM IST.";
  const cta = $("adCtaLabel")?.value.trim() || "Explore Now";
  el.style.borderColor = accent;
  el.innerHTML = `
    <div class="between" style="gap:6px;">
      <span class="pill pill-gold" style="border-color:${esc(accent)};color:${esc(accent)};">SPONSORED · ${esc(($("adType")?.value || "banner").toUpperCase())}</span>
      <span class="small muted">${esc(($("adPlacement")?.value || "all").toUpperCase())}</span>
    </div>
    <strong>${esc(title)}</strong>
    <div class="small text-2">${esc(subtitle)}</div>
    <div class="mt-8"><span class="pill" style="background:${esc(accent)};color:#121417;border-color:${esc(accent)};">${esc(cta)}</span></div>
  `;
}

["adType", "adPlacement", "adAccent", "adTitle", "adSubtitle", "adCtaLabel"].forEach((id) => {
  $(id)?.addEventListener("input", updateAdPreview);
  $(id)?.addEventListener("change", updateAdPreview);
});
$("adFilterSelect")?.addEventListener("change", renderAds);

function resetAdForm() {
  $("adEditId").value = "";
  $("adFormHeading").textContent = "Create Platform Ad";
  $("adSubmitBtn").textContent = "Publish Ad Live";
  $("adCancelEditBtn").classList.add("hidden");
  $("adTitle").value = "";
  $("adSubtitle").value = "";
  $("adMediaUrl").value = "";
  $("adCtaUrl").value = "";
  $("adCtaLabel").value = "Explore Now";
  $("adAccent").value = "#f5b942";
  updateAdPreview();
}
$("adCancelEditBtn")?.addEventListener("click", resetAdForm);

$("adForm")?.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    const title = $("adTitle").value.trim();
    if (title.length < 2) return showToast("Headline must be at least 2 characters.", true);
    const mediaUrl = $("adMediaUrl").value.trim();
    const ctaUrl = $("adCtaUrl").value.trim();
    if ((mediaUrl && !safeHttpUrl(mediaUrl)) || (ctaUrl && !safeHttpUrl(ctaUrl))) {
      return showToast("Media/CTA URLs must use https:// or http://.", true);
    }
    const accentHex = isValidHexColor($("adAccent").value) ? $("adAccent").value.trim() : "#f5b942";
    const editId = $("adEditId").value.trim();
    const payload = {
      adType: $("adType").value,
      placement: $("adPlacement").value,
      accentHex,
      title: title.slice(0, 80),
      subtitle: $("adSubtitle").value.trim().slice(0, 240),
      mediaUrl,
      ctaLabel: ($("adCtaLabel").value.trim() || "Explore Now").slice(0, 32),
      ctaUrl,
      createdBy: (currentUser?.email || "").trim().toLowerCase(),
      updatedAt: fs.serverTimestamp(),
    };
    if (editId) {
      await fs.updateDoc(fs.doc(db, "platform_ads", editId), payload);
      await writeAuditLog("update_platform_ad", "", editId, title);
      showToast("Campaign updated live.");
    } else {
      await fs.addDoc(fs.collection(db, "platform_ads"), { ...payload, active: true, createdAt: fs.serverTimestamp() });
      await writeAuditLog("create_platform_ad", "", "", title);
      showToast("Platform Ad published live!");
    }
    resetAdForm();
  } catch (err) { showToast(err.message || "Ad save failed", true); }
});

function renderAds() {
  const root = $("adsContainer");
  if (!root) return;
  const f = $("adFilterSelect")?.value || "all";
  const list = cachedAds.filter((a) => f === "all" || (f === "active" ? a.active : !a.active));
  if (!list.length) {
    root.innerHTML = `<div class="empty-box">No campaigns match this filter.</div>`;
    return;
  }
  root.innerHTML = list.map((ad) => `
    <div class="row-card">
      <div class="row-top">
        <div style="min-width:0;flex:1;">
          <div class="flex-wrap" style="gap:6px;margin-bottom:4px;">
            <span class="pill pill-gold">${esc((ad.adType || "banner").toUpperCase())}</span>
            <span class="pill pill-teal">${esc((ad.placement || "all").toUpperCase())}</span>
            <span class="pill ${ad.active ? "pill-success" : "pill-muted"}">${ad.active ? "LIVE" : "PAUSED"}</span>
          </div>
          <strong>${esc(ad.title)}</strong>
          <div class="small text-2">${esc(ad.subtitle || "—")}</div>
          ${ad.mediaUrl ? `<div class="mono muted mt-8" style="word-break:break-all;">${esc(ad.mediaUrl)}</div>` : ""}
        </div>
        <div class="row-actions">
          <button class="btn btn-sm" data-ad-edit="${esc(ad.id)}">Edit</button>
          <button class="btn btn-sm" data-ad-toggle="${esc(ad.id)}" data-active="${ad.active ? "1" : "0"}">${ad.active ? "Pause" : "Activate"}</button>
          <button class="btn btn-danger btn-sm" data-ad-del="${esc(ad.id)}">Delete</button>
        </div>
      </div>
    </div>
  `).join("");

  root.querySelectorAll("button[data-ad-edit]").forEach((b) => {
    b.addEventListener("click", () => {
      const ad = cachedAds.find((x) => x.id === b.dataset.adEdit);
      if (!ad) return;
      $("adEditId").value = ad.id;
      $("adFormHeading").textContent = "Edit Platform Ad";
      $("adSubmitBtn").textContent = "Save Campaign Changes";
      $("adCancelEditBtn").classList.remove("hidden");
      $("adType").value = ad.adType || "banner";
      $("adPlacement").value = ad.placement || "all";
      $("adAccent").value = ad.accentHex || "#f5b942";
      $("adTitle").value = ad.title || "";
      $("adSubtitle").value = ad.subtitle || "";
      $("adMediaUrl").value = ad.mediaUrl || "";
      $("adCtaLabel").value = ad.ctaLabel || "Explore Now";
      $("adCtaUrl").value = ad.ctaUrl || "";
      updateAdPreview();
    });
  });
  root.querySelectorAll("button[data-ad-toggle]").forEach((b) => {
    b.addEventListener("click", async () => {
      const next = b.dataset.active !== "1";
      await fs.updateDoc(fs.doc(db, "platform_ads", b.dataset.adToggle), { active: next, updatedAt: fs.serverTimestamp() });
      showToast(next ? "Ad activated." : "Ad paused.");
    });
  });
  root.querySelectorAll("button[data-ad-del]").forEach((b) => {
    b.addEventListener("click", async () => {
      if (!confirm("Delete this ad permanently?")) return;
      await fs.deleteDoc(fs.doc(db, "platform_ads", b.dataset.adDel));
      showToast("Ad deleted.");
    });
  });
}

// =========================================================================
// 6. AUDIT LOGS & CSV EXPORT
// =========================================================================
$("auditSearchInput")?.addEventListener("input", renderAuditLogs);
$("auditExportCsvBtn")?.addEventListener("click", () => {
  downloadCsv(
    `voktalk-audit-logs-${new Date().toISOString().slice(0, 10)}.csv`,
    ["Timestamp", "Action", "Actor", "Room ID", "Target ID", "Reason"],
    cachedAuditLogs.map((l) => [formatTs(l.createdAt), l.action, l.actorEmail || l.actorId, l.roomId, l.targetId, l.reason])
  );
  showToast("Audit logs exported as CSV.");
});

function renderAuditLogs() {
  const root = $("auditContainer");
  if (!root) return;
  const q = ($("auditSearchInput")?.value || "").trim().toLowerCase();
  const list = cachedAuditLogs.filter((l) => {
    if (!q) return true;
    return `${l.action} ${l.actorEmail} ${l.roomId} ${l.targetId} ${l.reason}`.toLowerCase().includes(q);
  });
  if (!list.length) {
    root.innerHTML = `<div class="empty-box">No audit log entries match this filter.</div>`;
    return;
  }
  root.innerHTML = `
    <table>
      <thead><tr><th>Time</th><th>Action</th><th>Actor</th><th>Room / Target</th><th>Reason</th></tr></thead>
      <tbody>
        ${list.map((l) => `
          <tr>
            <td class="mono muted">${esc(formatTs(l.createdAt))}</td>
            <td><span class="pill pill-gold">${esc(l.action)}</span></td>
            <td class="mono">${esc(l.actorEmail || l.actorId)}</td>
            <td class="mono">${esc(l.roomId || l.targetId || "—")}</td>
            <td>${esc(l.reason || "—")}</td>
          </tr>`).join("")}
      </tbody>
    </table>
  `;
}

// =========================================================================
// 7. INFRASTRUCTURE, VOICE QUOTA & LIVE COTURN TEST
// =========================================================================
function renderVoiceQuota(vq) {
  const container = $("voiceQuotaContainer");
  const pill = $("voiceQuotaMonthPill");
  if (!vq || !vq.providers) {
    pill.textContent = "Unavailable";
    pill.className = "pill pill-muted";
    container.innerHTML = `<div class="empty-box">Voice quota telemetry not returned by backend yet.</div>`;
    return;
  }
  const order = ["LIVEKIT", "AGORA", "JITSI"];
  const activeProvider = order.find((k) => vq.providers[k]?.healthyForRouting) || "JITSI";
  pill.textContent = `${vq.month || "Current"} · Active: ${activeProvider}`;
  pill.className = activeProvider === "LIVEKIT" ? "pill pill-success" : "pill pill-teal";
  container.innerHTML = order.map((key) => {
    const p = vq.providers[key] || {};
    const limit = p.limitMins;
    const used = Math.round(Number(p.usedMins || 0));
    const pct = limit ? Math.min(100, Math.round((used / limit) * 100)) : 0;
    const color = pct >= 90 ? "var(--danger)" : pct >= 75 ? "var(--gold)" : "var(--teal)";
    return `
      <div class="row-card">
        <div class="between">
          <strong>${esc(key)}</strong>
          <span class="pill ${key === activeProvider ? "pill-success" : p.configured || key === "JITSI" ? "pill-teal" : "pill-muted"}">
            ${key === activeProvider ? "ACTIVE ROUTE" : p.configured || key === "JITSI" ? "STANDBY" : "NOT CONFIGURED"}
          </span>
        </div>
        <div class="mono text-2">${limit ? `${used.toLocaleString()} / ${limit.toLocaleString()} mins (${pct}%)` : `${used.toLocaleString()} mins · Unlimited fallback`}</div>
        ${limit ? `<div class="progress-track"><div class="progress-fill" style="width:${pct}%;background:${color};"></div></div>` : ""}
      </div>
    `;
  }).join("");
}

async function refreshInfraStatus() {
  if (!currentUser) return;
  const base = getActiveBackendBaseUrl();
  const healthEl = $("railwayHealthContainer");
  const dbEl = $("dbConfigSummary");
  const supaEl = $("supabaseTelemetryContainer");
  const supaPill = $("supabaseStatusPill");

  healthEl.innerHTML = `<div class="skeleton"></div>`;
  try {
    const idToken = await currentUser.getIdToken();
    const resp = await fetch(`${base}/api/admin/telemetry?limit=25`, {
      cache: "no-store",
      headers: { Authorization: `Bearer ${idToken}` },
    });
    if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
    const t = await resp.json();
    const h = t.service || {};
    dbEl.innerHTML = `
      <div class="row-card"><div class="between"><strong>Firebase Firestore</strong><span class="pill pill-success">LIVE</span></div><div class="small text-2">Rooms, seats, users, Learn CMS, ads, reports, audit logs.</div></div>
      <div class="row-card"><div class="between"><strong>Supabase Postgres Mirror</strong><span class="pill ${h.supabaseConfigured ? "pill-teal" : "pill-muted"}">${h.supabaseConfigured ? "ACTIVE" : "OPTIONAL"}</span></div><div class="small text-2">${h.supabaseConfigured ? "Mirroring call JWTs and admin audit logs." : "Set SUPABASE_URL + SUPABASE_SERVICE_ROLE_KEY on backend to enable."}</div></div>
    `;
    renderVoiceQuota(t.voiceQuota || h.voiceQuota);
    healthEl.innerHTML = `
      <div class="row-card">
        <div class="flex-wrap" style="gap:6px;">
          <span class="pill pill-success">BACKEND ONLINE</span>
          <span class="pill ${h.jitsiJwtConfigured ? "pill-teal" : "pill-gold"}">${h.jitsiJwtConfigured ? "JITSI JWT READY" : "JWT FALLBACK (FFMuc)"}</span>
          <span class="pill ${h.turnConfigured ? "pill-teal" : "pill-muted"}">${h.turnConfigured ? "COTURN READY" : "COTURN OPTIONAL"}</span>
          <span class="pill ${h.serviceAccountConfigured ? "pill-success" : "pill-gold"}">${h.serviceAccountConfigured ? "ADMIN SDK READY" : "SERVICE ACCT OPTIONAL"}</span>
        </div>
        <div class="mono text-2">Base: ${esc(base)}</div>
        <div class="mono text-2">Jitsi Domain: ${esc(h.jitsiDomain || "meet.ffmuc.net (fallback)")}</div>
        <div class="mono muted">Uptime: ${esc(h.uptimeSeconds ?? 0)}s</div>
      </div>
    `;
    if (t.configured) {
      const calls = t.callAuditEvents || [];
      supaPill.textContent = `${calls.length} call events`;
      supaPill.className = "pill pill-success";
      supaEl.innerHTML = calls.length
        ? `<table><thead><tr><th>Time</th><th>UID</th><th>Room</th><th>Role</th></tr></thead><tbody>${calls.map((c) => `<tr><td class="mono">${esc(c.created_at || "—")}</td><td class="mono">${esc(c.user_id || "—")}</td><td class="mono">${esc(c.room_name || "—")}</td><td><span class="pill pill-teal">${esc(c.role || "listener")}</span></td></tr>`).join("")}</tbody></table>`
        : `<div class="empty-box">Supabase connected — no call token events recorded yet.</div>`;
    } else {
      supaPill.textContent = "Firebase Only";
      supaPill.className = "pill pill-muted";
      supaEl.innerHTML = `<div class="empty-box">Running cleanly on Firebase Firestore (Supabase mirror optional).</div>`;
    }
  } catch (err) {
    healthEl.innerHTML = `<div class="error-box">Could not reach telemetry endpoint at ${esc(base)} (${esc(err.message)}). Configure <code>RAILWAY_API_URL</code> if hosting the token backend separately.</div>`;
    dbEl.innerHTML = `<div class="row-card"><div class="between"><strong>Firebase Firestore</strong><span class="pill pill-success">LIVE</span></div><div class="small text-2">All Super Admin room, user, feature, ad &amp; Learn CMS controls operate directly on Firestore.</div></div>`;
    renderVoiceQuota(null);
  }
}

$("refreshInfraBtn")?.addEventListener("click", refreshInfraStatus);
$("testTurnBtn")?.addEventListener("click", async () => {
  if (!currentUser) return;
  const out = $("turnTestResult");
  const base = getActiveBackendBaseUrl();
  out.innerHTML = `<div class="skeleton"></div>`;
  try {
    const idToken = await currentUser.getIdToken();
    const resp = await fetch(`${base}/api/turn-credentials?ttlSeconds=600&carrier=jio`, {
      method: "GET",
      headers: { Authorization: `Bearer ${idToken}` },
    });
    const data = await resp.json();
    if (!resp.ok) throw new Error(data.error || `HTTP ${resp.status}`);
    const iceCount = Array.isArray(data.iceServers) ? data.iceServers.length : 0;
    out.innerHTML = `
      <div class="info-box small">
        <strong>CoTURN Credentials Ready!</strong> Generated ${iceCount} ICE entries (STUN/TURN/TURNS) · TTL: ${esc(data.ttlSeconds || 600)}s · Carrier profile: ${esc(data.carrier || "auto")}.
        <div class="mono mt-8">${(data.iceServers || []).map((s) => esc(Array.isArray(s.urls) ? s.urls.join(", ") : s.urls)).join("<br/>")}</div>
      </div>
    `;
  } catch (err) {
    out.innerHTML = `<div class="error-box small">CoTURN check failed: ${esc(err.message)}. Ensure <code>TURN_HOST</code> and <code>TURN_CREDENTIALS</code> are set on the backend.</div>`;
  }
});

// Initialize stage, Live Room Console, Learn CMS, Economy & Jitsi Monitor bindings
roomStage.bindStageEvents();
liveRoomConsole.bindEvents();
learnCms.bindEvents();
economyMonitor.bindEvents(() => cachedRooms);
