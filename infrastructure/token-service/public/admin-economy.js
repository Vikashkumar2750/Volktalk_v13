import { $, esc, formatTs, showToast } from "./admin-core.js";

export function createEconomyAndMonitorController({
  getBackendBaseUrl,
  getCurrentUser,
  onEnterRoom,
  onInspectRoom,
}) {
  let giftConfig = null;
  let lastLoadedUid = "";
  let monitorTimer = null;

  async function authedFetch(path, options = {}) {
    const user = getCurrentUser();
    if (!user) throw new Error("Sign in required.");
    const idToken = await user.getIdToken();
    const base = getBackendBaseUrl();
    const resp = await fetch(`${base}${path}`, {
      ...options,
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${idToken}`,
        ...(options.headers || {}),
      },
    });
    const data = await resp.json().catch(() => ({}));
    if (!resp.ok) {
      const err = new Error(data.error || `HTTP ${resp.status}`);
      err.status = resp.status;
      err.payload = data;
      throw err;
    }
    return data;
  }

  // =========================================================================
  // GIFT ECONOMY OVERRIDES
  // =========================================================================
  function renderGiftConfig(cfg, serviceAccountConfigured) {
    giftConfig = cfg;
    const badge = $("econModePill");
    if (badge) {
      badge.textContent = serviceAccountConfigured ? "Server Write Ready" : "Read-Only Preview (Add Service Account)";
      badge.className = serviceAccountConfigured ? "pill pill-success" : "pill pill-gold";
    }
    if ($("econSaveConfigBtn")) $("econSaveConfigBtn").disabled = !serviceAccountConfigured;
    if ($("econAdjustBtn")) $("econAdjustBtn").disabled = !serviceAccountConfigured;

    $("econGiftingEnabled").checked = cfg.giftingEnabled !== false;
    $("econPriceMult").value = String(cfg.globalPriceMultiplier ?? 1);
    $("econXpMult").value = String(cfg.globalXpMultiplier ?? 1);
    $("econDailyCoins").value = String(cfg.dailyRewardCoins ?? 50);
    $("econPromoBanner").value = cfg.promoBanner || "";

    const root = $("econGiftsTable");
    if (!root) return;
    const gifts = Array.isArray(cfg.gifts) ? cfg.gifts : [];
    root.innerHTML = `
      <table>
        <thead>
          <tr>
            <th>Gift</th>
            <th>Tier</th>
            <th>Coins</th>
            <th>XP Bonus</th>
            <th>Enabled</th>
          </tr>
        </thead>
        <tbody>
          ${gifts.map((g, i) => `
            <tr data-gift-idx="${i}">
              <td><strong>${esc(g.emoji || "🎁")} ${esc(g.name || g.id)}</strong><div class="mono muted">${esc(g.id)}</div></td>
              <td><span class="pill ${Number(g.coins) > 0 ? "pill-gold" : "pill-teal"}">${Number(g.coins) > 0 ? "PREMIUM" : "FREE"}</span></td>
              <td><input type="number" min="0" max="100000" data-gfield="coins" value="${Number(g.coins) || 0}" style="width:92px;padding:6px 8px;border-radius:6px;border:1px solid var(--border-strong);background:var(--bg);color:var(--text);" /></td>
              <td><input type="number" min="0" max="500" data-gfield="xpBonus" value="${Number(g.xpBonus) || 0}" style="width:76px;padding:6px 8px;border-radius:6px;border:1px solid var(--border-strong);background:var(--bg);color:var(--text);" /></td>
              <td><input type="checkbox" data-gfield="enabled" ${g.enabled !== false ? "checked" : ""} style="width:16px;height:16px;accent-color:var(--gold);" /></td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    `;
  }

  async function loadGiftEconomyConfig() {
    try {
      const data = await authedFetch("/api/admin/gift-economy?action=config", { method: "GET" });
      renderGiftConfig(data.config, Boolean(data.serviceAccountConfigured));
      const noteEl = $("econNoticeBox");
      if (noteEl) {
        if (!data.serviceAccountConfigured) {
          noteEl.className = "info-box small mb-12";
          noteEl.innerHTML = "<strong>Setup Required for Writes:</strong> Set <code>FIREBASE_SERVICE_ACCOUNT_JSON</code> on Vercel/Railway to inspect private user wallets, grant/deduct coins atomically, and save global gift catalog overrides.";
          noteEl.classList.remove("hidden");
        } else {
          noteEl.classList.add("hidden");
        }
      }
    } catch (err) {
      if ($("econGiftsTable")) {
        $("econGiftsTable").innerHTML = `<div class="error-box">${esc(err.message)}</div>`;
      }
    }
  }

  async function lookupWallet(uidOverride = "") {
    const uid = String(uidOverride || $("econWalletUid")?.value || "").trim();
    if (!uid) return showToast("Enter a user UID first.", true);
    $("econWalletUid").value = uid;
    lastLoadedUid = uid;
    const out = $("econWalletResult");
    out.innerHTML = `<div class="skeleton"></div>`;
    try {
      const data = await authedFetch(`/api/admin/gift-economy?action=wallet&userId=${encodeURIComponent(uid)}`, { method: "GET" });
      const w = data.wallet || {};
      const txs = data.transactions || [];
      out.innerHTML = `
        <div class="row-card">
          <div class="between">
            <div>
              <div class="small muted">Private Wallet · <span class="mono">${esc(uid)}</span></div>
              <div style="font-size:24px;font-weight:800;color:var(--gold);margin-top:2px;">${(Number(w.coinBalance) || 0).toLocaleString()} coins</div>
              <div class="small text-2">Lifetime spent: ${(Number(w.totalSpentCoins) || 0).toLocaleString()} coins ${w.missing ? "· (wallet not created yet)" : ""}</div>
            </div>
            <span class="pill pill-success">LIVE</span>
          </div>
          ${txs.length ? `
            <div class="table-wrap mt-8">
              <table>
                <thead><tr><th>Type</th><th>Amount</th><th>Note</th><th>When</th></tr></thead>
                <tbody>
                  ${txs.slice(0, 10).map((t) => `
                    <tr>
                      <td><span class="pill ${Number(t.amount) >= 0 ? "pill-teal" : "pill-muted"}">${esc(t.txType || "tx")}</span></td>
                      <td class="mono">${Number(t.amount) >= 0 ? "+" : ""}${Number(t.amount) || 0}</td>
                      <td class="small">${esc(t.description || "—")}</td>
                      <td class="mono muted">${esc(formatTs(t.createdAt))}</td>
                    </tr>
                  `).join("")}
                </tbody>
              </table>
            </div>
          ` : `<div class="small muted mt-8">No recent wallet transactions.</div>`}
        </div>
      `;
    } catch (err) {
      out.innerHTML = `<div class="error-box small">${esc(err.message)}</div>`;
    }
  }

  async function saveGiftEconomyConfig(e) {
    e.preventDefault();
    if (!giftConfig) return;
    const rows = Array.from(document.querySelectorAll("#econGiftsTable tbody tr"));
    const nextGifts = (giftConfig.gifts || []).map((g, i) => {
      const tr = rows[i];
      if (!tr) return g;
      const coins = Math.max(0, Math.min(100000, parseInt(tr.querySelector('[data-gfield="coins"]')?.value, 10) || 0));
      const xpBonus = Math.max(0, Math.min(500, parseInt(tr.querySelector('[data-gfield="xpBonus"]')?.value, 10) || 0));
      const enabled = Boolean(tr.querySelector('[data-gfield="enabled"]')?.checked);
      return { ...g, coins, xpBonus, tier: coins === 0 ? "FREE" : "PREMIUM", enabled };
    });

    const payload = {
      giftingEnabled: $("econGiftingEnabled").checked,
      globalPriceMultiplier: Number($("econPriceMult").value) || 1.0,
      globalXpMultiplier: Number($("econXpMult").value) || 1.0,
      dailyRewardCoins: parseInt($("econDailyCoins").value, 10) || 0,
      promoBanner: $("econPromoBanner").value.trim(),
      gifts: nextGifts,
    };

    try {
      const res = await authedFetch("/api/admin/gift-economy", {
        method: "POST",
        body: JSON.stringify({ action: "update_config", config: payload }),
      });
      renderGiftConfig(res.config, true);
      showToast("Gift economy overrides saved & audited!");
    } catch (err) {
      showToast(err.message || "Could not save gift economy overrides", true);
    }
  }

  async function submitCoinOverride(e) {
    e.preventDefault();
    const userId = ($("econWalletUid").value || "").trim();
    const mode = $("econAdjustMode").value;
    const amount = parseInt($("econAdjustAmount").value, 10);
    const reason = ($("econAdjustReason").value || "").trim();
    if (!userId) return showToast("Enter a target user UID.", true);
    if (!Number.isFinite(amount) || amount < 0) return showToast("Enter a valid coin amount.", true);
    if (reason.length < 3) return showToast("Audit reason is required (min 3 chars).", true);
    if ((mode === "deduct" || mode === "set" || amount >= 10000) && !confirm(`Confirm ${mode.toUpperCase()} ${amount} coins for ${userId}?`)) {
      return;
    }

    try {
      const res = await authedFetch("/api/admin/gift-economy", {
        method: "POST",
        body: JSON.stringify({ action: "adjust_coins", userId, mode, amount, reason }),
      });
      $("econAdjustReason").value = "";
      showToast(`Balance updated: ${res.previousBalance} → ${res.newBalance} coins.`);
      await lookupWallet(userId);
    } catch (err) {
      showToast(err.message || "Coin adjustment failed", true);
    }
  }

  // =========================================================================
  // LIVE JITSI ROOM MONITORING
  // =========================================================================
  async function refreshJitsiMonitor(cachedRooms = []) {
    const kpiEl = $("monitorStatsGrid");
    const bridgeEl = $("monitorBridgeBox");
    const listEl = $("monitorRoomsContainer");
    const statusPill = $("monitorStatusPill");
    if (!listEl) return;

    try {
      const data = await authedFetch("/api/admin/jitsi-monitor", { method: "GET" });
      if (statusPill) {
        statusPill.textContent = `${data.jwtConfigured ? "JWT" : "FFMuc"} · ${data.jitsiDomain}`;
        statusPill.className = data.jwtConfigured ? "pill pill-success" : "pill pill-gold";
      }

      const summary = data.roomSummary;
      const rooms = summary?.rooms || cachedRooms.filter((r) => r.status === "active" || r.status === "locked");
      const activeCount = summary ? summary.activeCount + summary.lockedCount : rooms.length;
      const totalListeners = summary ? summary.totalListeners : rooms.reduce((s, r) => s + (Number(r.memberCount) || 0), 0);
      const totalSpeakers = summary ? summary.totalSpeakers : rooms.reduce((s, r) => s + (Number(r.speakerCount) || 0), 0);
      const staleCount = summary ? summary.staleCount : rooms.filter((r) => (Number(r.memberCount) || 0) === 0).length;
      const pb = summary?.providerBreakdown || {
        JITSI: rooms.filter((r) => (r.voiceProvider || "JITSI") === "JITSI").length,
        LIVEKIT: rooms.filter((r) => r.voiceProvider === "LIVEKIT").length,
        AGORA: rooms.filter((r) => r.voiceProvider === "AGORA").length,
      };

      if (kpiEl) {
        kpiEl.innerHTML = `
          <div class="kpi-card"><div class="kpi-label">Live Rooms</div><div class="kpi-value">${activeCount}</div><div class="kpi-sub">Jitsi ${pb.JITSI || 0} · LiveKit ${pb.LIVEKIT || 0} · Agora ${pb.AGORA || 0}</div></div>
          <div class="kpi-card"><div class="kpi-label">Active Listeners</div><div class="kpi-value">${totalListeners}</div><div class="kpi-sub">${totalSpeakers} seated speakers</div></div>
          <div class="kpi-card"><div class="kpi-label">Empty / Stale Rooms</div><div class="kpi-value">${staleCount}</div><div class="kpi-sub">0 members currently present</div></div>
          <div class="kpi-card"><div class="kpi-label">CoTURN NAT Relay</div><div class="kpi-value">${data.turnConfigured ? "ON" : "OFF"}</div><div class="kpi-sub">Jio / Airtel traversal</div></div>
        `;
      }

      if (bridgeEl) {
        const bs = data.bridgeStats || {};
        if (!bs.configured) {
          bridgeEl.innerHTML = `<div class="info-box small"><strong>Videobridge Stats Optional:</strong> Set <code>JITSI_COLIBRI_STATS_URL</code> (e.g. <code>https://meet.voktalk.com/colibri/stats</code>) to display live CPU, conference, participant, and bitrate telemetry.</div>`;
        } else if (!bs.reachable) {
          bridgeEl.innerHTML = `<div class="error-box small">Configured Colibri stats endpoint is currently unreachable.</div>`;
        } else {
          const d = bs.data || {};
          bridgeEl.innerHTML = `
            <div class="row-card">
              <div class="between">
                <strong>Live Jitsi Videobridge (Colibri)</strong>
                <span class="pill pill-success">ONLINE</span>
              </div>
              <div class="mono text-2">Conferences: ${d.conferences} · Participants: ${d.participants} · CPU: ${(d.cpuUsage * 100).toFixed(1)}% · In: ${Math.round(d.bitRateDownload)} kbps · Out: ${Math.round(d.bitRateUpload)} kbps</div>
            </div>
          `;
        }
      }

      if (!rooms.length) {
        listEl.innerHTML = `<div class="empty-box">No active or locked rooms to monitor right now.</div>`;
        return;
      }

      listEl.innerHTML = rooms.map((r) => `
        <div class="row-card">
          <div class="row-top">
            <div>
              <div class="flex-wrap" style="gap:6px;margin-bottom:4px;">
                <span class="pill ${r.status === "locked" ? "pill-gold" : "pill-success"}">${esc((r.status || "active").toUpperCase())}</span>
                <span class="pill pill-blue">${esc((r.voiceProvider || "JITSI").toUpperCase())}</span>
                ${r.bigBossTakeoverActive ? `<span class="pill pill-danger">TAKEOVER</span>` : ""}
                <span class="mono muted">${esc(r.conferenceName || `vdaa-room-${String(r.roomCode || r.id).toLowerCase()}`)}</span>
              </div>
              <strong>${esc(r.title)}</strong>
              <div class="small text-2">Host: ${esc(r.ownerUsername)} · ${Number(r.memberCount) || 0} listeners · ${Number(r.speakerCount) || 0} speakers</div>
            </div>
            <div class="row-actions">
              <button class="btn btn-teal btn-sm" data-mon-stealth="${esc(r.id)}">Stealth Monitor</button>
              <button class="btn btn-gold btn-sm" data-mon-enter="${esc(r.id)}">Enter Live</button>
              <button class="btn btn-sm" data-mon-inspect="${esc(r.id)}">Manage</button>
            </div>
          </div>
        </div>
      `).join("");

      listEl.querySelectorAll("button[data-mon-stealth]").forEach((b) => {
        b.addEventListener("click", () => {
          const room = rooms.find((x) => x.id === b.dataset.monStealth);
          if (room) onEnterRoom(room, true);
        });
      });
      listEl.querySelectorAll("button[data-mon-enter]").forEach((b) => {
        b.addEventListener("click", () => {
          const room = rooms.find((x) => x.id === b.dataset.monEnter);
          if (room) onEnterRoom(room, false);
        });
      });
      listEl.querySelectorAll("button[data-mon-inspect]").forEach((b) => {
        b.addEventListener("click", () => onInspectRoom(b.dataset.monInspect));
      });
    } catch (err) {
      listEl.innerHTML = `<div class="error-box small">Monitor refresh failed: ${esc(err.message)}</div>`;
    }
  }

  function setAutoRefresh(enabled, getCachedRooms) {
    if (monitorTimer) {
      clearInterval(monitorTimer);
      monitorTimer = null;
    }
    if (enabled) {
      monitorTimer = setInterval(() => {
        if (!$("tab-monitor")?.classList.contains("hidden")) {
          refreshJitsiMonitor(getCachedRooms());
        }
      }, 30_000);
    }
  }

  function stopTimers() {
    if (monitorTimer) {
      clearInterval(monitorTimer);
      monitorTimer = null;
    }
  }

  function bindEvents(getCachedRooms) {
    $("econRefreshBtn")?.addEventListener("click", loadGiftEconomyConfig);
    $("econWalletLookupBtn")?.addEventListener("click", () => lookupWallet());
    $("econConfigForm")?.addEventListener("submit", saveGiftEconomyConfig);
    $("econAdjustForm")?.addEventListener("submit", submitCoinOverride);
    $("monitorRefreshBtn")?.addEventListener("click", () => refreshJitsiMonitor(getCachedRooms()));
    $("monitorAutoChk")?.addEventListener("change", (e) => setAutoRefresh(e.target.checked, getCachedRooms));
  }

  return {
    bindEvents,
    loadGiftEconomyConfig,
    lookupWallet,
    refreshJitsiMonitor,
    stopTimers,
    getLastLoadedUid: () => lastLoadedUid,
  };
}
