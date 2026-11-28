(function () {
  const VISITOR_STORAGE_KEY = "pg_visitor_portal_logs_v1";
  const RESIDENT_STORAGE_KEY = "pg_resident_movement_logs_v1";
  const SUPABASE_CONFIG_KEY = "pg_supabase_public_config_v1";
  const params = new URLSearchParams(window.location.search);
  const pgName = (params.get("pg") || "Shri Ganesh Boys PG").trim().slice(0, 100);
  const endpointUrl = (params.get("api") || window.PG_APPS_SCRIPT_URL || "").trim();

  document.getElementById("pgTitle").textContent = pgName;

  const pageShell = document.getElementById("pageShell");
  const tabCheckIn = document.getElementById("tabCheckIn");
  const tabAdmin = document.getElementById("tabAdmin");
  const viewSwitcher = document.getElementById("viewSwitcher");
  const checkInView = document.getElementById("checkInView");
  const adminAuthCard = document.getElementById("adminAuthCard");
  const adminAuthForm = document.getElementById("adminAuthForm");
  const adminAuthSubtitle = document.getElementById("adminAuthSubtitle");
  const adminEmailInput = document.getElementById("adminEmailInput");
  const adminPasswordInput = document.getElementById("adminPasswordInput");
  const adminGoogleSignInBtn = document.getElementById("adminGoogleSignInBtn");
  const supabaseConfigDetails = document.getElementById("supabaseConfigDetails");
  const supabaseUrlInput = document.getElementById("supabaseUrlInput");
  const supabaseKeyInput = document.getElementById("supabaseKeyInput");
  const saveSupabaseConfigBtn = document.getElementById("saveSupabaseConfigBtn");
  const adminAuthAlert = document.getElementById("adminAuthAlert");
  const adminUnlockBtn = document.getElementById("adminUnlockBtn");
  const backToVisitorBtn = document.getElementById("backToVisitorBtn");
  const loginFrontContinueVisitorTab = document.getElementById("loginFrontContinueVisitorTab");
  const adminFrontContinueVisitorTab = document.getElementById("adminFrontContinueVisitorTab");
  const adminLogoutBtn = document.getElementById("adminLogoutBtn");
  const adminUserEmailLabel = document.getElementById("adminUserEmailLabel");
  const adminView = document.getElementById("adminView");
  const noLoginBadge = document.getElementById("noLoginBadge");
  const adminPortalBadge = document.getElementById("adminPortalBadge");
  const viewInDashboardBtn = document.getElementById("viewInDashboardBtn");

  // Entry Mode Switcher (Resident Out/In vs Guest Visitor)
  const modeTabResident = document.getElementById("modeTabResident");
  const modeTabVisitor = document.getElementById("modeTabVisitor");
  const residentFormPane = document.getElementById("residentFormPane");
  const visitorFormPane = document.getElementById("visitorFormPane");

  // Resident Out/In DOM
  const residentForm = document.getElementById("residentForm");
  const scanCapturedLabel = document.getElementById("scanCapturedLabel");
  const refreshScanTimeBtn = document.getElementById("refreshScanTimeBtn");
  const timeOutIstEl = document.getElementById("timeOutIst");
  const timeInIstEl = document.getElementById("timeInIst");
  const expectedReturnInput = document.getElementById("expectedReturnTime");
  const returnPresetBtns = Array.from(document.querySelectorAll("[data-return-preset]"));
  const residentSubmitBtn = document.getElementById("residentSubmitBtn");
  const residentSubmitBtnText = document.getElementById("residentSubmitBtnText");
  const residentSubmitAlert = document.getElementById("residentSubmitAlert");

  // Guest Visitor DOM
  const form = document.getElementById("visitorForm");
  const formCard = document.getElementById("formCard");
  const successCard = document.getElementById("successCard");
  const successTitle = document.getElementById("successTitle");
  const successSubtitle = document.getElementById("successSubtitle");
  const registerAnotherBtn = document.getElementById("registerAnotherBtn");
  const remarksEl = document.getElementById("remarks");
  const remarksLabel = document.getElementById("remarksLabel");
  const remarksCounter = document.getElementById("remarksCounter");
  const purposeEl = document.getElementById("purpose");
  const countValueEl = document.getElementById("visitorCountValue");
  const countInputEl = document.getElementById("visitorCountInput");
  const decrementBtn = document.getElementById("decrementBtn");
  const incrementBtn = document.getElementById("incrementBtn");
  const submitBtn = document.getElementById("submitBtn");
  const submitBtnText = document.getElementById("submitBtnText");
  const submitAlert = document.getElementById("submitAlert");

  // Admin Dashboard DOM
  const adminLogTabVisitors = document.getElementById("adminLogTabVisitors");
  const adminLogTabResidents = document.getElementById("adminLogTabResidents");
  const filterFromDate = document.getElementById("filterFromDate");
  const filterToDate = document.getElementById("filterToDate");
  const filterStatus = document.getElementById("filterStatus");
  const filterSearch = document.getElementById("filterSearch");
  const presetBtns = Array.from(document.querySelectorAll(".preset-btn"));
  const visitorLogsBody = document.getElementById("visitorLogsBody");
  const logsTableHead = document.getElementById("logsTableHead");
  const logsTableTitle = document.getElementById("logsTableTitle");
  const logsTableWrap = document.getElementById("logsTableWrap");
  const adminEmptyState = document.getElementById("adminEmptyState");
  const logsCountLabel = document.getElementById("logsCountLabel");
  const summaryLabel1 = document.getElementById("summaryLabel1");
  const summaryLabel2 = document.getElementById("summaryLabel2");
  const summaryLabel3 = document.getElementById("summaryLabel3");
  const totalArrivalsValue = document.getElementById("totalArrivalsValue");
  const totalArrivalsSub = document.getElementById("totalArrivalsSub");
  const activeGuestsValue = document.getElementById("activeGuestsValue");
  const activeGuestsSub = document.getElementById("activeGuestsSub");
  const checkedOutValue = document.getElementById("checkedOutValue");
  const checkedOutSub = document.getElementById("checkedOutSub");

  let activeFormMode = params.get("mode") === "visitor" ? "visitor" : "resident";
  let lastSubmittedMode = activeFormMode;
  let adminLogTab = "visitors";
  let visitorCount = 1;
  let requestId = generateRequestId();
  let remoteLogs = null;
  let remoteResidentLogs = null;
  let supabaseClient = null;
  let supabaseSession = null;
  let supabaseAuthSubscription = null;

  function isValidSupabaseHttpsUrl(url) {
    try {
      const parsed = new URL(String(url || "").trim());
      return parsed.protocol === "https:" && Boolean(parsed.hostname);
    } catch (_) {
      return false;
    }
  }

  function isServiceRoleKey(key) {
    const trimmed = String(key || "").trim();
    if (!trimmed) return false;
    if (trimmed.startsWith("sb_secret_")) return true;
    const parts = trimmed.split(".");
    if (parts.length === 3) {
      try {
        const b64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
        const payload = JSON.parse(atob(b64));
        if (payload && payload.role === "service_role") return true;
      } catch (_) {}
    }
    return false;
  }

  function readSavedSupabaseConfig() {
    const runtimeUrl = (window.PG_SUPABASE_URL || "").trim();
    const runtimeKey = (window.PG_SUPABASE_ANON_KEY || "").trim();
    if (isValidSupabaseHttpsUrl(runtimeUrl) && runtimeKey && !isServiceRoleKey(runtimeKey)) {
      return { url: runtimeUrl, anonKey: runtimeKey, lockedByHost: true };
    }
    try {
      const saved = JSON.parse(localStorage.getItem(SUPABASE_CONFIG_KEY) || "{}");
      if (isValidSupabaseHttpsUrl(saved.url) && saved.anonKey && !isServiceRoleKey(saved.anonKey)) {
        return { url: saved.url.trim(), anonKey: saved.anonKey.trim(), lockedByHost: false };
      }
    } catch (_) {}
    return { url: "", anonKey: "", lockedByHost: false };
  }

  function mapSupabaseVisitorRow(row) {
    return {
      entryType: "VISITOR",
      entryId: row.entry_id,
      requestId: row.request_id,
      visitorName: row.visitor_name,
      purpose: row.purpose,
      residentRoom: row.resident_room,
      mobileNumber: row.mobile_number || null,
      visitorCount: Number(row.visitor_count) || 1,
      vehicleNumber: row.vehicle_number || null,
      remarks: row.remarks || null,
      submissionChannel: row.submission_channel || "WEB",
      visitStatus: row.visit_status || "CHECKED_IN",
      submittedAtIso: row.submitted_at,
      checkedOutAtIso: row.checked_out_at || null,
      checkInIst: row.check_in_ist || formatIstTimestamp(row.submitted_at),
      checkOutIst: row.check_out_ist || (row.checked_out_at ? formatIstTimestamp(row.checked_out_at) : ""),
      dateKey: row.date_key || toIstDateKey(row.submitted_at)
    };
  }

  function mapSupabaseResidentRow(row) {
    return {
      entryType: "RESIDENT",
      entryId: row.entry_id,
      requestId: row.request_id,
      studentName: row.student_name,
      roomNumber: row.room_number,
      residentId: row.resident_id,
      mobileNumber: row.mobile_number,
      purpose: row.purpose,
      timeOutIst: row.time_out_ist,
      timeInIst: row.time_in_ist,
      expectedReturnTime: row.expected_return_time,
      submissionChannel: row.submission_channel || "QR_WEB",
      movementStatus: row.movement_status || "OUT",
      submittedAtIso: row.submitted_at,
      returnedAtIso: row.returned_at || null,
      returnedAtIst: row.returned_at_ist || (row.returned_at ? formatIstTimestamp(row.returned_at) : ""),
      dateKey: row.date_key || toIstDateKey(row.submitted_at)
    };
  }

  async function initSupabaseClient() {
    const cfg = readSavedSupabaseConfig();
    if (supabaseUrlInput && cfg.url) supabaseUrlInput.value = cfg.url;
    if (supabaseKeyInput && cfg.anonKey) supabaseKeyInput.value = cfg.anonKey;
    if (supabaseConfigDetails && cfg.lockedByHost) {
      supabaseConfigDetails.hidden = true;
    }

    if (!cfg.url || !cfg.anonKey || !window.supabase || typeof window.supabase.createClient !== "function") {
      supabaseClient = null;
      supabaseSession = null;
      return null;
    }

    if (supabaseAuthSubscription) {
      try { supabaseAuthSubscription.unsubscribe(); } catch (_) {}
      supabaseAuthSubscription = null;
    }

    supabaseClient = window.supabase.createClient(cfg.url, cfg.anonKey);
    try {
      const { data } = await supabaseClient.auth.getSession();
      supabaseSession = (data && data.session) || null;
    } catch (_) {
      supabaseSession = null;
    }

    const authListener = supabaseClient.auth.onAuthStateChange((_event, session) => {
      supabaseSession = session || null;
      if (adminView && !adminView.hidden && !isAdminAuthorized()) {
        switchView("admin");
      } else if (adminAuthCard && !adminAuthCard.hidden && isAdminAuthorized()) {
        switchView("admin");
      }
    });
    if (authListener && authListener.data && authListener.data.subscription) {
      supabaseAuthSubscription = authListener.data.subscription;
    }

    return supabaseClient;
  }

  function hasAppsScriptBridge() {
    return Boolean(window.google && window.google.script && window.google.script.run);
  }

  function hasRemoteBackend() {
    return Boolean(supabaseClient) || hasAppsScriptBridge() || (endpointUrl && endpointUrl.startsWith("https://"));
  }

  function runAppsScript(methodName, ...args) {
    return new Promise((resolve, reject) => {
      try {
        window.google.script.run
          .withSuccessHandler(resolve)
          .withFailureHandler((err) => reject(new Error((err && err.message) || String(err))))[methodName](...args);
      } catch (err) {
        reject(err);
      }
    });
  }

  async function remoteFetchLogs() {
    if (supabaseClient && isAdminAuthorized()) {
      const [visitorsRes, residentsRes] = await Promise.all([
        supabaseClient.from("visitors").select("*").order("submitted_at", { ascending: false }),
        supabaseClient.from("resident_movements").select("*").order("submitted_at", { ascending: false })
      ]);
      if (visitorsRes.error) throw new Error(visitorsRes.error.message);
      if (residentsRes.error) throw new Error(residentsRes.error.message);
      return {
        ok: true,
        entries: (visitorsRes.data || []).map(mapSupabaseVisitorRow),
        residentEntries: (residentsRes.data || []).map(mapSupabaseResidentRow)
      };
    }
    if (hasAppsScriptBridge()) {
      const accessToken = (supabaseSession && supabaseSession.access_token) || "";
      return await runAppsScript("fetchLogsFromClient", accessToken);
    }
    if (endpointUrl && endpointUrl.startsWith("https://")) {
      const accessToken = (supabaseSession && supabaseSession.access_token) || "";
      const sep = endpointUrl.includes("?") ? "&" : "?";
      const res = await fetch(`${endpointUrl}${sep}action=logs`, {
        headers: accessToken ? { Authorization: `Bearer ${accessToken}` } : undefined
      });
      if (!res.ok) throw new Error("Server returned HTTP " + res.status);
      return await res.json();
    }
    return null;
  }

  async function remotePostPayload(payload) {
    if (supabaseClient) {
      if (payload.action === "checkout" && payload.entryId) {
        if (!isAdminAuthorized()) throw new Error("Admin sign-in required.");
        const nowIso = new Date().toISOString();
        const nowIst = formatIstTimestamp(nowIso);
        const { error } = await supabaseClient
          .from("visitors")
          .update({ visit_status: "CHECKED_OUT", checked_out_at: nowIso, check_out_ist: nowIst })
          .eq("entry_id", payload.entryId)
          .eq("visit_status", "CHECKED_IN");
        if (error) throw new Error(error.message);
        return { ok: true };
      }

      if (payload.action === "markReturned" && payload.entryId) {
        if (!isAdminAuthorized()) throw new Error("Admin sign-in required.");
        const nowIso = new Date().toISOString();
        const nowIst = formatIstTimestamp(nowIso);
        const { error } = await supabaseClient
          .from("resident_movements")
          .update({ movement_status: "RETURNED", returned_at: nowIso, returned_at_ist: nowIst })
          .eq("entry_id", payload.entryId)
          .eq("movement_status", "OUT");
        if (error) throw new Error(error.message);
        return { ok: true };
      }

      if (payload.entryType === "RESIDENT") {
        // Insert without .select() so anon INSERT-only RLS succeeds without requiring SELECT privileges
        const { error } = await supabaseClient.from("resident_movements").insert([{
          entry_id: payload.entryId,
          request_id: payload.requestId,
          student_name: payload.studentName,
          room_number: payload.roomNumber,
          resident_id: payload.residentId,
          mobile_number: payload.mobileNumber,
          purpose: payload.purpose,
          time_out_ist: payload.timeOutIst,
          time_in_ist: payload.timeInIst,
          expected_return_time: payload.expectedReturnTime,
          submission_channel: payload.submissionChannel || "QR_WEB",
          movement_status: "OUT",
          privacy_acknowledged: true,
          submitted_at: payload.submittedAtIso,
          date_key: payload.dateKey
        }]);
        if (error && error.code !== "23505") throw new Error(error.message);
        return { ok: true };
      }

      const { error } = await supabaseClient.from("visitors").insert([{
        entry_id: payload.entryId,
        request_id: payload.requestId,
        visitor_name: payload.visitorName,
        purpose: payload.purpose,
        resident_room: payload.residentRoom,
        mobile_number: payload.mobileNumber,
        visitor_count: Number(payload.visitorCount) || 1,
        vehicle_number: payload.vehicleNumber,
        remarks: payload.remarks,
        submission_channel: payload.submissionChannel || "WEB",
        visit_status: "CHECKED_IN",
        privacy_acknowledged: true,
        submitted_at: payload.submittedAtIso,
        check_in_ist: payload.checkInIst,
        date_key: payload.dateKey
      }]);
      if (error && error.code !== "23505") throw new Error(error.message);
      return { ok: true };
    }

    if (hasAppsScriptBridge()) {
      const res = await runAppsScript("submitEntryFromClient", payload);
      if (res && res.ok === false) throw new Error(res.error || "Apps Script submission failed.");
      return res;
    }
    if (endpointUrl && endpointUrl.startsWith("https://")) {
      const accessToken = (supabaseSession && supabaseSession.access_token) || "";
      const bodyPayload = accessToken ? Object.assign({}, payload, { token: accessToken }) : payload;
      // text/plain avoids CORS OPTIONS preflight failures on external endpoints
      const res = await fetch(endpointUrl, {
        method: "POST",
        headers: { "Content-Type": "text/plain;charset=utf-8" },
        body: JSON.stringify(bodyPayload)
      });
      if (!res.ok) throw new Error("Server returned HTTP " + res.status);
      const data = await res.json().catch(() => ({ ok: true }));
      if (data && data.ok === false) throw new Error(data.error || "Server rejected entry.");
      return data;
    }
    return null;
  }

  function generateRequestId() {
    if (window.crypto && typeof window.crypto.randomUUID === "function") {
      return window.crypto.randomUUID();
    }
    return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, function (c) {
      const r = (Math.random() * 16) | 0;
      const v = c === "x" ? r : (r & 0x3) | 0x8;
      return v.toString(16);
    });
  }

  function toIstDateKey(isoOrDate) {
    const d = isoOrDate ? new Date(isoOrDate) : new Date();
    if (Number.isNaN(d.getTime())) return "";
    return d.toLocaleDateString("en-CA", { timeZone: "Asia/Kolkata" });
  }

  function formatIstTimestamp(isoStr) {
    if (!isoStr) return "—";
    const d = new Date(isoStr);
    if (Number.isNaN(d.getTime())) return String(isoStr);
    return d.toLocaleString("en-IN", {
      timeZone: "Asia/Kolkata",
      day: "2-digit",
      month: "short",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
      hour12: true
    });
  }

  function formatInputDateTimeIst(dateObj) {
    const d = dateObj || new Date();
    return d.toLocaleString("en-IN", {
      timeZone: "Asia/Kolkata",
      day: "2-digit",
      month: "short",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
      hour12: true
    });
  }

  function refreshResidentScanTimestamp(forceOverwrite) {
    const nowIst = formatInputDateTimeIst(new Date());
    if (scanCapturedLabel) scanCapturedLabel.textContent = nowIst;
    if (timeOutIstEl && (forceOverwrite || !timeOutIstEl.value.trim())) {
      timeOutIstEl.value = nowIst;
    }
    if (timeInIstEl && (forceOverwrite || !timeInIstEl.value.trim())) {
      timeInIstEl.value = nowIst;
    }
  }

  function sanitizeSpreadsheetText(raw) {
    const trimmed = String(raw || "").replace(/\s+/g, " ").trim();
    if (/^[=+\-@]/.test(trimmed)) {
      return "'" + trimmed;
    }
    return trimmed;
  }

  function escapeHtml(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function readLocalArray(key) {
    try {
      const parsed = JSON.parse(localStorage.getItem(key) || "[]");
      return Array.isArray(parsed) ? parsed : [];
    } catch (_) {
      return [];
    }
  }

  function saveLocalArray(key, logs) {
    try {
      localStorage.setItem(key, JSON.stringify(logs));
    } catch (_) {}
  }

  function getActiveVisitorLogs() {
    return Array.isArray(remoteLogs) ? remoteLogs : readLocalArray(VISITOR_STORAGE_KEY);
  }

  function getActiveResidentLogs() {
    return Array.isArray(remoteResidentLogs) ? remoteResidentLogs : readLocalArray(RESIDENT_STORAGE_KEY);
  }

  function isAdminAuthorized() {
    return Boolean(supabaseClient && supabaseSession && supabaseSession.user && supabaseSession.access_token);
  }

  function updateAdminAuthCopy() {
    const hasSupabase = Boolean(supabaseClient);
    if (adminAuthSubtitle) {
      adminAuthSubtitle.textContent = hasSupabase
        ? "Sign in with your verified PG owner Supabase account to access the Admin Dashboard."
        : "Connect your Supabase Project URL and public Anon Key below, then sign in as PG Admin.";
    }
    if (!hasSupabase && supabaseConfigDetails) {
      supabaseConfigDetails.open = true;
    }
    if (adminUnlockBtn) adminUnlockBtn.disabled = !hasSupabase;
    if (adminGoogleSignInBtn) adminGoogleSignInBtn.disabled = !hasSupabase;
  }

  function updateAdminIdentityLabel() {
    if (!adminUserEmailLabel) return;
    const email = (supabaseSession && supabaseSession.user && supabaseSession.user.email) || "";
    if (email && isAdminAuthorized()) {
      adminUserEmailLabel.textContent = "Signed in as " + email;
      adminUserEmailLabel.hidden = false;
    } else {
      adminUserEmailLabel.textContent = "";
      adminUserEmailLabel.hidden = true;
    }
  }

  function switchFormMode(mode) {
    activeFormMode = mode === "visitor" ? "visitor" : "resident";
    const isResident = activeFormMode === "resident";
    if (residentFormPane) residentFormPane.hidden = !isResident;
    if (visitorFormPane) visitorFormPane.hidden = isResident;
    if (modeTabResident) {
      modeTabResident.classList.toggle("is-active", isResident);
      modeTabResident.setAttribute("aria-selected", String(isResident));
    }
    if (modeTabVisitor) {
      modeTabVisitor.classList.toggle("is-active", !isResident);
      modeTabVisitor.setAttribute("aria-selected", String(!isResident));
    }
    if (isResident) {
      refreshResidentScanTimestamp(false);
    }
    clearErrors();
  }

  async function signOutSupabaseSession() {
    supabaseSession = null;
    remoteLogs = null;
    remoteResidentLogs = null;
    if (adminPasswordInput) adminPasswordInput.value = "";
    if (supabaseClient) {
      try { await supabaseClient.auth.signOut(); } catch (_) {}
    }
    updateAdminIdentityLabel();
  }

  async function exitToVisitorPortal() {
    // Enforce strict Admin/Visitor separation when leaving Admin or Login screen
    await signOutSupabaseSession();
    if (window.location.hash === "#admin") {
      window.history.replaceState(null, "", window.location.pathname + window.location.search);
    }
    switchView("checkin");
  }

  function switchView(viewName) {
    const wantAdmin = viewName === "admin";
    const authorized = wantAdmin && isAdminAuthorized();

    checkInView.hidden = wantAdmin;
    if (adminAuthCard) adminAuthCard.hidden = !(wantAdmin && !authorized);
    adminView.hidden = !(wantAdmin && authorized);

    tabCheckIn.classList.toggle("is-active", !wantAdmin);
    tabAdmin.classList.toggle("is-active", wantAdmin);
    tabCheckIn.setAttribute("aria-selected", String(!wantAdmin));
    tabAdmin.setAttribute("aria-selected", String(wantAdmin));
    pageShell.classList.toggle("is-admin", authorized);
    noLoginBadge.hidden = wantAdmin;
    if (adminPortalBadge) adminPortalBadge.hidden = !wantAdmin;
    if (viewSwitcher) viewSwitcher.hidden = false;
    if (viewInDashboardBtn) viewInDashboardBtn.hidden = true;
    updateAdminIdentityLabel();

    if (wantAdmin && !authorized) {
      updateAdminAuthCopy();
    } else if (authorized) {
      refreshDashboardLogs();
    } else {
      refreshResidentScanTimestamp(false);
    }
  }

  tabCheckIn.addEventListener("click", () => {
    if (isAdminAuthorized()) {
      exitToVisitorPortal();
    } else {
      switchView("checkin");
    }
  });
  tabAdmin.addEventListener("click", () => switchView("admin"));
  if (modeTabResident) modeTabResident.addEventListener("click", () => switchFormMode("resident"));
  if (modeTabVisitor) modeTabVisitor.addEventListener("click", () => switchFormMode("visitor"));
  if (refreshScanTimeBtn) refreshScanTimeBtn.addEventListener("click", () => refreshResidentScanTimestamp(true));
  if (viewInDashboardBtn) {
    viewInDashboardBtn.addEventListener("click", () => switchView("admin"));
  }
  if (backToVisitorBtn) {
    backToVisitorBtn.addEventListener("click", exitToVisitorPortal);
  }
  if (loginFrontContinueVisitorTab) {
    loginFrontContinueVisitorTab.addEventListener("click", exitToVisitorPortal);
  }
  if (adminFrontContinueVisitorTab) {
    adminFrontContinueVisitorTab.addEventListener("click", exitToVisitorPortal);
  }
  if (adminLogoutBtn) {
    adminLogoutBtn.addEventListener("click", async () => {
      await signOutSupabaseSession();
      switchView("admin");
    });
  }

  if (saveSupabaseConfigBtn) {
    saveSupabaseConfigBtn.addEventListener("click", async () => {
      setError("err-supabaseConfig", "");
      const urlVal = (supabaseUrlInput ? supabaseUrlInput.value : "").trim();
      const keyVal = (supabaseKeyInput ? supabaseKeyInput.value : "").trim();
      if (!isValidSupabaseHttpsUrl(urlVal)) {
        setError("err-supabaseConfig", "Enter a valid https:// Supabase Project URL.");
        return;
      }
      if (!keyVal || keyVal.length < 20) {
        setError("err-supabaseConfig", "Enter your Supabase public anon key.");
        return;
      }
      if (isServiceRoleKey(keyVal)) {
        setError("err-supabaseConfig", "Never enter a service_role key in browser apps. Use only the public anon key.");
        return;
      }
      try {
        localStorage.setItem(SUPABASE_CONFIG_KEY, JSON.stringify({ url: urlVal, anonKey: keyVal }));
      } catch (_) {}
      await initSupabaseClient();
      updateAdminAuthCopy();
      if (supabaseConfigDetails) supabaseConfigDetails.open = false;
    });
  }

  if (adminGoogleSignInBtn) {
    adminGoogleSignInBtn.addEventListener("click", async () => {
      if (adminAuthAlert) {
        adminAuthAlert.hidden = true;
        adminAuthAlert.textContent = "";
      }
      if (!supabaseClient) {
        if (adminAuthAlert) {
          adminAuthAlert.textContent = "Configure your Supabase Project URL and Anon Key first.";
          adminAuthAlert.hidden = false;
        }
        return;
      }
      adminGoogleSignInBtn.disabled = true;
      try {
        const redirectUrl = window.location.origin + window.location.pathname + "#admin";
        const { error } = await supabaseClient.auth.signInWithOAuth({
          provider: "google",
          options: { redirectTo: redirectUrl }
        });
        if (error) throw new Error(error.message);
      } catch (err) {
        if (adminAuthAlert) {
          adminAuthAlert.textContent = err.message || "Google sign-in failed.";
          adminAuthAlert.hidden = false;
        }
        adminGoogleSignInBtn.disabled = false;
      }
    });
  }

  returnPresetBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const preset = btn.getAttribute("data-return-preset") || "";
      if (expectedReturnInput) {
        expectedReturnInput.value = preset;
      }
      returnPresetBtns.forEach((b) => b.classList.toggle("is-active", b === btn));
      setError("err-expectedReturnTime", "");
    });
  });

  if (expectedReturnInput) {
    expectedReturnInput.addEventListener("input", () => {
      const val = expectedReturnInput.value.trim();
      returnPresetBtns.forEach((b) => b.classList.toggle("is-active", b.getAttribute("data-return-preset") === val));
    });
  }

  if (adminAuthForm) {
    adminAuthForm.addEventListener("submit", async (e) => {
      e.preventDefault();
      if (adminAuthAlert) {
        adminAuthAlert.hidden = true;
        adminAuthAlert.textContent = "";
      }
      setError("err-adminEmail", "");
      setError("err-adminPassword", "");

      if (!supabaseClient) {
        if (adminAuthAlert) {
          adminAuthAlert.textContent = "Configure your Supabase Project URL and public Anon Key before signing in.";
          adminAuthAlert.hidden = false;
        }
        return;
      }

      const email = (adminEmailInput ? adminEmailInput.value : "").trim();
      const password = (adminPasswordInput ? adminPasswordInput.value : "");
      let valid = true;
      if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        setError("err-adminEmail", "Enter a valid admin email address.");
        valid = false;
      }
      if (!password || password.length < 6) {
        setError("err-adminPassword", "Password must be at least 6 characters.");
        valid = false;
      }
      if (!valid) return;

      if (adminUnlockBtn) adminUnlockBtn.disabled = true;
      try {
        const { data, error } = await supabaseClient.auth.signInWithPassword({ email, password });
        if (error) {
          throw new Error(error.message || "Invalid email or password.");
        }
        if (!data || !data.session || !data.session.user) {
          throw new Error("Supabase session was not established.");
        }
        supabaseSession = data.session;
        if (adminPasswordInput) adminPasswordInput.value = "";
        switchView("admin");
      } catch (err) {
        if (adminAuthAlert) {
          adminAuthAlert.textContent = err.message || "Supabase sign-in failed.";
          adminAuthAlert.hidden = false;
        }
      } finally {
        if (adminUnlockBtn) adminUnlockBtn.disabled = !supabaseClient;
      }
    });
  }

  function switchAdminLogTab(tab) {
    adminLogTab = tab === "residents" ? "residents" : "visitors";
    const isResidents = adminLogTab === "residents";
    if (adminLogTabVisitors) {
      adminLogTabVisitors.classList.toggle("is-active", !isResidents);
      adminLogTabVisitors.setAttribute("aria-selected", String(!isResidents));
    }
    if (adminLogTabResidents) {
      adminLogTabResidents.classList.toggle("is-active", isResidents);
      adminLogTabResidents.setAttribute("aria-selected", String(isResidents));
    }
    renderAdminDashboard();
  }

  if (adminLogTabVisitors) adminLogTabVisitors.addEventListener("click", () => switchAdminLogTab("visitors"));
  if (adminLogTabResidents) adminLogTabResidents.addEventListener("click", () => switchAdminLogTab("residents"));

  function applyDatePreset(preset) {
    presetBtns.forEach((btn) => btn.classList.toggle("is-active", btn.dataset.preset === preset));
    const todayIst = toIstDateKey(new Date());
    if (preset === "today") {
      filterFromDate.value = todayIst;
      filterToDate.value = todayIst;
    } else if (preset === "7d") {
      const start = new Date(Date.now() - 6 * 86400000);
      filterFromDate.value = toIstDateKey(start);
      filterToDate.value = todayIst;
    } else if (preset === "month") {
      filterFromDate.value = todayIst.slice(0, 8) + "01";
      filterToDate.value = todayIst;
    } else {
      filterFromDate.value = "";
      filterToDate.value = "";
    }
    renderAdminDashboard();
  }

  presetBtns.forEach((btn) => {
    btn.addEventListener("click", () => applyDatePreset(btn.dataset.preset));
  });

  [filterFromDate, filterToDate].forEach((el) => {
    el.addEventListener("change", () => {
      presetBtns.forEach((b) => b.classList.remove("is-active"));
      renderAdminDashboard();
    });
  });

  filterStatus.addEventListener("change", renderAdminDashboard);
  filterSearch.addEventListener("input", renderAdminDashboard);

  async function refreshDashboardLogs() {
    if (!isAdminAuthorized()) return;
    if (hasRemoteBackend()) {
      try {
        const data = await remoteFetchLogs();
        if (data && data.ok === false) {
          await signOutSupabaseSession();
          switchView("admin");
          return;
        }
        if (data && Array.isArray(data.entries)) {
          remoteLogs = data.entries;
        }
        if (data && Array.isArray(data.residentEntries)) {
          remoteResidentLogs = data.residentEntries;
        }
      } catch (_) {}
    }
    renderAdminDashboard();
  }

  function getFilteredVisitorLogs() {
    const fromVal = filterFromDate.value;
    const toVal = filterToDate.value;
    const statusVal = filterStatus.value;
    const query = filterSearch.value.trim().toLowerCase();

    return getActiveVisitorLogs()
      .filter((entry) => {
        const entryDate = entry.dateKey || toIstDateKey(entry.submittedAtIso);
        if (fromVal && entryDate && entryDate < fromVal) return false;
        if (toVal && entryDate && entryDate > toVal) return false;
        const status = entry.visitStatus === "CHECKED_OUT" ? "COMPLETED" : "ACTIVE";
        if (statusVal !== "ALL" && status !== statusVal) return false;
        if (query) {
          const hay = [
            entry.entryId,
            entry.visitorName,
            entry.purpose,
            entry.residentRoom,
            entry.vehicleNumber
          ]
            .filter(Boolean)
            .join(" ")
            .toLowerCase();
          if (!hay.includes(query)) return false;
        }
        return true;
      })
      .sort((a, b) => String(b.submittedAtIso || "").localeCompare(String(a.submittedAtIso || "")));
  }

  function getFilteredResidentLogs() {
    const fromVal = filterFromDate.value;
    const toVal = filterToDate.value;
    const statusVal = filterStatus.value;
    const query = filterSearch.value.trim().toLowerCase();

    return getActiveResidentLogs()
      .filter((entry) => {
        const entryDate = entry.dateKey || toIstDateKey(entry.submittedAtIso);
        if (fromVal && entryDate && entryDate < fromVal) return false;
        if (toVal && entryDate && entryDate > toVal) return false;
        const status = entry.movementStatus === "RETURNED" ? "COMPLETED" : "ACTIVE";
        if (statusVal !== "ALL" && status !== statusVal) return false;
        if (query) {
          const hay = [
            entry.entryId,
            entry.studentName,
            entry.roomNumber,
            entry.residentId,
            entry.purpose,
            entry.mobileNumber
          ]
            .filter(Boolean)
            .join(" ")
            .toLowerCase();
          if (!hay.includes(query)) return false;
        }
        return true;
      })
      .sort((a, b) => String(b.submittedAtIso || "").localeCompare(String(a.submittedAtIso || "")));
  }

  function renderAdminDashboard() {
    if (adminLogTab === "residents") {
      renderResidentAdminDashboard();
      return;
    }

    const rows = getFilteredVisitorLogs();
    const totalRegistrations = rows.length;
    const totalArrivalGuests = rows.reduce((sum, r) => sum + (Number(r.visitorCount) || 1), 0);
    const activeRows = rows.filter((r) => r.visitStatus !== "CHECKED_OUT");
    const activeGuestCount = activeRows.reduce((sum, r) => sum + (Number(r.visitorCount) || 1), 0);
    const checkedOutCount = totalRegistrations - activeRows.length;

    summaryLabel1.textContent = "Total Arrivals";
    summaryLabel2.textContent = "Active Guests (On Premises)";
    summaryLabel3.textContent = "Checked Out";
    totalArrivalsValue.textContent = String(totalArrivalGuests);
    totalArrivalsSub.textContent = `${totalRegistrations} ${totalRegistrations === 1 ? "entry" : "entries"} in range`;
    activeGuestsValue.textContent = String(activeGuestCount);
    activeGuestsSub.textContent = `${activeRows.length} active ${activeRows.length === 1 ? "visit" : "visits"} on premises`;
    checkedOutValue.textContent = String(checkedOutCount);
    checkedOutSub.textContent = "Completed visits";
    logsTableTitle.textContent = "Daily Visitor Logs";
    logsCountLabel.textContent = `${totalRegistrations} ${totalRegistrations === 1 ? "entry" : "entries"}`;

    logsTableHead.innerHTML = `
      <tr>
        <th>Entry ID</th>
        <th>Visitor Name</th>
        <th>Purpose</th>
        <th>Resident / Room</th>
        <th>Guests</th>
        <th>Check-In (IST)</th>
        <th>Check-Out (IST)</th>
        <th>Status</th>
        <th>Action</th>
      </tr>
    `;

    if (rows.length === 0) {
      logsTableWrap.hidden = true;
      adminEmptyState.hidden = false;
      visitorLogsBody.innerHTML = "";
      return;
    }

    logsTableWrap.hidden = false;
    adminEmptyState.hidden = true;

    visitorLogsBody.innerHTML = rows
      .map((entry) => {
        const isCheckedOut = entry.visitStatus === "CHECKED_OUT";
        const checkInDisplay = entry.checkInIst || formatIstTimestamp(entry.submittedAtIso);
        const checkOutDisplay = isCheckedOut
          ? entry.checkOutIst || formatIstTimestamp(entry.checkedOutAtIso)
          : "—";

        return `
          <tr>
            <td class="mono-id">${escapeHtml(entry.entryId)}</td>
            <td><strong>${escapeHtml(entry.visitorName)}</strong></td>
            <td>${escapeHtml(entry.purpose)}</td>
            <td>${escapeHtml(entry.residentRoom)}</td>
            <td>${Number(entry.visitorCount) || 1}</td>
            <td>${escapeHtml(checkInDisplay)}</td>
            <td>${escapeHtml(checkOutDisplay)}</td>
            <td>
              <span class="status-pill ${isCheckedOut ? "out" : "in"}">
                ${isCheckedOut ? "Checked Out" : "Active (In)"}
              </span>
            </td>
            <td>
              ${
                isCheckedOut
                  ? "<span class=\"empty-subtitle\">Completed</span>"
                  : `<button type="button" class="btn-checkout" data-checkout-id="${escapeHtml(entry.entryId)}">Check Out</button>`
              }
            </td>
          </tr>
        `;
      })
      .join("");
  }

  function renderResidentAdminDashboard() {
    const rows = getFilteredResidentLogs();
    const total = rows.length;
    const outRows = rows.filter((r) => r.movementStatus !== "RETURNED");
    const returnedCount = total - outRows.length;

    summaryLabel1.textContent = "Total Movements";
    summaryLabel2.textContent = "Residents Currently Out";
    summaryLabel3.textContent = "Returned Today";
    totalArrivalsValue.textContent = String(total);
    totalArrivalsSub.textContent = `${total} resident ${total === 1 ? "log" : "logs"} in range`;
    activeGuestsValue.textContent = String(outRows.length);
    activeGuestsSub.textContent = "Awaiting return to PG";
    checkedOutValue.textContent = String(returnedCount);
    checkedOutSub.textContent = "Logged back in";
    logsTableTitle.textContent = "Resident Out / In Logs";
    logsCountLabel.textContent = `${total} ${total === 1 ? "entry" : "entries"}`;

    logsTableHead.innerHTML = `
      <tr>
        <th>Entry ID</th>
        <th>Student Name</th>
        <th>Room &amp; ID</th>
        <th>Mobile</th>
        <th>Purpose</th>
        <th>Time Out / In (IST)</th>
        <th>Expected Return</th>
        <th>Status</th>
        <th>Action</th>
      </tr>
    `;

    if (rows.length === 0) {
      logsTableWrap.hidden = true;
      adminEmptyState.hidden = false;
      visitorLogsBody.innerHTML = "";
      return;
    }

    logsTableWrap.hidden = false;
    adminEmptyState.hidden = true;

    visitorLogsBody.innerHTML = rows
      .map((entry) => {
        const isReturned = entry.movementStatus === "RETURNED";
        return `
          <tr>
            <td class="mono-id">${escapeHtml(entry.entryId)}</td>
            <td><strong>${escapeHtml(entry.studentName)}</strong></td>
            <td>${escapeHtml(entry.roomNumber)}<br><small>${escapeHtml(entry.residentId)}</small></td>
            <td>${escapeHtml(entry.mobileNumber)}</td>
            <td>${escapeHtml(entry.purpose)}</td>
            <td>Out: ${escapeHtml(entry.timeOutIst)}<br>In: ${escapeHtml(entry.timeInIst)}</td>
            <td>${escapeHtml(entry.expectedReturnTime)}</td>
            <td>
              <span class="status-pill ${isReturned ? "in" : "out"}">
                ${isReturned ? "Returned" : "Out of PG"}
              </span>
            </td>
            <td>
              ${
                isReturned
                  ? `<span class="empty-subtitle">${escapeHtml(entry.returnedAtIst || "Returned")}</span>`
                  : `<button type="button" class="btn-checkout" data-return-id="${escapeHtml(entry.entryId)}">Mark Returned</button>`
              }
            </td>
          </tr>
        `;
      })
      .join("");
  }

  visitorLogsBody.addEventListener("click", async (e) => {
    const checkOutBtn = e.target.closest("[data-checkout-id]");
    if (checkOutBtn) {
      const entryId = checkOutBtn.getAttribute("data-checkout-id");
      if (!entryId) return;

      const nowIso = new Date().toISOString();
      const nowIst = formatIstTimestamp(nowIso);

      if (hasRemoteBackend()) {
        try {
          await remotePostPayload({ action: "checkout", entryId });
        } catch (_) {}
      }

      const updateList = (list) =>
        list.map((item) =>
          item.entryId === entryId && item.visitStatus !== "CHECKED_OUT"
            ? { ...item, visitStatus: "CHECKED_OUT", checkedOutAtIso: nowIso, checkOutIst: nowIst }
            : item
        );

      if (Array.isArray(remoteLogs)) {
        remoteLogs = updateList(remoteLogs);
      }
      saveLocalArray(VISITOR_STORAGE_KEY, updateList(readLocalArray(VISITOR_STORAGE_KEY)));
      renderAdminDashboard();
      return;
    }

    const returnBtn = e.target.closest("[data-return-id]");
    if (returnBtn) {
      const entryId = returnBtn.getAttribute("data-return-id");
      if (!entryId) return;

      const nowIso = new Date().toISOString();
      const nowIst = formatIstTimestamp(nowIso);

      if (hasRemoteBackend()) {
        try {
          await remotePostPayload({ action: "markReturned", entryId });
        } catch (_) {}
      }

      const updateList = (list) =>
        list.map((item) =>
          item.entryId === entryId && item.movementStatus !== "RETURNED"
            ? { ...item, movementStatus: "RETURNED", returnedAtIso: nowIso, returnedAtIst: nowIst }
            : item
        );

      if (Array.isArray(remoteResidentLogs)) {
        remoteResidentLogs = updateList(remoteResidentLogs);
      }
      saveLocalArray(RESIDENT_STORAGE_KEY, updateList(readLocalArray(RESIDENT_STORAGE_KEY)));
      renderAdminDashboard();
    }
  });

  document.getElementById("refreshLogsBtn").addEventListener("click", refreshDashboardLogs);

  document.getElementById("exportCsvBtn").addEventListener("click", () => {
    let headers;
    let csvRows;
    let filePrefix;

    if (adminLogTab === "residents") {
      const rows = getFilteredResidentLogs();
      headers = [
        "Entry ID",
        "Student Name",
        "Room Number",
        "Personal ID",
        "Mobile Number",
        "Purpose for Leaving",
        "Time Out (IST)",
        "Time In (IST)",
        "Expected Return Time",
        "Status",
        "Returned At (IST)"
      ];
      csvRows = rows.map((r) => [
        r.entryId,
        r.studentName,
        r.roomNumber,
        r.residentId,
        r.mobileNumber,
        r.purpose,
        r.timeOutIst,
        r.timeInIst,
        r.expectedReturnTime,
        r.movementStatus || "OUT",
        r.returnedAtIst || ""
      ]);
      filePrefix = "pg_resident_out_in_logs";
    } else {
      const rows = getFilteredVisitorLogs();
      headers = [
        "Entry ID",
        "Visitor Name",
        "Purpose",
        "Resident / Room",
        "Visitor Count",
        "Vehicle Number",
        "Check-In (IST)",
        "Check-Out (IST)",
        "Status"
      ];
      csvRows = rows.map((r) => [
        r.entryId,
        r.visitorName,
        r.purpose,
        r.residentRoom,
        r.visitorCount,
        r.vehicleNumber || "",
        r.checkInIst || formatIstTimestamp(r.submittedAtIso),
        r.visitStatus === "CHECKED_OUT" ? r.checkOutIst || formatIstTimestamp(r.checkedOutAtIso) : "",
        r.visitStatus || "CHECKED_IN"
      ]);
      filePrefix = "pg_visitor_logs";
    }

    const csvLines = [headers.join(",")].concat(
      csvRows.map((row) =>
        row.map((cell) => `"${String(sanitizeSpreadsheetText(cell)).replace(/"/g, '""')}"`).join(",")
      )
    );
    const blob = new Blob([csvLines.join("\n")], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `${filePrefix}_${toIstDateKey(new Date())}.csv`;
    link.click();
    URL.revokeObjectURL(url);
  });

  function updateStepper(nextCount) {
    visitorCount = Math.min(20, Math.max(1, nextCount));
    countValueEl.textContent = String(visitorCount);
    countInputEl.value = String(visitorCount);
    decrementBtn.disabled = visitorCount <= 1;
    incrementBtn.disabled = visitorCount >= 20;
  }

  decrementBtn.addEventListener("click", () => updateStepper(visitorCount - 1));
  incrementBtn.addEventListener("click", () => updateStepper(visitorCount + 1));
  updateStepper(1);

  remarksEl.addEventListener("input", () => {
    remarksCounter.textContent = `${remarksEl.value.length}/300`;
  });

  purposeEl.addEventListener("change", () => {
    const isOther = purposeEl.value === "Other";
    remarksLabel.innerHTML = isOther
      ? 'Purpose Explanation / Remarks <span class="required">*</span>'
      : 'Additional Remarks <span class="optional">(Optional)</span>';
  });

  function clearErrors() {
    document.querySelectorAll(".field-error").forEach((el) => {
      el.textContent = "";
    });
    if (submitAlert) {
      submitAlert.hidden = true;
      submitAlert.textContent = "";
    }
    if (residentSubmitAlert) {
      residentSubmitAlert.hidden = true;
      residentSubmitAlert.textContent = "";
    }
  }

  function setError(id, msg) {
    const el = document.getElementById(id);
    if (el) el.textContent = msg;
  }

  function validateResidentForm() {
    clearErrors();
    let valid = true;

    const honeypot = document.getElementById("residentWebsite").value.trim();
    if (honeypot.length > 0) {
      residentSubmitAlert.textContent = "Submission rejected.";
      residentSubmitAlert.hidden = false;
      return null;
    }

    const studentName = sanitizeSpreadsheetText(document.getElementById("studentName").value);
    if (studentName.length < 2 || studentName.length > 80) {
      setError("err-studentName", "Full name is mandatory (2–80 characters).");
      valid = false;
    }

    const roomNumber = sanitizeSpreadsheetText(document.getElementById("roomNumber").value);
    if (roomNumber.length < 1 || roomNumber.length > 30) {
      setError("err-roomNumber", "Room number is mandatory (e.g. B-204).");
      valid = false;
    }

    const residentId = sanitizeSpreadsheetText(document.getElementById("residentId").value);
    if (residentId.length < 2 || residentId.length > 40) {
      setError("err-residentId", "Student / PG ID is mandatory (min 2 characters).");
      valid = false;
    }

    const mobileRaw = document.getElementById("residentMobileNumber").value.replace(/[\s\-()]/g, "");
    const indianRegex = /^(?:\+91|91|0)?([6-9]\d{9})$/;
    const match = mobileRaw.match(indianRegex);
    let normalizedMobile = "";
    if (!match) {
      setError("err-residentMobileNumber", "Valid 10-digit Indian mobile number is mandatory.");
      valid = false;
    } else {
      normalizedMobile = mobileRaw.startsWith("+91") ? `+91${match[1]}` : match[1];
    }

    const purpose = document.getElementById("residentPurpose").value.trim();
    if (!purpose) {
      setError("err-residentPurpose", "Purpose for leaving PG is mandatory.");
      valid = false;
    }

    const timeOutIst = sanitizeSpreadsheetText(timeOutIstEl.value);
    if (timeOutIst.length < 5 || timeOutIst.length > 40) {
      setError("err-timeOutIst", "Time Out (scan date-time) is mandatory.");
      valid = false;
    }

    const timeInIst = sanitizeSpreadsheetText(timeInIstEl.value);
    if (timeInIst.length < 5 || timeInIst.length > 40) {
      setError("err-timeInIst", "Time In (scan date-time) is mandatory.");
      valid = false;
    }

    const expectedReturnTime = sanitizeSpreadsheetText(expectedReturnInput.value);
    if (expectedReturnTime.length < 2 || expectedReturnTime.length > 60) {
      setError("err-expectedReturnTime", "Expected return time is mandatory.");
      valid = false;
    }

    const consentChecked = document.getElementById("residentPrivacyAcknowledged").checked;
    if (!consentChecked) {
      setError("err-residentPrivacy", "Mandatory confirmation required before submission.");
      valid = false;
    }

    if (!valid) {
      residentSubmitAlert.textContent = "All fields are mandatory. Please fill in every highlighted field.";
      residentSubmitAlert.hidden = false;
      return null;
    }

    const nowIso = new Date().toISOString();
    return {
      entryType: "RESIDENT",
      entryId: "PGR-" + requestId.replace(/-/g, "").slice(0, 8).toUpperCase(),
      requestId: requestId,
      studentName: studentName,
      roomNumber: roomNumber,
      residentId: residentId,
      mobileNumber: normalizedMobile,
      purpose: purpose,
      timeOutIst: timeOutIst,
      timeInIst: timeInIst,
      expectedReturnTime: expectedReturnTime,
      submissionChannel: "QR_WEB",
      movementStatus: "OUT",
      privacyAcknowledged: true,
      submittedAtIso: nowIso,
      dateKey: toIstDateKey(nowIso),
      recordedAtIst: formatIstTimestamp(nowIso)
    };
  }

  function validateVisitorForm() {
    clearErrors();
    let valid = true;

    const honeypot = document.getElementById("website").value.trim();
    if (honeypot.length > 0) {
      submitAlert.textContent = "Submission rejected.";
      submitAlert.hidden = false;
      return null;
    }

    const visitorName = sanitizeSpreadsheetText(document.getElementById("visitorName").value);
    if (visitorName.length < 2 || visitorName.length > 80) {
      setError("err-visitorName", "Enter a valid full name (2–80 characters).");
      valid = false;
    }

    const purpose = purposeEl.value.trim();
    if (!purpose) {
      setError("err-purpose", "Please select a purpose of visit.");
      valid = false;
    }

    const residentRoom = sanitizeSpreadsheetText(document.getElementById("residentRoom").value);
    if (residentRoom.length < 1 || residentRoom.length > 80) {
      setError("err-residentRoom", "Enter the resident name or room number.");
      valid = false;
    }

    const mobileRaw = document.getElementById("mobileNumber").value.replace(/[\s\-()]/g, "");
    let normalizedMobile = null;
    if (mobileRaw.length > 0) {
      const indianRegex = /^(?:\+91|91|0)?([6-9]\d{9})$/;
      const match = mobileRaw.match(indianRegex);
      if (!match) {
        setError("err-mobileNumber", "Enter a valid 10-digit Indian mobile number.");
        valid = false;
      } else {
        normalizedMobile = mobileRaw.startsWith("+91") ? `+91${match[1]}` : match[1];
      }
    }

    const vehicleRaw = document.getElementById("vehicleNumber").value.replace(/\s+/g, " ").trim().toUpperCase();
    let normalizedVehicle = null;
    if (vehicleRaw.length > 0) {
      if (!/^[A-Z0-9\-\s]{4,15}$/.test(vehicleRaw)) {
        setError("err-vehicleNumber", "Enter a valid vehicle registration number.");
        valid = false;
      } else {
        normalizedVehicle = vehicleRaw;
      }
    }

    const remarks = sanitizeSpreadsheetText(remarksEl.value);
    if (purpose === "Other" && remarks.length < 3) {
      setError("err-remarks", "Please describe the purpose of visit.");
      valid = false;
    } else if (remarks.length > 300) {
      setError("err-remarks", "Remarks must be 300 characters or fewer.");
      valid = false;
    }

    const privacyOk = document.getElementById("privacyAcknowledged").checked;
    if (!privacyOk) {
      setError("err-privacy", "Please confirm the acknowledgement to submit.");
      valid = false;
    }

    if (!valid) return null;

    const nowIso = new Date().toISOString();
    return {
      entryType: "VISITOR",
      entryId: "PGV-" + requestId.replace(/-/g, "").slice(0, 8).toUpperCase(),
      requestId: requestId,
      visitorName: visitorName,
      purpose: purpose,
      residentRoom: residentRoom,
      mobileNumber: normalizedMobile,
      visitorCount: visitorCount,
      vehicleNumber: normalizedVehicle,
      remarks: remarks || null,
      submissionChannel: "WEB",
      visitStatus: "CHECKED_IN",
      privacyAcknowledged: true,
      submittedAtIso: nowIso,
      dateKey: toIstDateKey(nowIso),
      checkInIst: formatIstTimestamp(nowIso)
    };
  }

  residentForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = validateResidentForm();
    if (!payload) return;

    residentSubmitBtn.disabled = true;
    residentSubmitBtnText.textContent = "Recording Out-In Entry...";

    try {
      if (hasRemoteBackend()) {
        await remotePostPayload(payload);
      }

      const existing = readLocalArray(RESIDENT_STORAGE_KEY);
      if (!existing.some((item) => item.requestId === payload.requestId)) {
        saveLocalArray(RESIDENT_STORAGE_KEY, [payload].concat(existing));
      }

      lastSubmittedMode = "resident";
      if (successTitle) successTitle.textContent = "Resident Out-In Recorded";
      if (successSubtitle) successSubtitle.textContent = "Your Shri Ganesh Boys PG out-in log has been saved with IST scan timestamps.";
      if (registerAnotherBtn) registerAnotherBtn.textContent = "Submit Another Out-In Log";
      document.getElementById("entryRefCode").textContent = payload.entryId;
      document.getElementById("entryTimestamp").textContent = "Out: " + payload.timeOutIst + " IST";
      formCard.hidden = true;
      successCard.hidden = false;
      renderAdminDashboard();
    } catch (err) {
      residentSubmitAlert.textContent = "Unable to record entry: " + (err.message || "Please try again.");
      residentSubmitAlert.hidden = false;
    } finally {
      residentSubmitBtn.disabled = false;
      residentSubmitBtnText.textContent = "Submit Resident Out / In";
    }
  });

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = validateVisitorForm();
    if (!payload) return;

    submitBtn.disabled = true;
    submitBtnText.textContent = "Recording Entry...";

    try {
      if (hasRemoteBackend()) {
        await remotePostPayload(payload);
      }

      const existing = readLocalArray(VISITOR_STORAGE_KEY);
      if (!existing.some((item) => item.requestId === payload.requestId)) {
        saveLocalArray(VISITOR_STORAGE_KEY, [payload].concat(existing));
      }

      lastSubmittedMode = "visitor";
      if (successTitle) successTitle.textContent = "Registration Recorded";
      if (successSubtitle) successSubtitle.textContent = "Thank you. Your check-in has been logged for Shri Ganesh Boys PG security review.";
      if (registerAnotherBtn) registerAnotherBtn.textContent = "Register Another Visitor";
      document.getElementById("entryRefCode").textContent = payload.entryId;
      document.getElementById("entryTimestamp").textContent = "Recorded at " + payload.checkInIst + " IST";
      formCard.hidden = true;
      successCard.hidden = false;
      renderAdminDashboard();
    } catch (err) {
      submitAlert.textContent = "Unable to record entry: " + (err.message || "Please try again.");
      submitAlert.hidden = false;
    } finally {
      submitBtn.disabled = false;
      submitBtnText.textContent = "Submit Visitor Entry";
    }
  });

  registerAnotherBtn.addEventListener("click", () => {
    form.reset();
    residentForm.reset();
    clearErrors();
    updateStepper(1);
    returnPresetBtns.forEach((b) => b.classList.remove("is-active"));
    remarksCounter.textContent = "0/300";
    remarksLabel.innerHTML = 'Additional Remarks <span class="optional">(Optional)</span>';
    requestId = generateRequestId();
    refreshResidentScanTimestamp(true);
    switchFormMode(lastSubmittedMode);
    successCard.hidden = true;
    formCard.hidden = false;
  });

  // Initialize Supabase client, Today date-range filter, scan timestamp & explicit route (?view=admin / #admin)
  (async function bootstrapPortal() {
    refreshResidentScanTimestamp(true);
    switchFormMode(activeFormMode);
    applyDatePreset("today");
    await initSupabaseClient();
    if (window.location.hash === "#admin" || params.get("view") === "admin") {
      switchView("admin");
    } else {
      switchView("checkin");
    }
  })();
})();
