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
const IFRAME_BLOCKED_HOSTS = new Set(["meet.ffmuc.net", "meet.jit.si", "8x8.vc"]);
const loadedExternalScripts = new Map();

function buildJitsiHash(displayName) {
  const entries = [
    ["config.startAudioOnly", "true"],
    ["config.startWithAudioMuted", "true"],
    ["config.startWithVideoMuted", "true"],
    ["config.prejoinPageEnabled", "false"],
    ["config.disableDeepLinking", "true"],
    ["config.enableWelcomePage", "false"],
    ["config.enableClosePage", "false"],
    ["interfaceConfig.MOBILE_APP_PROMO", "false"],
    ["interfaceConfig.SHOW_JITSI_WATERMARK", "false"],
    ["userInfo.displayName", JSON.stringify(String(displayName || "BIG BOSS"))],
  ];
  return entries.map(([k, v]) => `${k}=${encodeURIComponent(v)}`).join("&");
}

function loadJitsiExternalApi(serverUrl, timeoutMs = 10000) {
  const origin = new URL(serverUrl).origin;
  if (loadedExternalScripts.has(origin)) {
    return loadedExternalScripts.get(origin);
  }
  const promise = new Promise((resolve, reject) => {
    const script = document.createElement("script");
    let settled = false;
    const timer = setTimeout(() => {
      if (settled) return;
      settled = true;
      script.remove();
      loadedExternalScripts.delete(origin);
      reject(new Error(`Timed out loading ${origin}/external_api.js`));
    }, timeoutMs);

    script.src = `${origin}/external_api.js`;
    script.async = true;
    script.onload = () => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      if (window.JitsiMeetExternalAPI) {
        resolve(window.JitsiMeetExternalAPI);
      } else {
        loadedExternalScripts.delete(origin);
        reject(new Error("JitsiMeetExternalAPI unavailable after script load."));
      }
    };
    script.onerror = () => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      script.remove();
      loadedExternalScripts.delete(origin);
      reject(new Error(`Could not load ${origin}/external_api.js`));
    };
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
  onStageChange,
}) {
  let apiInstance = null;
  let popupWindow = null;
  let activeRoom = null;
  let isMuted = true;
  let activeJoinUrl = "";
  let activeConferenceName = "";
  let activeServerUrl = DEFAULT_COMMUNITY_JITSI;
  let activeJwtToken = "";
  let activeDisplayName = "BIG BOSS";
  let activeStealth = false;
  let activeServerModeLabel = "FFMuc Community";
  let activeApiWarning = "";
  let enteredAtMs = 0;
  let expanded = false;
  let minimized = false;

  function notifyStageChange() {
    try { onStageChange?.(activeRoom?.id || ""); } catch (_) {}
  }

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

  function openRoomPopup() {
    if (!activeJoinUrl) return false;
    const winName = `voktalk_room_${activeConferenceName || "stage"}`.replace(/[^a-zA-Z0-9_]/g, "_");
    const popup = window.open(
      activeJoinUrl,
      winName,
      "popup=yes,width=480,height=720,resizable=yes,scrollbars=yes"
    );
    if (popup) {
      popupWindow = popup;
      try { popup.focus(); } catch (_) {}
      return true;
    }
    showToast("Browser blocked the popup window — click Open in New Tab.", true);
    return false;
  }

  function copyJoinUrl() {
    if (!activeJoinUrl) return;
    if (navigator.clipboard?.writeText) {
      navigator.clipboard.writeText(activeJoinUrl)
        .then(() => showToast("Room join link copied."))
        .catch(() => showToast("Could not copy automatically — use Open Tab.", true));
    } else {
      showToast("Copy unavailable in this browser context.", true);
    }
  }

  function renderExternalPanel(reasonTitle, reasonDetail = "", showTryEmbed = false) {
    const mount = $("stageEmbedMount");
    if (!mount) return;
    mount.innerHTML = `
      <div class="stage-placeholder" style="place-items:center;padding:14px;">
        <div style="max-width:360px;">
          <strong style="display:block;margin-bottom:6px;color:var(--text);">${esc(reasonTitle)}</strong>
          <div class="small muted">${esc(reasonDetail)}</div>
          ${activeApiWarning ? `<div class="small mt-8" style="color:var(--gold);">${esc(activeApiWarning)}</div>` : ""}
          <div class="mono small mt-8" style="color:var(--teal);word-break:break-all;">${esc(activeConferenceName)}</div>
          <div class="flex-wrap mt-12" style="justify-content:center;gap:6px;">
            <button id="stageInlinePopupBtn" class="btn btn-gold btn-sm" type="button">Join Audio Popup</button>
            <a class="btn btn-teal btn-sm" href="${esc(activeJoinUrl)}" target="_blank" rel="noopener noreferrer">Open in New Tab</a>
            <button id="stageInlineCopyBtn" class="btn btn-sm" type="button">Copy Link</button>
            ${showTryEmbed ? `<button id="stageInlineRetryEmbedBtn" class="btn btn-ghost btn-sm" type="button">Try Embed</button>` : ""}
          </div>
        </div>
      </div>
    `;
    $("stageInlinePopupBtn")?.addEventListener("click", openRoomPopup);
    $("stageInlineCopyBtn")?.addEventListener("click", copyJoinUrl);
    $("stageInlineRetryEmbedBtn")?.addEventListener("click", () => {
      mountJitsiIframe();
    });
  }

  async function mountJitsiIframe() {
    const mount = $("stageEmbedMount");
    if (!mount || !activeRoom) return;
    const safeDomain = new URL(activeServerUrl).host;
    mount.innerHTML = `<div class="stage-placeholder">Loading live audio bridge from ${esc(safeDomain)}…</div>`;
    try {
      const ExternalAPI = await loadJitsiExternalApi(activeServerUrl);
      if (!activeRoom) return;
      mount.innerHTML = "";
      enteredAtMs = Date.now();
      apiInstance = new ExternalAPI(safeDomain, {
        roomName: activeConferenceName,
        parentNode: mount,
        width: "100%",
        height: "100%",
        ...(activeJwtToken ? { jwt: activeJwtToken } : {}),
        userInfo: { displayName: activeDisplayName },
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

      const iframeEl = mount.querySelector("iframe");
      if (iframeEl) {
        iframeEl.setAttribute(
          "allow",
          "microphone; camera; autoplay; display-capture; clipboard-write; speaker-selection; fullscreen"
        );
      }

      apiInstance.addListener("audioMuteStatusChanged", (evt) => {
        isMuted = Boolean(evt?.muted);
        setControlsVisible();
      });
      apiInstance.addListener("readyToClose", () => {
        const elapsedMs = Date.now() - enteredAtMs;
        if (elapsedMs < 4000) {
          if (apiInstance) {
            try { apiInstance.dispose(); } catch (_) {}
            apiInstance = null;
          }
          renderExternalPanel(
            "Embedded audio frame closed immediately.",
            `${safeDomain} rejected or closed the in-page iframe. Use the Audio Popup window below to join the live room right away.`,
            true
          );
          showToast(`${safeDomain} blocked in-page embed — use Join Audio Popup.`, true);
          return;
        }
        leaveRoom();
      });
      showToast(`Joined ${activeRoom.title || activeConferenceName} (${activeStealth ? "Stealth, muted" : "Muted until you unmute"}).`);
    } catch (err) {
      renderExternalPanel(
        "In-page Jitsi embed unavailable.",
        err?.message || `Unable to embed ${safeDomain}. Open the live room in a Popup window or new tab.`,
        true
      );
      showToast(`Could not embed ${safeDomain} — use Join Audio Popup.`, true);
    }
  }

  function leaveRoom({ closePopup = true } = {}) {
    if (apiInstance) {
      try { apiInstance.dispose(); } catch (_) {}
      apiInstance = null;
    }
    if (closePopup && popupWindow && !popupWindow.closed) {
      try { popupWindow.close(); } catch (_) {}
    }
    popupWindow = null;
    const mount = $("stageEmbedMount");
    if (mount) mount.innerHTML = "";
    activeRoom = null;
    activeJoinUrl = "";
    activeConferenceName = "";
    activeJwtToken = "";
    activeApiWarning = "";
    $("roomStage").classList.add("hidden");
    notifyStageChange();
    showToast("Left live audio room stage.");
  }

  async function enterRoom(room, { stealth = false, fireArrival = true } = {}) {
    if (!room) return;
    if (apiInstance) {
      try { apiInstance.dispose(); } catch (_) {}
      apiInstance = null;
    }

    activeRoom = room;
    activeStealth = Boolean(stealth);
    activeApiWarning = "";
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
    notifyStageChange();

    const roomCodeSlug = String(room.roomCode || room.id || "room")
      .trim()
      .toLowerCase()
      .replace(/[^a-z0-9_-]/g, "");
    let conferenceName = `vdaa-room-${roomCodeSlug || "lobby"}`;
    const displayName = stealth ? "Voktalk_Monitor" : "BIG BOSS";

    let serverUrl = DEFAULT_COMMUNITY_JITSI;
    let jwtToken = "";
    let serverMode = "community_fallback";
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
          if (validServer) serverUrl = validServer.replace(/\/+$/, "");
          if (data.conferenceName) conferenceName = String(data.conferenceName).trim().replace(/^\/+/, "");
          if (data.serverMode) serverMode = String(data.serverMode);
          if (data.token) {
            jwtToken = String(data.token);
            serverModeLabel = `JWT · ${new URL(serverUrl).hostname}`;
          } else {
            serverModeLabel = serverMode === "community_fallback" ? "FFMuc Community" : new URL(serverUrl).hostname;
          }
          arrivalAlreadyTriggered = Boolean(data.arrivalTriggered);
        } else {
          activeApiWarning = `Token API returned HTTP ${entryResp.status}; using direct room URL.`;
        }
      } catch (_) {
        activeApiWarning = "Token API unreachable; using direct community room URL.";
      }
    }

    if (!stealth && fireArrival && !arrivalAlreadyTriggered && typeof onTriggerArrival === "function") {
      try { await onTriggerArrival(room.id); } catch (_) {}
    }

    const cleanServerBase = String(serverUrl || DEFAULT_COMMUNITY_JITSI).trim().replace(/\/+$/, "");
    const cleanConference = String(conferenceName || "vdaa-room-lobby").trim().replace(/^\/+/, "");
    activeConferenceName = cleanConference;
    activeServerUrl = cleanServerBase;
    activeJwtToken = jwtToken;
    activeDisplayName = displayName;
    activeServerModeLabel = serverModeLabel;
    activeJoinUrl = `${cleanServerBase}/${encodeURIComponent(cleanConference)}${jwtToken ? `?jwt=${encodeURIComponent(jwtToken)}` : ""}#${buildJitsiHash(displayName)}`;

    const host = new URL(cleanServerBase).hostname.toLowerCase();
    const isIframeBlockedHost = IFRAME_BLOCKED_HOSTS.has(host) || serverMode === "community_fallback";

    $("stageServerPill").textContent = activeServerModeLabel;
    $("stageServerPill").className = jwtToken ? "pill pill-success" : "pill pill-gold";

    // Public community Jitsi servers (meet.ffmuc.net / meet.jit.si) send X-Frame-Options: SAMEORIGIN
    // which blocks cross-origin iframe embeds inside *.vercel.app. Open a clean Audio Popup instead
    // while keeping BIG BOSS live controls docked right here.
    if (isIframeBlockedHost) {
      renderExternalPanel(
        "Direct Audio Window Required",
        `${host} blocks in-page iframes (X-Frame-Options: SAMEORIGIN). Click "Join Audio Popup" to enter the exact live room right beside these controls. Deploy your Oracle self-hosted Jitsi server for embedded audio.`,
        true
      );
      showToast(`Room ready on ${host} — click Join Audio Popup to enter live.`);
      return;
    }

    await mountJitsiIframe();
  }

  function bindStageEvents() {
    $("stageMuteBtn")?.addEventListener("click", () => {
      if (apiInstance) {
        apiInstance.executeCommand("toggleAudio");
      } else if (popupWindow && !popupWindow.closed) {
        popupWindow.focus();
        showToast("Toggle your microphone inside the live Audio Popup window.");
      } else {
        showToast("Click Join Audio Popup to connect your mic.", true);
      }
    });
    $("stageLeaveBtn")?.addEventListener("click", () => leaveRoom({ closePopup: true }));
    $("stageExpandBtn")?.addEventListener("click", () => {
      expanded = !expanded;
      minimized = false;
      setControlsVisible();
    });
    $("stageMinimizeBtn")?.addEventListener("click", () => {
      minimized = !minimized;
      setControlsVisible();
    });
    $("stagePopupBtn")?.addEventListener("click", openRoomPopup);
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
    openRoomPopup,
    getActiveRoomId: () => activeRoom?.id || "",
  };
}
