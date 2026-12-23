// Shared DOM, security, audit, CSV, drawer, and live Jitsi audio room stage helpers.

export const $ = (id) => document.getElementById(id);

export function esc(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function safeHttpUrl(raw) {
  const s = String(raw || "").trim();
  if (!s) return "";
  try {
    const u = new URL(s);
    if (u.protocol === "https:" || u.protocol === "http:") return u.href;
  } catch (_) {}
  return "";
}

export function isValidHexColor(raw) {
  return /^#[0-9a-fA-F]{6}$/.test(String(raw || "").trim());
}

export function slugifyId(raw, prefix = "item") {
  const clean = String(raw || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 64);
  if (clean.length >= 2) return clean;
  return `${prefix}_${Date.now().toString(36)}`;
}

export function formatTs(ts) {
  if (!ts) return "—";
  let date = null;
  if (typeof ts.toDate === "function") date = ts.toDate();
  else if (typeof ts.seconds === "number") date = new Date(ts.seconds * 1000);
  else if (typeof ts === "number") date = new Date(ts);
  else if (typeof ts === "string") date = new Date(ts);
  if (!date || Number.isNaN(date.getTime())) return "—";
  return date.toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function csvCell(value) {
  const s = String(value ?? "");
  // Prevent CSV formula injection in Excel/Sheets
  const safe = /^[=+\-@\t\r]/.test(s) ? `'${s}` : s;
  return `"${safe.replace(/"/g, '""')}"`;
}

export function downloadCsv(filename, headers, rows) {
  const lines = [headers.map(csvCell).join(",")];
  for (const r of rows) lines.push(r.map(csvCell).join(","));
  const blob = new Blob([lines.join("\n")], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

let toastTimer = null;
export function showToast(msg, isError = false) {
  const el = $("toast");
  if (!el) return;
  el.textContent = String(msg || "");
  el.className = `toast show ${isError ? "error" : ""}`;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { el.className = "toast"; }, 3800);
}

export function openDrawer(title, subtitle = "", bodyHtml = "") {
  const backdrop = $("drawerBackdrop");
  $("drawerTitle").textContent = title;
  $("drawerSub").textContent = subtitle;
  $("drawerBody").innerHTML = bodyHtml;
  backdrop.classList.remove("hidden");
  backdrop.setAttribute("aria-hidden", "false");
}

export function closeDrawer() {
  const backdrop = $("drawerBackdrop");
  if (!backdrop) return;
  backdrop.classList.add("hidden");
  backdrop.setAttribute("aria-hidden", "true");
  $("drawerBody").innerHTML = "";
}

// --- Live In-Browser Jitsi Audio Room Stage ---
const DEFAULT_COMMUNITY_JITSI = "https://meet.ffmuc.net";
const loadedExternalScripts = new Map();

function loadJitsiExternalApi(serverUrl) {
  const origin = new URL(serverUrl).origin;
  if (loadedExternalScripts.has(origin)) {
    return loadedExternalScripts.get(origin);
  }
  const promise = new Promise((resolve, reject) => {
    const script = document.createElement("script");
    script.src = `${origin}/external_api.js`;
    script.async = true;
    script.onload = () => {
      if (window.JitsiMeetExternalAPI) resolve(window.JitsiMeetExternalAPI);
      else reject(new Error("JitsiMeetExternalAPI unavailable after script load."));
    };
    script.onerror = () => reject(new Error(`Could not load ${origin}/external_api.js`));
    document.head.appendChild(script);
  });
  loadedExternalScripts.set(origin, promise);
  return promise;
}

export function createRoomStageController({
  getTokenApiBase,
  getCurrentUser,
  onTriggerArrival,
  onTriggerTakeover,
  onReleaseTakeover,
  onMuteAll,
}) {
  let apiInstance = null;
  let activeRoom = null;
  let isMuted = true;
  let activeJoinUrl = "";
  let expanded = false;
  let minimized = false;

  function setControlsVisible() {
    const stage = $("roomStage");
    if (!stage) return;
    stage.classList.toggle("expanded", expanded);
    stage.classList.toggle("minimized", minimized);
    $("stageExpandBtn").textContent = expanded ? "Dock" : "Expand";
    $("stageMinimizeBtn").textContent = minimized ? "Show" : "Hide";
    $("stageMuteBtn").textContent = isMuted ? "Unmute Mic" : "Mute Mic";
    $("stageMuteBtn").className = `btn btn-sm ${isMuted ? "btn-gold" : "btn-teal"}`;
  }

  function leaveRoom() {
    if (apiInstance) {
      try { apiInstance.dispose(); } catch (_) {}
      apiInstance = null;
    }
    const mount = $("stageEmbedMount");
    if (mount) mount.innerHTML = "";
    activeRoom = null;
    activeJoinUrl = "";
    $("roomStage").classList.add("hidden");
    showToast("Left live audio room stage.");
  }

  async function enterRoom(room, { stealth = false, fireArrival = true } = {}) {
    if (!room) return;
    if (apiInstance) {
      try { apiInstance.dispose(); } catch (_) {}
      apiInstance = null;
    }

    activeRoom = room;
    isMuted = true; // Join muted first for zero feedback / clean stealth
    minimized = false;

    const stage = $("roomStage");
    const mount = $("stageEmbedMount");
    stage.classList.remove("hidden");
    $("stageRoomTitle").textContent = room.title || room.roomCode || "Voice Room";
    $("stageRoomMeta").textContent = `${room.roomCode || room.id} · ${stealth ? "GHOST / STEALTH" : "BIG BOSS"}`;
    $("stageServerPill").textContent = "Connecting…";
    $("stageServerPill").className = "pill pill-muted";
    mount.innerHTML = `<div class="stage-placeholder">Preparing secure audio session…</div>`;
    setControlsVisible();

    const roomCodeSlug = String(room.roomCode || room.id || "room")
      .trim()
      .toLowerCase()
      .replace(/[^a-z0-9_-]/g, "");
    let conferenceName = `vdaa-room-${roomCodeSlug || "lobby"}`;
    const displayName = stealth ? "Voktalk_Monitor" : "BIG BOSS";

    let serverUrl = DEFAULT_COMMUNITY_JITSI;
    let jwtToken = "";
    let serverModeLabel = "FFMuc Community";
    let arrivalAlreadyTriggered = false;

    const apiBase = typeof getTokenApiBase === "function" ? getTokenApiBase() : "";
    const user = typeof getCurrentUser === "function" ? getCurrentUser() : null;

    if (apiBase && user) {
      try {
        const idToken = await user.getIdToken();
        const entryResp = await fetch(`${apiBase}/api/admin/room-entry`, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${idToken}`,
          },
          body: JSON.stringify({
            roomId: room.id,
            roomCode: room.roomCode || room.id,
            mode: stealth ? "stealth" : "normal",
            fireArrival: !stealth && fireArrival,
            displayName,
          }),
        });
        if (entryResp.ok) {
          const data = await entryResp.json();
          const validServer = safeHttpUrl(data.serverUrl);
          if (validServer) serverUrl = validServer;
          if (data.conferenceName) conferenceName = String(data.conferenceName);
          if (data.token) {
            jwtToken = String(data.token);
            serverModeLabel = `JWT · ${new URL(serverUrl).hostname}`;
          } else {
            serverModeLabel = data.serverMode === "community_fallback" ? "FFMuc Community" : serverModeLabel;
          }
          arrivalAlreadyTriggered = Boolean(data.arrivalTriggered);
        }
      } catch (_) {
        // Fallback below if /api/admin/room-entry is unreachable on legacy backend
      }
    }

    if (!stealth && fireArrival && !arrivalAlreadyTriggered && typeof onTriggerArrival === "function") {
      try { await onTriggerArrival(room.id); } catch (_) {}
    }

    const safeDomain = new URL(serverUrl).host;
    const hashParams = new URLSearchParams({
      "config.startAudioOnly": "true",
      "config.startWithAudioMuted": "true",
      "config.startWithVideoMuted": "true",
      "config.prejoinPageEnabled": "false",
      "config.disableDeepLinking": "true",
      "userInfo.displayName": displayName,
    });
    activeJoinUrl = `${serverUrl}/${encodeURIComponent(conferenceName)}${jwtToken ? `?jwt=${encodeURIComponent(jwtToken)}` : ""}#${hashParams.toString()}`;

    $("stageServerPill").textContent = serverModeLabel;
    $("stageServerPill").className = jwtToken ? "pill pill-success" : "pill pill-gold";

    try {
      const ExternalAPI = await loadJitsiExternalApi(serverUrl);
      mount.innerHTML = "";
      apiInstance = new ExternalAPI(safeDomain, {
        roomName: conferenceName,
        parentNode: mount,
        width: "100%",
        height: "100%",
        ...(jwtToken ? { jwt: jwtToken } : {}),
        userInfo: { displayName },
        configOverwrite: {
          startAudioOnly: true,
          startWithAudioMuted: true,
          startWithVideoMuted: true,
          prejoinPageEnabled: false,
          disableDeepLinking: true,
          enableNoisyMicDetection: true,
          enableWelcomePage: false,
          enableClosePage: false,
        },
        interfaceConfigOverwrite: {
          MOBILE_APP_PROMO: false,
          SHOW_JITSI_WATERMARK: false,
          SHOW_WATERMARK_FOR_GUESTS: false,
          TOOLBAR_BUTTONS: ["microphone", "hangup", "tileview", "settings", "desktop"],
        },
      });

      apiInstance.addListener("audioMuteStatusChanged", (evt) => {
        isMuted = Boolean(evt?.muted);
        setControlsVisible();
      });
      apiInstance.addListener("readyToClose", () => {
        leaveRoom();
      });
      showToast(`Joined ${room.title || conferenceName} (${stealth ? "Stealth, muted" : "Muted until you unmute"}).`);
    } catch (err) {
      // Safe iframe fallback when external_api.js is blocked by CSP/adblock
      mount.innerHTML = `
        <div class="stage-placeholder">
          <div>
            <strong>Embedded Jitsi script blocked by browser/network.</strong>
            <div class="small muted mt-8">${esc(err?.message || "Unable to load external_api.js")}</div>
            <div class="flex-wrap mt-12" style="justify-content:center;">
              <a class="btn btn-gold btn-sm" href="${esc(activeJoinUrl)}" target="_blank" rel="noopener noreferrer">Open Room in New Tab</a>
            </div>
          </div>
        </div>
      `;
    }
  }

  function bindStageEvents() {
    $("stageMuteBtn")?.addEventListener("click", () => {
      if (apiInstance) {
        apiInstance.executeCommand("toggleAudio");
      } else {
        showToast("Use Open Tab if audio bridge could not embed.", true);
      }
    });
    $("stageLeaveBtn")?.addEventListener("click", leaveRoom);
    $("stageExpandBtn")?.addEventListener("click", () => {
      expanded = !expanded;
      minimized = false;
      setControlsVisible();
    });
    $("stageMinimizeBtn")?.addEventListener("click", () => {
      minimized = !minimized;
      setControlsVisible();
    });
    $("stageOpenTabBtn")?.addEventListener("click", () => {
      if (activeJoinUrl) {
        window.open(activeJoinUrl, "_blank", "noopener,noreferrer");
      }
    });
    $("stageArrivalBtn")?.addEventListener("click", () => {
      if (activeRoom) onTriggerArrival?.(activeRoom.id);
    });
    $("stageTakeoverBtn")?.addEventListener("click", () => {
      if (activeRoom) onTriggerTakeover?.(activeRoom.id);
    });
    $("stageReleaseBtn")?.addEventListener("click", () => {
      if (activeRoom) onReleaseTakeover?.(activeRoom.id);
    });
    $("stageMuteAllBtn")?.addEventListener("click", () => {
      if (activeRoom) onMuteAll?.(activeRoom.id);
    });
  }

  return {
    bindStageEvents,
    enterRoom,
    leaveRoom,
    getActiveRoomId: () => activeRoom?.id || "",
  };
}
