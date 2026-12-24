// Real-time in-dashboard Voktalk Live Room Console (Seats, Chat, Presence, YouTube & Controls).
// Connects directly to the exact Firestore subcollections used by the Android app:
//   - rooms/{roomId}
//   - rooms/{roomId}/seats       (filtered by where("roomId","==",roomId))
//   - rooms/{roomId}/messages    (filtered by where("roomId","==",roomId))
//   - rooms/{roomId}/presence

import { $, esc, formatTs, safeHttpUrl, showToast } from "./admin-core.js";

const STALE_PRESENCE_MS = 180_000;

export function createLiveRoomConsole({
  fs,
  getDb,
  getUser,
  writeAuditLog,
  onQuickAction,
  onInspectUser,
  onInspectRoom,
  onOpenAudioBridge,
  onExitConsole,
}) {
  let activeRoomId = "";
  let activeRoomData = null;
  let stealthMode = false;
  let unsubs = [];
  let presenceTimer = null;
  let cachedSeats = [];
  let cachedMessages = [];
  let cachedPresence = [];

  function stopListeners() {
    unsubs.forEach((fn) => {
      try { fn(); } catch (_) {}
    });
    unsubs = [];
    if (presenceTimer) {
      clearInterval(presenceTimer);
      presenceTimer = null;
    }
  }

  async function pingAdminPresence(roomId) {
    const db = getDb();
    const user = getUser();
    if (!db || !user || !roomId || stealthMode) return;
    try {
      await fs.setDoc(fs.doc(db, "rooms", roomId, "presence", user.uid), {
        roomId,
        userId: user.uid,
        displayName: "BIG BOSS",
        lastActiveEpochMs: Date.now(),
        updatedAt: fs.serverTimestamp(),
      });
    } catch (_) {
      // Non-fatal if rules reject transient update
    }
  }

  async function clearPresence(roomId, targetUid) {
    const db = getDb();
    if (!db || !roomId || !targetUid) return;
    await fs.deleteDoc(fs.doc(db, "rooms", roomId, "presence", targetUid));
  }

  function renderHeader() {
    const room = activeRoomData;
    const titleEl = $("liveRoomTitle");
    const metaEl = $("liveRoomMeta");
    const badgesEl = $("liveRoomBadges");
    if (!titleEl || !room) return;

    titleEl.textContent = room.title || room.roomCode || room.id;
    metaEl.textContent = `Code: ${room.roomCode || room.id} · Host: ${room.ownerUsername || "Unknown"} · ${room.category || "Chat"} · ${Number(room.memberCount) || 0}/${Number(room.maxMembers) || 50} members`;

    const st = room.status || "active";
    const stClass = st === "active" ? "pill-success" : st === "locked" ? "pill-gold" : st === "suspended" ? "pill-danger" : "pill-muted";
    badgesEl.innerHTML = `
      <span class="pill ${stClass}">${esc(st.toUpperCase())}</span>
      <span class="pill pill-muted">${esc((room.visibility || "public").toUpperCase())}</span>
      <span class="pill pill-blue">${esc((room.voiceProvider || "JITSI").toUpperCase())}</span>
      <span class="pill ${stealthMode ? "pill-teal" : "pill-gold"}">${stealthMode ? "GHOST / STEALTH" : "BIG BOSS LIVE"}</span>
      ${room.bigBossTakeoverActive ? `<span class="pill pill-danger">TAKEOVER LIVE</span>` : ""}
    `;

    const ytBox = $("liveRoomYtBox");
    if (ytBox) {
      if (room.youtubeVideoId) {
        const thumb = safeHttpUrl(room.youtubeThumbnailUrl || "");
        ytBox.innerHTML = `
          <div class="live-yt-card">
            ${thumb ? `<img src="${esc(thumb)}" alt="" class="live-yt-thumb" />` : ""}
            <div style="min-width:0;flex:1;">
              <div class="small" style="font-weight:700;color:var(--teal);">${room.youtubePlaying ? "PLAYING NOW" : "PAUSED"}</div>
              <div class="small truncate" style="font-weight:600;">${esc(room.youtubeVideoTitle || room.youtubeVideoId)}</div>
              <div class="small muted truncate">${esc(room.youtubeChannelTitle || "")}</div>
            </div>
            <button class="btn btn-danger btn-sm" id="lrClearYtBtn" type="button">Stop YT</button>
          </div>
        `;
        $("lrClearYtBtn")?.addEventListener("click", stopYouTube);
      } else {
        ytBox.innerHTML = `<div class="small muted">No YouTube / music track playing right now.</div>`;
      }
    }

    const takeoverBtn = $("lrTakeoverBtn");
    if (takeoverBtn) {
      takeoverBtn.textContent = room.bigBossTakeoverActive ? "Release Takeover" : "Takeover";
      takeoverBtn.className = `btn btn-sm ${room.bigBossTakeoverActive ? "btn-danger" : "btn-gold"}`;
    }
  }

  function renderSeats() {
    const root = $("liveRoomSeats");
    const countEl = $("liveRoomSeatsCount");
    if (!root) return;

    const sorted = [...cachedSeats].sort((a, b) => (Number(a.seatNumber) || 0) - (Number(b.seatNumber) || 0));
    const occupied = sorted.filter((s) => s.occupantId).length;
    if (countEl) countEl.textContent = `${occupied}/${sorted.length || 10} speaking`;

    if (!sorted.length) {
      root.innerHTML = `<div class="empty-box small">No speaker seats initialized in this room yet.</div>`;
      return;
    }

    root.innerHTML = sorted.map((s) => {
      const seatNum = Number(s.seatNumber) || 0;
      const isOccupied = Boolean(s.occupantId);
      const mic = s.micPermission || "allowed";
      const isMuted = mic !== "allowed";
      const locked = Boolean(s.seatLocked);
      return `
        <div class="seat-card ${isOccupied ? "occupied" : ""} ${locked ? "locked" : ""}">
          <div class="between" style="gap:6px;">
            <span class="mono" style="color:var(--gold);font-weight:700;">#${seatNum}</span>
            <div class="flex" style="gap:4px;">
              ${locked ? `<span class="pill pill-danger">LOCKED</span>` : ""}
              ${isOccupied ? `<span class="pill ${isMuted ? "pill-muted" : "pill-success"}">${isMuted ? esc(mic.replace(/_/g, " ").toUpperCase()) : "MIC ON"}</span>` : ""}
            </div>
          </div>
          <div class="small truncate" style="font-weight:700;margin-top:6px;">
            ${isOccupied ? esc(s.occupantName || s.occupantId) : `<span class="muted">Empty Seat</span>`}
          </div>
          ${isOccupied ? `<div class="small muted">Lv.${Number(s.occupantLevel) || 1}${s.occupantPremium ? " · VIP" : ""}</div>` : ""}
          <div class="flex-wrap" style="gap:4px;margin-top:8px;">
            ${isOccupied ? `
              <button class="btn btn-sm ${isMuted ? "btn-teal" : "btn-gold"}" data-seat-act="${isMuted ? "unmute" : "mute"}" data-seat="${seatNum}" type="button">${isMuted ? "Unmute" : "Mute"}</button>
              <button class="btn btn-danger btn-sm" data-seat-act="kick" data-seat="${seatNum}" data-uid="${esc(s.occupantId)}" type="button">Kick</button>
              <button class="btn btn-sm" data-seat-act="inspect" data-uid="${esc(s.occupantId)}" type="button">User</button>
            ` : ""}
            <button class="btn btn-sm" data-seat-act="${locked ? "unlock" : "lock"}" data-seat="${seatNum}" type="button">${locked ? "Unlock" : "Lock"}</button>
          </div>
        </div>
      `;
    }).join("");

    root.querySelectorAll("button[data-seat-act]").forEach((btn) => {
      btn.addEventListener("click", () => handleSeatAction(btn.dataset.seatAct, Number(btn.dataset.seat), btn.dataset.uid || ""));
    });
  }

  function renderMessages() {
    const root = $("liveRoomChatList");
    const countEl = $("liveRoomMsgCount");
    if (!root) return;

    const sorted = [...cachedMessages].sort((a, b) => {
      const ta = (a.createdAt?.seconds || 0) * 1000 + Math.floor((a.createdAt?.nanoseconds || 0) / 1e6);
      const tb = (b.createdAt?.seconds || 0) * 1000 + Math.floor((b.createdAt?.nanoseconds || 0) / 1e6);
      return ta - tb;
    });
    if (countEl) countEl.textContent = `${sorted.length}`;

    if (!sorted.length) {
      root.innerHTML = `<div class="empty-box small">No chat messages in this room yet. Send a message as BIG BOSS below!</div>`;
      return;
    }

    const wasNearBottom = root.scrollHeight - root.scrollTop - root.clientHeight < 90;
    root.innerHTML = sorted.map((m) => {
      const isAdmin = m.senderRole === "safety_admin";
      const isSystem = m.messageType === "system";
      const isGift = m.messageType === "gift";
      return `
        <div class="chat-msg ${isAdmin ? "admin" : ""} ${isSystem ? "system" : ""} ${isGift ? "gift" : ""}">
          <div class="between" style="gap:8px;">
            <div class="flex" style="gap:6px;min-width:0;">
              <strong class="small truncate">${esc(m.senderName || "User")}</strong>
              ${isAdmin ? `<span class="pill pill-gold">BIG BOSS</span>` : ""}
              ${m.senderRole === "owner" ? `<span class="pill pill-teal">HOST</span>` : ""}
              ${isGift ? `<span class="pill pill-blue">GIFT${m.giftCoins ? ` · ${Number(m.giftCoins)}` : ""}</span>` : ""}
            </div>
            <span class="small muted">${esc(formatTs(m.createdAt))}</span>
          </div>
          <div class="small" style="margin-top:3px;word-break:break-word;">${esc(m.content || "")}</div>
        </div>
      `;
    }).join("");

    if (wasNearBottom) {
      root.scrollTop = root.scrollHeight;
    }
  }

  function renderPresence() {
    const root = $("liveRoomPresenceList");
    const countEl = $("liveRoomPresenceCount");
    if (!root) return;

    const now = Date.now();
    const seatedIds = new Set(cachedSeats.filter((s) => s.occupantId).map((s) => s.occupantId));
    const sorted = [...cachedPresence].sort((a, b) => (Number(b.lastActiveEpochMs) || 0) - (Number(a.lastActiveEpochMs) || 0));
    const activeCount = sorted.filter((p) => now - (Number(p.lastActiveEpochMs) || 0) <= STALE_PRESENCE_MS).length;
    if (countEl) countEl.textContent = `${activeCount} active`;

    if (!sorted.length) {
      root.innerHTML = `<div class="empty-box small">No active presence heartbeats right now.</div>`;
      return;
    }

    root.innerHTML = sorted.map((p) => {
      const uid = p.userId || p.id;
      const isFresh = now - (Number(p.lastActiveEpochMs) || 0) <= STALE_PRESENCE_MS;
      const onSeat = seatedIds.has(uid);
      return `
        <div class="row-card" style="padding:9px 11px;">
          <div class="between" style="gap:6px;">
            <div style="min-width:0;">
              <div class="flex" style="gap:5px;">
                <span class="small" style="font-weight:700;">${esc(p.displayName || uid)}</span>
                ${onSeat ? `<span class="pill pill-gold">ON SEAT</span>` : ""}
                <span class="pill ${isFresh ? "pill-success" : "pill-muted"}">${isFresh ? "LIVE" : "IDLE"}</span>
              </div>
              <div class="mono small muted truncate">${esc(uid)}</div>
            </div>
            <div class="flex-wrap" style="gap:4px;">
              <button class="btn btn-sm" data-pres-act="inspect" data-uid="${esc(uid)}" type="button">User</button>
              <button class="btn btn-sm" data-pres-act="kick" data-uid="${esc(uid)}" type="button">Remove</button>
              <button class="btn btn-danger btn-sm" data-pres-act="ban" data-uid="${esc(uid)}" type="button">Ban</button>
            </div>
          </div>
        </div>
      `;
    }).join("");

    root.querySelectorAll("button[data-pres-act]").forEach((btn) => {
      btn.addEventListener("click", () => handlePresenceAction(btn.dataset.presAct, btn.dataset.uid || ""));
    });
  }

  async function handleSeatAction(action, seatNum, uid) {
    const db = getDb();
    if (!db || !activeRoomId) return;
    if (action === "inspect" && uid) {
      onInspectUser?.(uid);
      return;
    }
    const seatRef = fs.doc(db, "rooms", activeRoomId, "seats", String(seatNum));
    try {
      if (action === "mute") {
        await fs.updateDoc(seatRef, { micPermission: "platform_muted", updatedAt: fs.serverTimestamp() });
        await writeAuditLog?.("mute_seat_web", activeRoomId, uid, `Muted seat #${seatNum} from Live Console`);
        showToast(`Seat #${seatNum} muted.`);
      } else if (action === "unmute") {
        await fs.updateDoc(seatRef, { micPermission: "allowed", updatedAt: fs.serverTimestamp() });
        await writeAuditLog?.("unmute_seat_web", activeRoomId, uid, `Unmuted seat #${seatNum} from Live Console`);
        showToast(`Seat #${seatNum} unmuted.`);
      } else if (action === "lock") {
        await fs.updateDoc(seatRef, { seatLocked: true, updatedAt: fs.serverTimestamp() });
        await writeAuditLog?.("lock_seat_web", activeRoomId, "", `Locked seat #${seatNum}`);
        showToast(`Seat #${seatNum} locked.`);
      } else if (action === "unlock") {
        await fs.updateDoc(seatRef, { seatLocked: false, updatedAt: fs.serverTimestamp() });
        await writeAuditLog?.("unlock_seat_web", activeRoomId, "", `Unlocked seat #${seatNum}`);
        showToast(`Seat #${seatNum} unlocked.`);
      } else if (action === "kick") {
        await fs.updateDoc(seatRef, {
          occupantId: "",
          occupantName: "",
          occupantLevel: 0,
          occupantPremium: false,
          occupantLocked: false,
          micPermission: "allowed",
          voteUids: [],
          updatedAt: fs.serverTimestamp(),
        });
        await writeAuditLog?.("kick_seat_web", activeRoomId, uid, `Removed occupant from seat #${seatNum}`);
        showToast(`Removed speaker from seat #${seatNum}.`);
      }
    } catch (err) {
      showToast(err?.message || "Seat action failed.", true);
    }
  }

  async function handlePresenceAction(action, uid) {
    const db = getDb();
    if (!db || !activeRoomId || !uid) return;
    if (action === "inspect") {
      onInspectUser?.(uid);
      return;
    }
    try {
      if (action === "kick") {
        await clearPresence(activeRoomId, uid);
        await writeAuditLog?.("kick_presence_web", activeRoomId, uid, "Removed user presence from Live Console");
        showToast("Removed user from live room presence.");
      } else if (action === "ban") {
        if (!confirm(`Ban user ${uid} from this room?`)) return;
        await fs.updateDoc(fs.doc(db, "rooms", activeRoomId), {
          bannedUids: fs.arrayUnion(uid),
          approvedMemberUids: fs.arrayRemove(uid),
          updatedAt: fs.serverTimestamp(),
        });
        await clearPresence(activeRoomId, uid).catch(() => {});
        await writeAuditLog?.("ban_room_user_web", activeRoomId, uid, "Banned from Live Room Console");
        showToast("User banned from room.");
      }
    } catch (err) {
      showToast(err?.message || "Action failed.", true);
    }
  }

  async function stopYouTube() {
    const db = getDb();
    if (!db || !activeRoomId) return;
    try {
      await fs.updateDoc(fs.doc(db, "rooms", activeRoomId), {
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
      await writeAuditLog?.("force_clear_youtube", activeRoomId, "", "Stopped YouTube from Live Room Console");
      showToast("YouTube playback stopped.");
    } catch (err) {
      showToast(err?.message || "Could not stop YouTube.", true);
    }
  }

  async function sendChatMessage(text, messageType = "text") {
    const db = getDb();
    const user = getUser();
    const clean = String(text || "").trim().slice(0, 300);
    if (!db || !user || !activeRoomId || !clean) return;
    try {
      await fs.addDoc(fs.collection(db, "rooms", activeRoomId, "messages"), {
        roomId: activeRoomId,
        senderId: user.uid,
        senderName: stealthMode ? "Voktalk Admin" : "BIG BOSS",
        senderLevel: 100,
        senderRole: "safety_admin",
        messageType: messageType === "system" ? "system" : "text",
        content: clean,
        createdAt: fs.serverTimestamp(),
      });
      const input = $("liveRoomChatInput");
      if (input) input.value = "";
    } catch (err) {
      showToast(err?.message || "Failed to send message.", true);
    }
  }

  function enterRoom(room, { stealth = false } = {}) {
    const db = getDb();
    if (!db || !room?.id) return;
    stopListeners();
    activeRoomId = room.id;
    activeRoomData = room;
    stealthMode = Boolean(stealth);
    cachedSeats = [];
    cachedMessages = [];
    cachedPresence = [];

    renderHeader();
    renderSeats();
    renderMessages();
    renderPresence();

    // Live room doc
    unsubs.push(
      fs.onSnapshot(
        fs.doc(db, "rooms", activeRoomId),
        (snap) => {
          if (!snap.exists()) {
            showToast("This room was closed or deleted.", true);
            leaveRoom();
            return;
          }
          activeRoomData = { id: snap.id, ...snap.data() };
          renderHeader();
        },
        (err) => showToast(`Room sync error: ${err.message}`, true)
      )
    );

    // Live seats (filter roomId == activeRoomId to satisfy firestore.rules list constraint)
    unsubs.push(
      fs.onSnapshot(
        fs.query(fs.collection(db, "rooms", activeRoomId, "seats"), fs.where("roomId", "==", activeRoomId)),
        (snap) => {
          cachedSeats = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          renderSeats();
          renderPresence();
        },
        (err) => {
          const el = $("liveRoomSeats");
          if (el) el.innerHTML = `<div class="error-box small">Seats error: ${esc(err.message)}</div>`;
        }
      )
    );

    // Live room chat messages (filter roomId == activeRoomId to satisfy firestore.rules list constraint)
    unsubs.push(
      fs.onSnapshot(
        fs.query(
          fs.collection(db, "rooms", activeRoomId, "messages"),
          fs.where("roomId", "==", activeRoomId),
          fs.limit(120)
        ),
        (snap) => {
          cachedMessages = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          renderMessages();
        },
        (err) => {
          const el = $("liveRoomChatList");
          if (el) el.innerHTML = `<div class="error-box small">Chat error: ${esc(err.message)}</div>`;
        }
      )
    );

    // Live presence
    unsubs.push(
      fs.onSnapshot(
        fs.collection(db, "rooms", activeRoomId, "presence"),
        (snap) => {
          cachedPresence = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          renderPresence();
        },
        (err) => {
          const el = $("liveRoomPresenceList");
          if (el) el.innerHTML = `<div class="error-box small">Presence error: ${esc(err.message)}</div>`;
        }
      )
    );

    if (!stealthMode) {
      pingAdminPresence(activeRoomId);
      presenceTimer = setInterval(() => pingAdminPresence(activeRoomId), 60_000);
    }
  }

  async function leaveRoom() {
    const prevId = activeRoomId;
    const wasStealth = stealthMode;
    stopListeners();
    activeRoomId = "";
    activeRoomData = null;
    cachedSeats = [];
    cachedMessages = [];
    cachedPresence = [];
    const user = getUser();
    if (prevId && !wasStealth && user) {
      await clearPresence(prevId, user.uid).catch(() => {});
    }
    onExitConsole?.();
  }

  function bindEvents() {
    $("lrBackBtn")?.addEventListener("click", () => leaveRoom());
    $("lrAudioBridgeBtn")?.addEventListener("click", () => {
      if (activeRoomData) onOpenAudioBridge?.(activeRoomData, stealthMode);
    });
    $("lrArrivalBtn")?.addEventListener("click", () => {
      if (activeRoomId) onQuickAction?.("arrival", activeRoomId);
    });
    $("lrTakeoverBtn")?.addEventListener("click", () => {
      if (!activeRoomId) return;
      onQuickAction?.(activeRoomData?.bigBossTakeoverActive ? "release" : "takeover", activeRoomId);
    });
    $("lrMuteAllBtn")?.addEventListener("click", () => {
      if (activeRoomId) onQuickAction?.("muteall", activeRoomId);
    });
    $("lrSettingsBtn")?.addEventListener("click", () => {
      if (activeRoomId) onInspectRoom?.(activeRoomId, "controls");
    });
    $("liveRoomChatForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const input = $("liveRoomChatInput");
      const typeSel = $("liveRoomChatType");
      await sendChatMessage(input?.value || "", typeSel?.value || "text");
    });
  }

  return {
    bindEvents,
    enterRoom,
    leaveRoom,
    getActiveRoomId: () => activeRoomId,
  };
}
