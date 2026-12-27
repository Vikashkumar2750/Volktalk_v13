import {
  $,
  esc,
  formatTs,
  openDrawer,
  closeDrawer,
  showToast,
  slugifyId,
} from "./admin-core.js";

const TARGETS = [
  { key: "vocab", label: "English Vocabulary", col: "learn_vocab_words", target: 1000 },
  { key: "grammar", label: "Grammar Lessons", col: "learn_grammar_lessons", target: 24 },
  { key: "intellectual", label: "Intellectual Topics", col: "learn_intellectual_topics", target: 24 },
  { key: "sanatan", label: "Sanatan Wisdom", col: "learn_sanatan_lessons", target: 24 },
  { key: "q_vocab", label: "Vocab Test Questions", col: "learn_questions", qCat: "vocab", target: 1000 },
  { key: "q_grammar", label: "Grammar Questions", col: "learn_questions", qCat: "grammar", target: 700 },
  { key: "q_gk", label: "GK Questions", col: "learn_questions", qCat: "gk", target: 360 },
  { key: "q_sanatan", label: "Sanatan Questions", col: "learn_questions", qCat: "sanatan", target: 360 },
  { key: "q_synonyms", label: "Synonyms Questions", col: "learn_questions", qCat: "synonyms", target: 350 },
  { key: "q_antonyms", label: "Antonyms Questions", col: "learn_questions", qCat: "antonyms", target: 350 },
];

const COLLECTIONS = {
  vocab: { name: "learn_vocab_words", label: "Vocabulary Words", idPrefix: "w" },
  grammar: { name: "learn_grammar_lessons", label: "Grammar Lessons", idPrefix: "g" },
  intellectual: { name: "learn_intellectual_topics", label: "Intellectual Topics", idPrefix: "i" },
  sanatan: { name: "learn_sanatan_lessons", label: "Sanatan Wisdom", idPrefix: "s" },
  questions: { name: "learn_questions", label: "Test Questions", idPrefix: "q" },
};

const VALID_LEVELS = new Set(["beginner", "intermediate", "advanced"]);
const VALID_STATUSES = new Set(["draft", "approved", "scheduled", "archived"]);

function splitPipeList(raw) {
  return String(raw || "")
    .split("|")
    .map((s) => s.trim())
    .filter(Boolean);
}

function splitLines(raw) {
  return String(raw || "")
    .split(/\r?\n/)
    .map((s) => s.trim())
    .filter(Boolean);
}

function parseCsvRows(text) {
  const rows = [];
  let row = [];
  let cell = "";
  let inQuotes = false;
  for (let i = 0; i < text.length; i += 1) {
    const ch = text[i];
    const next = text[i + 1];
    if (inQuotes) {
      if (ch === '"' && next === '"') {
        cell += '"';
        i += 1;
      } else if (ch === '"') {
        inQuotes = false;
      } else {
        cell += ch;
      }
    } else if (ch === '"') {
      inQuotes = true;
    } else if (ch === ",") {
      row.push(cell.trim());
      cell = "";
    } else if (ch === "\n" || ch === "\r") {
      if (ch === "\r" && next === "\n") i += 1;
      row.push(cell.trim());
      if (row.some((c) => c.length > 0)) rows.push(row);
      row = [];
      cell = "";
    } else {
      cell += ch;
    }
  }
  row.push(cell.trim());
  if (row.some((c) => c.length > 0)) rows.push(row);
  if (rows.length < 2) return [];
  const headers = rows[0].map((h) => h.trim().toLowerCase());
  return rows.slice(1).map((cols) => {
    const obj = {};
    headers.forEach((h, idx) => { obj[h] = cols[idx] ?? ""; });
    return obj;
  });
}

function titleOf(entityKey, item) {
  if (entityKey === "vocab") return item.word || item.id;
  if (entityKey === "grammar") return item.topic || item.id;
  if (entityKey === "questions") return (item.prompt || item.id).slice(0, 90);
  return item.title || item.id;
}

function subtitleOf(entityKey, item) {
  if (entityKey === "vocab") return `${item.englishMeaning || ""} ${item.hindiMeaning ? `· ${item.hindiMeaning}` : ""}`.trim();
  if (entityKey === "grammar") return `Ch.${item.chapterOrder || 1} · ${item.englishExplanation || ""}`.slice(0, 120);
  if (entityKey === "intellectual") return `${item.topicCategory || "GK"} · ${item.explanation || ""}`.slice(0, 120);
  if (entityKey === "sanatan") return `${item.sourceScripture || ""} ${item.reference || ""}`.trim();
  return `${(item.category || "vocab").toUpperCase()} · ${item.questionType || "mcq"}`;
}

export function createLearnCmsController({ fs, getDb, getUser, writeAuditLog }) {
  let loaded = false;
  let activeEntity = "vocab";
  let visibleLimit = 120;
  let cache = {
    vocab: [],
    grammar: [],
    intellectual: [],
    sanatan: [],
    questions: [],
    versions: [],
  };
  let pendingBulk = null;
  let seeding = false;

  const SEED_MANIFEST = [
    { file: "vocab.json", col: "learn_vocab_words", label: "Vocabulary" },
    { file: "grammar.json", col: "learn_grammar_lessons", label: "Grammar" },
    { file: "intellectual.json", col: "learn_intellectual_topics", label: "Intellectual" },
    { file: "sanatan.json", col: "learn_sanatan_lessons", label: "Sanatan" },
    { file: "questions.json", col: "learn_questions", label: "Questions" },
    { file: "sources.json", col: "learn_sources", label: "Sources", isSource: true },
  ];

  async function writeVersionSnapshot(entityKey, entityId, versionNumber, summary, snapshotObj) {
    const user = getUser();
    if (!user) return;
    const vid = `${entityKey}_${entityId}_v${versionNumber}_${Date.now()}`.slice(0, 120);
    await fs.setDoc(fs.doc(getDb(), "learn_content_versions", vid), {
      id: vid,
      entityType: entityKey,
      entityId,
      versionNumber,
      summary: String(summary || "Updated from Web Super Admin").slice(0, 200),
      snapshotJson: JSON.stringify(snapshotObj).slice(0, 20000),
      editedByEmail: (user.email || "").trim().toLowerCase(),
      createdAt: fs.serverTimestamp(),
    });
  }

  async function refreshAll() {
    const db = getDb();
    if (!db) return;
    if ($("learnTargetsGrid")) {
      $("learnTargetsGrid").innerHTML = `<div class="skeleton"></div><div class="skeleton"></div>`;
    }
    try {
      const [vocabSnap, gramSnap, intSnap, sanSnap, qSnap, verSnap] = await Promise.all([
        fs.getDocs(fs.query(fs.collection(db, "learn_vocab_words"), fs.limit(2500))),
        fs.getDocs(fs.query(fs.collection(db, "learn_grammar_lessons"), fs.limit(1000))),
        fs.getDocs(fs.query(fs.collection(db, "learn_intellectual_topics"), fs.limit(1000))),
        fs.getDocs(fs.query(fs.collection(db, "learn_sanatan_lessons"), fs.limit(1000))),
        fs.getDocs(fs.query(fs.collection(db, "learn_questions"), fs.limit(6000))),
        fs.getDocs(fs.query(fs.collection(db, "learn_content_versions"), fs.orderBy("createdAt", "desc"), fs.limit(40))),
      ]);
      cache.vocab = vocabSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      cache.grammar = gramSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      cache.intellectual = intSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      cache.sanatan = sanSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      cache.questions = qSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      cache.versions = verSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      loaded = true;
      renderTargets();
      renderList();
      renderVersions();
      const totalApproved =
        cache.vocab.filter((x) => x.status === "approved").length +
        cache.grammar.filter((x) => x.status === "approved").length +
        cache.intellectual.filter((x) => x.status === "approved").length +
        cache.sanatan.filter((x) => x.status === "approved").length +
        cache.questions.filter((x) => x.status === "approved").length;
      if ($("navLearnCount")) $("navLearnCount").textContent = String(totalApproved);
    } catch (err) {
      if ($("learnItemsContainer")) {
        $("learnItemsContainer").innerHTML = `<div class="error-box">Could not load Learn CMS: ${esc(err.message)}</div>`;
      }
      showToast(err.message || "Failed to load Learn CMS", true);
    }
  }

  function renderTargets() {
    const root = $("learnTargetsGrid");
    if (!root) return;
    root.innerHTML = TARGETS.map((t) => {
      let approved = 0;
      let total = 0;
      if (t.qCat) {
        const subset = cache.questions.filter((q) => (q.category || "").toLowerCase() === t.qCat);
        total = subset.length;
        approved = subset.filter((q) => q.status === "approved").length;
      } else {
        const arr = cache[t.key] || [];
        total = arr.length;
        approved = arr.filter((x) => x.status === "approved").length;
      }
      const pct = Math.min(100, Math.round((approved / t.target) * 1000) / 10);
      const isLow = approved < Math.ceil(t.target * 0.25);
      const color = pct >= 80 ? "var(--success)" : pct >= 25 ? "var(--teal)" : "var(--gold)";
      return `
        <div class="row-card" style="padding:12px;">
          <div class="between" style="gap:6px;">
            <strong class="small">${esc(t.label)}</strong>
            <span class="pill ${isLow ? "pill-gold" : "pill-success"}">${approved} / ${t.target.toLocaleString()}</span>
          </div>
          <div class="progress-track">
            <div class="progress-fill" style="width:${Math.max(approved > 0 ? 2 : 0, pct)}%;background:${color};"></div>
          </div>
          <div class="small muted">${total} total docs · ${pct}% of target ${isLow ? "· Shortage alert" : ""}</div>
        </div>
      `;
    }).join("");
  }

  function renderList() {
    const root = $("learnItemsContainer");
    if (!root) return;
    const q = ($("learnSearchInput")?.value || "").trim().toLowerCase();
    const levelFilter = $("learnLevelFilter")?.value || "all";
    const statusFilter = $("learnStatusFilter")?.value || "all";
    const qCatFilter = $("learnQCatFilter")?.value || "all";
    const qCatSelect = $("learnQCatFilter");
    if (qCatSelect) qCatSelect.classList.toggle("hidden", activeEntity !== "questions");

    const list = (cache[activeEntity] || []).filter((item) => {
      if (activeEntity === "questions" && qCatFilter !== "all" && (item.category || "").toLowerCase() !== qCatFilter) return false;
      if (levelFilter !== "all" && item.level !== levelFilter) return false;
      if (statusFilter !== "all" && item.status !== statusFilter) return false;
      if (!q) return true;
      return JSON.stringify(item).toLowerCase().includes(q);
    });

    const visible = list.slice(0, visibleLimit);
    const remaining = Math.max(0, list.length - visible.length);

    if ($("learnCountPill")) {
      $("learnCountPill").textContent = remaining > 0
        ? `${visible.length} of ${list.length} shown`
        : `${list.length} shown`;
    }

    if (!list.length) {
      root.innerHTML = `<div class="empty-box">No ${esc(COLLECTIONS[activeEntity].label)} match the current filter. Click "Seed Master Pack (4,204)", add an entry, or use Bulk CSV/JSON Upload.</div>`;
      return;
    }

    root.innerHTML = `
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Content</th>
              <th>Level</th>
              <th>Status</th>
              <th>Publish / Ver</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            ${visible.map((item) => `
              <tr>
                <td>
                  <strong>${esc(titleOf(activeEntity, item))}</strong>
                  <div class="small muted">${esc(subtitleOf(activeEntity, item))}</div>
                </td>
                <td><span class="pill pill-blue">${esc((item.level || "beginner").toUpperCase())}</span></td>
                <td><span class="pill ${item.status === "approved" ? "pill-success" : item.status === "scheduled" ? "pill-teal" : item.status === "archived" ? "pill-muted" : "pill-gold"}">${esc((item.status || "draft").toUpperCase())}</span></td>
                <td class="mono muted">${esc(item.publishDate || "—")}<br/>v${item.version || 1}</td>
                <td>
                  <div class="row-actions">
                    <button class="btn btn-sm" data-learn-edit="${esc(item.id)}">Edit</button>
                    ${item.status !== "approved"
                      ? `<button class="btn btn-teal btn-sm" data-learn-status="approved" data-id="${esc(item.id)}">Approve</button>`
                      : `<button class="btn btn-sm" data-learn-status="archived" data-id="${esc(item.id)}">Archive</button>`}
                    <button class="btn btn-danger btn-sm" data-learn-del="${esc(item.id)}">Delete</button>
                  </div>
                </td>
              </tr>
            `).join("")}
          </tbody>
        </table>
      </div>
      ${remaining > 0 ? `<div class="flex-wrap mt-12" style="justify-content:center;"><button id="learnShowMoreBtn" class="btn btn-sm" type="button">Show More (${remaining} remaining)</button></div>` : ""}
    `;

    $("learnShowMoreBtn")?.addEventListener("click", () => {
      visibleLimit += 120;
      renderList();
    });

    root.querySelectorAll("button[data-learn-edit]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const item = (cache[activeEntity] || []).find((x) => x.id === btn.dataset.learnEdit);
        if (item) openEditorDrawer(activeEntity, item);
      });
    });

    root.querySelectorAll("button[data-learn-status]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const id = btn.dataset.id;
        const nextStatus = btn.dataset.learnStatus;
        const item = (cache[activeEntity] || []).find((x) => x.id === id);
        if (!item) return;
        try {
          const nextVer = (Number(item.version) || 1) + 1;
          const updated = { ...item, status: nextStatus, version: nextVer, updatedAt: fs.serverTimestamp() };
          await fs.setDoc(fs.doc(getDb(), COLLECTIONS[activeEntity].name, id), updated);
          await writeVersionSnapshot(activeEntity, id, nextVer, `Status -> ${nextStatus}`, { ...item, status: nextStatus, version: nextVer });
          await writeAuditLog(`learn_${nextStatus}`, "", id, `${activeEntity} -> ${nextStatus}`);
          showToast(`Marked ${id} as ${nextStatus}.`);
          refreshAll();
        } catch (err) {
          showToast(err.message || "Status update failed", true);
        }
      });
    });

    root.querySelectorAll("button[data-learn-del]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const id = btn.dataset.learnDel;
        if (!confirm(`Delete "${id}" permanently from ${COLLECTIONS[activeEntity].name}?`)) return;
        try {
          await fs.deleteDoc(fs.doc(getDb(), COLLECTIONS[activeEntity].name, id));
          await writeAuditLog("learn_delete", "", id, `Deleted from ${COLLECTIONS[activeEntity].name}`);
          showToast(`Deleted ${id}.`);
          refreshAll();
        } catch (err) {
          showToast(err.message || "Delete failed", true);
        }
      });
    });
  }

  function renderVersions() {
    const root = $("learnVersionsContainer");
    if (!root) return;
    if (!cache.versions.length) {
      root.innerHTML = `<div class="empty-box">No content version snapshots recorded yet.</div>`;
      return;
    }
    root.innerHTML = `
      <div class="table-wrap">
        <table>
          <thead>
            <tr><th>Entity</th><th>Summary</th><th>Editor</th><th>When</th></tr>
          </thead>
          <tbody>
            ${cache.versions.map((v) => `
              <tr>
                <td><span class="pill pill-blue">${esc(v.entityType)}</span> <span class="mono">${esc(v.entityId)}</span> <span class="muted">v${v.versionNumber || 1}</span></td>
                <td>${esc(v.summary || "—")}</td>
                <td class="mono muted">${esc(v.editedByEmail || "—")}</td>
                <td class="mono muted">${esc(formatTs(v.createdAt))}</td>
              </tr>
            `).join("")}
          </tbody>
        </table>
      </div>
    `;
  }

  function buildEditorFields(entityKey, item) {
    const isNew = !item;
    const d = item || {
      id: "",
      level: "beginner",
      status: "approved",
      publishDate: new Date().toISOString().slice(0, 10),
      version: 1,
    };

    const common = `
      <div class="form-grid">
        <div class="field">
          <label for="lfId">Document ID (auto-generated if blank)</label>
          <input id="lfId" value="${esc(d.id)}" ${isNew ? "" : "readonly"} placeholder="auto_slug_id" />
        </div>
        <div class="field">
          <label for="lfLevel">Level</label>
          <select id="lfLevel">
            <option value="beginner" ${d.level === "beginner" ? "selected" : ""}>Beginner</option>
            <option value="intermediate" ${d.level === "intermediate" ? "selected" : ""}>Intermediate</option>
            <option value="advanced" ${d.level === "advanced" ? "selected" : ""}>Advanced</option>
          </select>
        </div>
        <div class="field">
          <label for="lfStatus">Status</label>
          <select id="lfStatus">
            <option value="approved" ${d.status === "approved" ? "selected" : ""}>Approved</option>
            <option value="draft" ${d.status === "draft" ? "selected" : ""}>Draft</option>
            <option value="scheduled" ${d.status === "scheduled" ? "selected" : ""}>Scheduled</option>
            <option value="archived" ${d.status === "archived" ? "selected" : ""}>Archived</option>
          </select>
        </div>
        <div class="field">
          <label for="lfPublishDate">Publish Date (YYYY-MM-DD)</label>
          <input id="lfPublishDate" type="date" value="${esc((d.publishDate || "").slice(0, 10))}" />
        </div>
      </div>
    `;

    if (entityKey === "vocab") {
      return `
        ${common}
        <div class="form-grid">
          <div class="field"><label for="lfWord">Word *</label><input id="lfWord" required value="${esc(d.word)}" /></div>
          <div class="field"><label for="lfPron">Pronunciation</label><input id="lfPron" value="${esc(d.pronunciation)}" placeholder="/əˈpriːʃieɪt/" /></div>
          <div class="field"><label for="lfPos">Part of Speech</label><input id="lfPos" value="${esc(d.partOfSpeech || "verb")}" /></div>
        </div>
        <div class="form-grid">
          <div class="field"><label for="lfEn">English Meaning *</label><input id="lfEn" required value="${esc(d.englishMeaning)}" /></div>
          <div class="field"><label for="lfHi">Hindi Meaning *</label><input id="lfHi" required value="${esc(d.hindiMeaning)}" /></div>
        </div>
        <div class="field"><label for="lfExamples">Examples (one per line)</label><textarea id="lfExamples">${esc((d.examples || []).join("\n"))}</textarea></div>
        <div class="form-grid">
          <div class="field"><label for="lfSyn">Synonyms (pipe | separated)</label><input id="lfSyn" value="${esc((d.synonyms || []).join(" | "))}" /></div>
          <div class="field"><label for="lfAnt">Antonyms (pipe | separated)</label><input id="lfAnt" value="${esc((d.antonyms || []).join(" | "))}" /></div>
        </div>
        <div class="field"><label for="lfMistake">Common Mistake</label><input id="lfMistake" value="${esc(d.commonMistake)}" /></div>
        <div class="field"><label for="lfPq">Practice MCQ Prompt</label><input id="lfPq" value="${esc(d.practiceQuestion)}" /></div>
        <div class="form-grid">
          <div class="field"><label for="lfPo">Options (pipe | separated, 4 items)</label><input id="lfPo" value="${esc((d.practiceOptions || []).join(" | "))}" /></div>
          <div class="field"><label for="lfPc">Correct Index (0-3)</label><input id="lfPc" type="number" min="0" max="3" value="${esc(d.correctOptionIndex ?? 0)}" /></div>
        </div>
        <div class="field"><label for="lfPe">Practice Explanation</label><input id="lfPe" value="${esc(d.practiceExplanation)}" /></div>
      `;
    }

    if (entityKey === "grammar") {
      return `
        ${common}
        <div class="form-grid">
          <div class="field"><label for="lfTopic">Topic *</label><input id="lfTopic" required value="${esc(d.topic)}" /></div>
          <div class="field"><label for="lfOrder">Chapter Order</label><input id="lfOrder" type="number" min="1" value="${esc(d.chapterOrder || 1)}" /></div>
        </div>
        <div class="field"><label for="lfEn">English Explanation *</label><textarea id="lfEn" required>${esc(d.englishExplanation)}</textarea></div>
        <div class="field"><label for="lfHi">Hindi Explanation</label><textarea id="lfHi">${esc(d.hindiExplanation)}</textarea></div>
        <div class="field"><label for="lfRules">Rules (one per line)</label><textarea id="lfRules">${esc((d.rules || []).join("\n"))}</textarea></div>
        <div class="field"><label for="lfExamples">Examples (one per line)</label><textarea id="lfExamples">${esc((d.examples || []).join("\n"))}</textarea></div>
        <div class="field"><label for="lfMistakes">Common Mistakes (one per line)</label><textarea id="lfMistakes">${esc((d.commonMistakes || []).join("\n"))}</textarea></div>
        <div class="field"><label for="lfDaily">Daily Applications (one per line)</label><textarea id="lfDaily">${esc((d.dailyApplications || []).join("\n"))}</textarea></div>
        <div class="form-grid">
          <div class="field"><label for="lfExP">Exercise Prompt</label><input id="lfExP" value="${esc(d.exercisePrompt)}" /></div>
          <div class="field"><label for="lfExA">Exercise Answer</label><input id="lfExA" value="${esc(d.exerciseAnswer)}" /></div>
        </div>
      `;
    }

    if (entityKey === "intellectual") {
      return `
        ${common}
        <div class="form-grid">
          <div class="field"><label for="lfTitle">Title *</label><input id="lfTitle" required value="${esc(d.title)}" /></div>
          <div class="field"><label for="lfCat">Topic Category</label><input id="lfCat" value="${esc(d.topicCategory || "General Knowledge")}" /></div>
        </div>
        <div class="field"><label for="lfEn">Explanation *</label><textarea id="lfEn" required>${esc(d.explanation)}</textarea></div>
        <div class="field"><label for="lfFacts">Key Facts (one per line)</label><textarea id="lfFacts">${esc((d.facts || []).join("\n"))}</textarea></div>
        <div class="field"><label for="lfApp">Practical Application</label><textarea id="lfApp">${esc(d.practicalApplication)}</textarea></div>
        <div class="field"><label for="lfSrc">Source Reference</label><input id="lfSrc" value="${esc(d.sourceReference)}" /></div>
      `;
    }

    if (entityKey === "sanatan") {
      return `
        ${common}
        <div class="form-grid">
          <div class="field"><label for="lfTitle">Lesson Title *</label><input id="lfTitle" required value="${esc(d.title)}" /></div>
          <div class="field"><label for="lfScripture">Source Scripture *</label><input id="lfScripture" required value="${esc(d.sourceScripture)}" placeholder="Bhagavad Gita" /></div>
          <div class="field"><label for="lfRef">Verse / Reference</label><input id="lfRef" value="${esc(d.reference)}" placeholder="Chapter 2, Verse 47" /></div>
        </div>
        <div class="field"><label for="lfSkt">Original Sanskrit Verse</label><textarea id="lfSkt">${esc(d.originalSanskrit)}</textarea></div>
        <div class="field"><label for="lfHi">Hindi Meaning *</label><textarea id="lfHi" required>${esc(d.hindiMeaning)}</textarea></div>
        <div class="field"><label for="lfEn">English Explanation *</label><textarea id="lfEn" required>${esc(d.englishExplanation)}</textarea></div>
        <div class="field"><label for="lfNote">Modern Commentary / Reflection Note</label><textarea id="lfNote">${esc(d.commentaryNote)}</textarea></div>
        <div class="field"><label for="lfApp">Practical Daily Application</label><textarea id="lfApp">${esc(d.practicalApplication)}</textarea></div>
        <div class="field"><label for="lfTakeaways">Takeaways (one per line)</label><textarea id="lfTakeaways">${esc((d.takeaways || []).join("\n"))}</textarea></div>
        <div class="field"><label for="lfEd">Verified Source Edition</label><input id="lfEd" value="${esc(d.sourceEdition)}" /></div>
      `;
    }

    // questions
    return `
      ${common}
      <div class="form-grid">
        <div class="field">
          <label for="lfCat">Question Category</label>
          <select id="lfCat">
            <option value="vocab" ${d.category === "vocab" ? "selected" : ""}>Vocab</option>
            <option value="grammar" ${d.category === "grammar" ? "selected" : ""}>Grammar</option>
            <option value="gk" ${d.category === "gk" ? "selected" : ""}>GK / Intellectual</option>
            <option value="sanatan" ${d.category === "sanatan" ? "selected" : ""}>Sanatan</option>
            <option value="synonyms" ${d.category === "synonyms" ? "selected" : ""}>Synonyms</option>
            <option value="antonyms" ${d.category === "antonyms" ? "selected" : ""}>Antonyms</option>
          </select>
        </div>
        <div class="field"><label for="lfQtype">Question Type</label><input id="lfQtype" value="${esc(d.questionType || "meaning")}" /></div>
        <div class="field"><label for="lfLinked">Linked Item ID</label><input id="lfLinked" value="${esc(d.linkedItemId)}" /></div>
      </div>
      <div class="field"><label for="lfPrompt">Question Prompt *</label><textarea id="lfPrompt" required>${esc(d.prompt)}</textarea></div>
      <div class="field"><label for="lfOpts">Options (one per line, 2-4 options) *</label><textarea id="lfOpts" required>${esc((d.options || []).join("\n"))}</textarea></div>
      <div class="form-grid">
        <div class="field"><label for="lfCorrect">Correct Option Index (0-based)</label><input id="lfCorrect" type="number" min="0" max="5" value="${esc(d.correctOptionIndex ?? 0)}" /></div>
        <div class="field"><label for="lfExp">Explanation</label><input id="lfExp" value="${esc(d.explanation)}" /></div>
      </div>
    `;
  }

  function openEditorDrawer(entityKey, existingItem = null) {
    const html = `
      <form id="learnEditorForm">
        ${buildEditorFields(entityKey, existingItem)}
        <div class="flex-wrap mt-12">
          <button type="submit" class="btn btn-gold">${existingItem ? "Save Changes" : "Create Entry"}</button>
          <button type="button" class="btn" id="learnCancelBtn">Cancel</button>
        </div>
      </form>
    `;
    openDrawer(
      existingItem ? `Edit ${COLLECTIONS[entityKey].label}` : `Add ${COLLECTIONS[entityKey].label}`,
      "Zero-AI curated database entry · writes immutable version snapshot",
      html
    );
    $("learnCancelBtn")?.addEventListener("click", closeDrawer);
    $("learnEditorForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      try {
        const level = $("lfLevel").value;
        const status = $("lfStatus").value;
        const publishDate = $("lfPublishDate").value || new Date().toISOString().slice(0, 10);
        const nextVersion = existingItem ? (Number(existingItem.version) || 1) + 1 : 1;

        let payload = {
          level,
          status,
          publishDate,
          version: nextVersion,
        };
        let labelForSlug = "";

        if (entityKey === "vocab") {
          const word = $("lfWord").value.trim();
          labelForSlug = word;
          payload = {
            ...payload,
            word,
            pronunciation: $("lfPron").value.trim(),
            partOfSpeech: $("lfPos").value.trim() || "verb",
            englishMeaning: $("lfEn").value.trim(),
            hindiMeaning: $("lfHi").value.trim(),
            examples: splitLines($("lfExamples").value),
            synonyms: splitPipeList($("lfSyn").value),
            antonyms: splitPipeList($("lfAnt").value),
            commonMistake: $("lfMistake").value.trim(),
            practiceQuestion: $("lfPq").value.trim(),
            practiceOptions: splitPipeList($("lfPo").value),
            correctOptionIndex: Math.max(0, parseInt($("lfPc").value, 10) || 0),
            practiceExplanation: $("lfPe").value.trim(),
          };
        } else if (entityKey === "grammar") {
          const topic = $("lfTopic").value.trim();
          labelForSlug = topic;
          payload = {
            ...payload,
            topic,
            chapterOrder: Math.max(1, parseInt($("lfOrder").value, 10) || 1),
            englishExplanation: $("lfEn").value.trim(),
            hindiExplanation: $("lfHi").value.trim(),
            rules: splitLines($("lfRules").value),
            examples: splitLines($("lfExamples").value),
            commonMistakes: splitLines($("lfMistakes").value),
            dailyApplications: $("lfDaily") ? splitLines($("lfDaily").value) : (existingItem?.dailyApplications || []),
            exercisePrompt: $("lfExP").value.trim(),
            exerciseAnswer: $("lfExA").value.trim(),
          };
        } else if (entityKey === "intellectual") {
          const title = $("lfTitle").value.trim();
          labelForSlug = title;
          payload = {
            ...payload,
            title,
            topicCategory: $("lfCat").value.trim() || "General Knowledge",
            explanation: $("lfEn").value.trim(),
            facts: splitLines($("lfFacts").value),
            practicalApplication: $("lfApp").value.trim(),
            sourceReference: $("lfSrc").value.trim(),
            questions: existingItem?.questions || [],
          };
        } else if (entityKey === "sanatan") {
          const title = $("lfTitle").value.trim();
          labelForSlug = title;
          payload = {
            ...payload,
            title,
            sourceScripture: $("lfScripture").value.trim(),
            reference: $("lfRef").value.trim(),
            originalSanskrit: $("lfSkt").value.trim(),
            hindiMeaning: $("lfHi").value.trim(),
            englishExplanation: $("lfEn").value.trim(),
            commentaryNote: $("lfNote") ? $("lfNote").value.trim() : (existingItem?.commentaryNote || ""),
            practicalApplication: $("lfApp").value.trim(),
            takeaways: splitLines($("lfTakeaways").value),
            sourceEdition: $("lfEd").value.trim(),
            verified: existingItem?.verified !== false,
            questions: existingItem?.questions || [],
          };
        } else {
          const prompt = $("lfPrompt").value.trim();
          labelForSlug = prompt.slice(0, 40);
          const options = splitLines($("lfOpts").value);
          if (options.length < 2) {
            showToast("Provide at least 2 options.", true);
            return;
          }
          payload = {
            ...payload,
            category: $("lfCat").value,
            questionType: $("lfQtype").value.trim() || "meaning",
            linkedItemId: $("lfLinked").value.trim(),
            prompt,
            options,
            correctOptionIndex: Math.min(options.length - 1, Math.max(0, parseInt($("lfCorrect").value, 10) || 0)),
            explanation: $("lfExp").value.trim(),
          };
        }

        const id = existingItem?.id || slugifyId($("lfId").value || labelForSlug, COLLECTIONS[entityKey].idPrefix);
        payload.id = id;
        await fs.setDoc(fs.doc(getDb(), COLLECTIONS[entityKey].name, id), {
          ...payload,
          updatedAt: fs.serverTimestamp(),
        });
        await writeVersionSnapshot(
          entityKey,
          id,
          nextVersion,
          existingItem ? "Edited via Web Super Admin" : "Created via Web Super Admin",
          payload
        );
        await writeAuditLog(existingItem ? "learn_update" : "learn_create", "", id, `${entityKey}: ${labelForSlug}`);
        closeDrawer();
        showToast(existingItem ? `Saved ${id} (v${nextVersion}).` : `Created ${id}.`);
        refreshAll();
      } catch (err) {
        showToast(err.message || "Could not save Learn item", true);
      }
    });
  }

  function validateBulkInput(entityKey, rawText) {
    const trimmed = String(rawText || "").trim();
    if (!trimmed) return { items: [], errors: ["Paste CSV or JSON content, or upload a file."], duplicates: 0 };

    let records = [];
    if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
      const parsed = JSON.parse(trimmed);
      records = Array.isArray(parsed) ? parsed : [parsed];
    } else {
      records = parseCsvRows(trimmed);
    }

    const existingIds = new Set((cache[entityKey] || []).map((x) => x.id));
    const seenIds = new Set();
    const items = [];
    const errors = [];
    let duplicates = 0;

    records.forEach((rec, i) => {
      const rowNum = i + 1;
      const level = String(rec.level || "beginner").trim().toLowerCase();
      const status = String(rec.status || "approved").trim().toLowerCase();
      const publishDate = String(rec.publishDate || rec.publishdate || new Date().toISOString().slice(0, 10)).slice(0, 10);
      if (!VALID_LEVELS.has(level)) {
        errors.push(`Row ${rowNum}: invalid level "${level}".`);
        return;
      }
      if (!VALID_STATUSES.has(status)) {
        errors.push(`Row ${rowNum}: invalid status "${status}".`);
        return;
      }

      let obj = null;
      if (entityKey === "vocab") {
        const word = String(rec.word || "").trim();
        const en = String(rec.englishMeaning || rec.englishmeaning || rec.meaning || "").trim();
        const hi = String(rec.hindiMeaning || rec.hindimeaning || "").trim();
        if (!word || !en) {
          errors.push(`Row ${rowNum}: vocab requires word and englishMeaning.`);
          return;
        }
        const id = String(rec.id || slugifyId(word, "w"));
        obj = {
          id,
          word,
          pronunciation: String(rec.pronunciation || "").trim(),
          partOfSpeech: String(rec.partOfSpeech || rec.partofspeech || "verb").trim(),
          englishMeaning: en,
          hindiMeaning: hi,
          examples: Array.isArray(rec.examples) ? rec.examples : splitPipeList(rec.examples),
          synonyms: Array.isArray(rec.synonyms) ? rec.synonyms : splitPipeList(rec.synonyms),
          antonyms: Array.isArray(rec.antonyms) ? rec.antonyms : splitPipeList(rec.antonyms),
          commonMistake: String(rec.commonMistake || rec.commonmistake || "").trim(),
          practiceQuestion: String(rec.practiceQuestion || rec.practicequestion || "").trim(),
          practiceOptions: Array.isArray(rec.practiceOptions) ? rec.practiceOptions : splitPipeList(rec.practiceOptions || rec.practiceoptions),
          correctOptionIndex: Math.max(0, parseInt(rec.correctOptionIndex ?? rec.correctoptionindex ?? 0, 10) || 0),
          practiceExplanation: String(rec.practiceExplanation || rec.practiceexplanation || "").trim(),
          level,
          status,
          publishDate,
          version: 1,
        };
      } else if (entityKey === "grammar") {
        const topic = String(rec.topic || "").trim();
        const en = String(rec.englishExplanation || rec.englishexplanation || "").trim();
        if (!topic || !en) {
          errors.push(`Row ${rowNum}: grammar requires topic and englishExplanation.`);
          return;
        }
        obj = {
          id: String(rec.id || slugifyId(topic, "g")),
          chapterOrder: Math.max(1, parseInt(rec.chapterOrder ?? rec.chapterorder ?? rowNum, 10) || rowNum),
          topic,
          englishExplanation: en,
          hindiExplanation: String(rec.hindiExplanation || rec.hindiexplanation || "").trim(),
          rules: Array.isArray(rec.rules) ? rec.rules : splitPipeList(rec.rules),
          examples: Array.isArray(rec.examples) ? rec.examples : splitPipeList(rec.examples),
          commonMistakes: Array.isArray(rec.commonMistakes) ? rec.commonMistakes : splitPipeList(rec.commonMistakes || rec.commonmistakes),
          dailyApplications: [],
          exercisePrompt: String(rec.exercisePrompt || rec.exerciseprompt || "").trim(),
          exerciseAnswer: String(rec.exerciseAnswer || rec.exerciseanswer || "").trim(),
          level,
          status,
          publishDate,
          version: 1,
        };
      } else if (entityKey === "intellectual") {
        const title = String(rec.title || "").trim();
        const explanation = String(rec.explanation || "").trim();
        if (!title || !explanation) {
          errors.push(`Row ${rowNum}: intellectual requires title and explanation.`);
          return;
        }
        obj = {
          id: String(rec.id || slugifyId(title, "i")),
          title,
          topicCategory: String(rec.topicCategory || rec.topiccategory || "General Knowledge").trim(),
          explanation,
          facts: Array.isArray(rec.facts) ? rec.facts : splitPipeList(rec.facts),
          practicalApplication: String(rec.practicalApplication || rec.practicalapplication || "").trim(),
          sourceReference: String(rec.sourceReference || rec.sourcereference || "").trim(),
          questions: [],
          level,
          status,
          publishDate,
          version: 1,
        };
      } else if (entityKey === "sanatan") {
        const title = String(rec.title || "").trim();
        const src = String(rec.sourceScripture || rec.sourcescripture || "").trim();
        const en = String(rec.englishExplanation || rec.englishexplanation || "").trim();
        if (!title || !src || !en) {
          errors.push(`Row ${rowNum}: sanatan requires title, sourceScripture, and englishExplanation.`);
          return;
        }
        obj = {
          id: String(rec.id || slugifyId(title, "s")),
          title,
          sourceScripture: src,
          reference: String(rec.reference || "").trim(),
          originalSanskrit: String(rec.originalSanskrit || rec.originalsanskrit || "").trim(),
          hindiMeaning: String(rec.hindiMeaning || rec.hindimeaning || "").trim(),
          englishExplanation: en,
          commentaryNote: String(rec.commentaryNote || rec.commentarynote || "").trim(),
          practicalApplication: String(rec.practicalApplication || rec.practicalapplication || "").trim(),
          takeaways: Array.isArray(rec.takeaways) ? rec.takeaways : splitPipeList(rec.takeaways),
          sourceEdition: String(rec.sourceEdition || rec.sourceedition || "").trim(),
          verified: true,
          questions: [],
          level,
          status,
          publishDate,
          version: 1,
        };
      } else {
        const prompt = String(rec.prompt || "").trim();
        const options = Array.isArray(rec.options) ? rec.options : splitPipeList(rec.options);
        if (!prompt || options.length < 2) {
          errors.push(`Row ${rowNum}: question requires prompt and >=2 options (pipe | separated in CSV).`);
          return;
        }
        obj = {
          id: String(rec.id || slugifyId(prompt.slice(0, 40), "q")),
          category: String(rec.category || "vocab").trim().toLowerCase(),
          questionType: String(rec.questionType || rec.questiontype || "meaning").trim(),
          linkedItemId: String(rec.linkedItemId || rec.linkeditemid || "").trim(),
          prompt,
          options,
          correctOptionIndex: Math.min(options.length - 1, Math.max(0, parseInt(rec.correctOptionIndex ?? rec.correctoptionindex ?? 0, 10) || 0)),
          explanation: String(rec.explanation || "").trim(),
          level,
          status,
          publishDate,
          version: 1,
        };
      }

      if (existingIds.has(obj.id) || seenIds.has(obj.id)) {
        duplicates += 1;
        return;
      }
      seenIds.add(obj.id);
      items.push(obj);
    });

    return { items, errors, duplicates };
  }

  async function seedMasterPack() {
    if (seeding) return;
    const db = getDb();
    const user = getUser();
    if (!db || !user) {
      showToast("Sign in as an authorized Super Admin first.", true);
      return;
    }
    if (!confirm("Seed or refresh all 4,204 deep v4 verified Learn & Grow records (1,000 vocab, 24 grammar chapters, 24 intellectual essays, 24 Sanatan lessons, 3,120 balanced Hindi/English MCQs incl. Synonyms & Antonyms, 12 sources) into Firestore using merge mode?\n\nExisting edits on other IDs stay untouched.")) {
      return;
    }
    const btn = $("learnSeedBtn");
    const origLabel = btn ? btn.textContent : "";
    seeding = true;
    if (btn) {
      btn.disabled = true;
      btn.textContent = "Loading pack…";
    }
    try {
      const adminEmail = (user.email || "").trim().toLowerCase();
      const writes = [];
      const counts = {};
      for (const entry of SEED_MANIFEST) {
        const res = await fetch(`/learn-seed/${entry.file}`, { cache: "no-store" });
        if (!res.ok) {
          throw new Error(`Could not fetch /learn-seed/${entry.file} (HTTP ${res.status}). Redeploy Vercel to serve the latest seed pack.`);
        }
        const items = await res.json();
        if (!Array.isArray(items)) {
          throw new Error(`Invalid seed JSON format in ${entry.file}.`);
        }
        counts[entry.label] = items.length;
        for (const item of items) {
          if (!item || !item.id) continue;
          const payload = entry.isSource
            ? { ...item, updatedBy: adminEmail, updatedAt: fs.serverTimestamp() }
            : { ...item, updatedAt: fs.serverTimestamp() };
          writes.push({ col: entry.col, id: String(item.id), payload });
        }
      }
      const chunkSize = 400;
      const totalChunks = Math.ceil(writes.length / chunkSize);
      for (let i = 0; i < writes.length; i += chunkSize) {
        const chunkIdx = Math.floor(i / chunkSize) + 1;
        if (btn) btn.textContent = `Seeding ${chunkIdx}/${totalChunks}…`;
        const batch = fs.writeBatch(db);
        writes.slice(i, i + chunkSize).forEach((w) => {
          batch.set(fs.doc(db, w.col, w.id), w.payload, { merge: true });
        });
        await batch.commit();
      }
      const summary = `Seeded ${writes.length} deep v4 verified records (${Object.entries(counts).map(([k, v]) => `${k}:${v}`).join(", ")})`;
      await writeVersionSnapshot("master_pack", `batch_${Date.now()}`, 4, summary, counts);
      await writeAuditLog("learn_seed_master_pack", "", "learn_master_pack", summary);
      showToast(`Seeded ${writes.length} verified v4 Learn & Grow items live!`);
      await refreshAll();
    } catch (err) {
      showToast(err.message || "Master Pack seed failed", true);
    } finally {
      seeding = false;
      if (btn) {
        btn.disabled = false;
        btn.textContent = origLabel || "Seed Master Pack (4,204)";
      }
    }
  }

  function bindEvents() {
    $("learnSeedBtn")?.addEventListener("click", seedMasterPack);
    $("learnRefreshBtn")?.addEventListener("click", refreshAll);
    $("learnAddBtn")?.addEventListener("click", () => openEditorDrawer(activeEntity, null));
    $("learnSearchInput")?.addEventListener("input", () => { visibleLimit = 120; renderList(); });
    $("learnQCatFilter")?.addEventListener("change", () => { visibleLimit = 120; renderList(); });
    $("learnLevelFilter")?.addEventListener("change", () => { visibleLimit = 120; renderList(); });
    $("learnStatusFilter")?.addEventListener("change", () => { visibleLimit = 120; renderList(); });

    document.querySelectorAll("[data-learn-entity]").forEach((btn) => {
      btn.addEventListener("click", () => {
        document.querySelectorAll("[data-learn-entity]").forEach((b) => b.classList.remove("active"));
        btn.classList.add("active");
        activeEntity = btn.dataset.learnEntity;
        visibleLimit = 120;
        if ($("learnBulkEntity")) $("learnBulkEntity").value = activeEntity;
        renderList();
      });
    });

    $("learnBulkFile")?.addEventListener("change", async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const text = await file.text();
      $("learnBulkInput").value = text;
      showToast(`Loaded ${file.name} (${text.length.toLocaleString()} chars). Click Validate & Preview.`);
    });

    $("learnBulkPreviewBtn")?.addEventListener("click", () => {
      const entityKey = $("learnBulkEntity").value;
      const previewEl = $("learnBulkPreview");
      try {
        const res = validateBulkInput(entityKey, $("learnBulkInput").value);
        pendingBulk = { entityKey, items: res.items };
        $("learnBulkCommitBtn").disabled = res.items.length === 0;
        previewEl.innerHTML = `
          <div class="info-box mt-8">
            <strong>Validation Summary (${esc(COLLECTIONS[entityKey].label)})</strong><br/>
            Ready to import: <strong>${res.items.length}</strong> · Duplicates skipped: <strong>${res.duplicates}</strong> · Errors: <strong>${res.errors.length}</strong>
            ${res.errors.length ? `<div class="small mt-8" style="color:#fecaca;">${res.errors.slice(0, 8).map(esc).join("<br/>")}</div>` : ""}
          </div>
        `;
      } catch (err) {
        pendingBulk = null;
        $("learnBulkCommitBtn").disabled = true;
        previewEl.innerHTML = `<div class="error-box mt-8">Parse failed: ${esc(err.message)}</div>`;
      }
    });

    $("learnBulkCommitBtn")?.addEventListener("click", async () => {
      if (!pendingBulk || !pendingBulk.items.length) return;
      const { entityKey, items } = pendingBulk;
      const colName = COLLECTIONS[entityKey].name;
      $("learnBulkCommitBtn").disabled = true;
      try {
        const chunkSize = 400;
        for (let i = 0; i < items.length; i += chunkSize) {
          const batch = fs.writeBatch(getDb());
          items.slice(i, i + chunkSize).forEach((item) => {
            batch.set(fs.doc(getDb(), colName, item.id), {
              ...item,
              updatedAt: fs.serverTimestamp(),
            });
          });
          await batch.commit();
        }
        await writeVersionSnapshot(entityKey, `bulk_${Date.now()}`, 1, `Bulk imported ${items.length} rows`, { count: items.length });
        await writeAuditLog("learn_bulk_import", "", colName, `Imported ${items.length} ${entityKey} entries`);
        showToast(`Imported ${items.length} ${COLLECTIONS[entityKey].label} successfully!`);
        $("learnBulkInput").value = "";
        $("learnBulkPreview").innerHTML = "";
        pendingBulk = null;
        refreshAll();
      } catch (err) {
        showToast(err.message || "Bulk import failed", true);
        $("learnBulkCommitBtn").disabled = false;
      }
    });
  }

  return {
    bindEvents,
    ensureLoaded: () => { if (!loaded) refreshAll(); },
    refreshAll,
  };
}
