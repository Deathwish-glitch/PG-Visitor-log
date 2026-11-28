(function () {
  const STORAGE_KEY = "pg_visitor_portal_logs_v1";
  const ADMIN_SESSION_KEY = "pg_admin_session_token_v1";
  const ADMIN_HASH_KEY = "pg_admin_pass_hash_v1";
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
  const adminTokenLabel = document.getElementById("adminTokenLabel");
  const adminTokenInput = document.getElementById("adminTokenInput");
  const adminAuthAlert = document.getElementById("adminAuthAlert");
  const adminUnlockBtn = document.getElementById("adminUnlockBtn");
  const backToVisitorBtn = document.getElementById("backToVisitorBtn");
  const adminLogoutBtn = document.getElementById("adminLogoutBtn");
  const adminView = document.getElementById("adminView");
  const noLoginBadge = document.getElementById("noLoginBadge");
  const adminPortalBadge = document.getElementById("adminPortalBadge");
  const viewInDashboardBtn = document.getElementById("viewInDashboardBtn");

  const form = document.getElementById("visitorForm");
  const formCard = document.getElementById("formCard");
  const successCard = document.getElementById("successCard");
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
  const filterFromDate = document.getElementById("filterFromDate");
  const filterToDate = document.getElementById("filterToDate");
  const filterStatus = document.getElementById("filterStatus");
  const filterSearch = document.getElementById("filterSearch");
  const presetBtns = Array.from(document.querySelectorAll(".preset-btn"));
  const visitorLogsBody = document.getElementById("visitorLogsBody");
  const logsTableWrap = document.getElementById("logsTableWrap");
  const adminEmptyState = document.getElementById("adminEmptyState");
  const logsCountLabel = document.getElementById("logsCountLabel");
  const totalArrivalsValue = document.getElementById("totalArrivalsValue");
  const totalArrivalsSub = document.getElementById("totalArrivalsSub");
  const activeGuestsValue = document.getElementById("activeGuestsValue");
  const activeGuestsSub = document.getElementById("activeGuestsSub");
  const checkedOutValue = document.getElementById("checkedOutValue");

  let visitorCount = 1;
  let requestId = generateRequestId();
  let remoteLogs = null;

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

  function readLocalLogs() {
    try {
      const parsed = JSON.parse(localStorage.getItem(STORAGE_KEY) || "[]");
      return Array.isArray(parsed) ? parsed : [];
    } catch (_) {
      return [];
    }
  }

  function saveLocalLogs(logs) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(logs));
    } catch (_) {}
  }

  function getActiveLogs() {
    return Array.isArray(remoteLogs) ? remoteLogs : readLocalLogs();
  }

  function getAdminSessionToken() {
    try {
      return sessionStorage.getItem(ADMIN_SESSION_KEY) || "";
    } catch (_) {
      return "";
    }
  }

  function setAdminSessionToken(token) {
    try {
      if (token) {
        sessionStorage.setItem(ADMIN_SESSION_KEY, token);
      } else {
        sessionStorage.removeItem(ADMIN_SESSION_KEY);
      }
    } catch (_) {}
  }

  function getStoredLocalHash() {
    try {
      return localStorage.getItem(ADMIN_HASH_KEY) || "";
    } catch (_) {
      return "";
    }
  }

  function setStoredLocalHash(hash) {
    try {
      if (hash) localStorage.setItem(ADMIN_HASH_KEY, hash);
    } catch (_) {}
  }

  async function sha256Hex(text) {
    if (window.crypto && window.crypto.subtle && typeof TextEncoder !== "undefined") {
      const data = new TextEncoder().encode("pgvisitor:" + text);
      const digest = await window.crypto.subtle.digest("SHA-256", data);
      return Array.from(new Uint8Array(digest))
        .map((b) => b.toString(16).padStart(2, "0"))
        .join("");
    }
    let h = 2166136261;
    for (let i = 0; i < text.length; i++) {
      h ^= text.charCodeAt(i);
      h = Math.imul(h, 16777619);
    }
    return "fallback_" + (h >>> 0).toString(16);
  }

  function isAdminAuthorized() {
    const token = getAdminSessionToken();
    return typeof token === "string" && token.length >= 6;
  }

  function updateAdminAuthCopy() {
    if (!adminAuthSubtitle || !adminTokenLabel) return;
    if (endpointUrl && endpointUrl.startsWith("https://")) {
      adminAuthSubtitle.textContent = "Enter your configured Apps Script ADMIN_ACCESS_TOKEN to view visitor logs.";
      adminTokenLabel.textContent = "Admin Access Token";
    } else if (!getStoredLocalHash()) {
      adminAuthSubtitle.textContent = "First-time setup: create a local owner passphrase (min 6 characters) to protect the Admin Dashboard.";
      adminTokenLabel.textContent = "Create Owner Passphrase";
    } else {
      adminAuthSubtitle.textContent = "Enter your owner passphrase to unlock the Admin Dashboard.";
      adminTokenLabel.textContent = "Owner Passphrase";
    }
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
    if (viewSwitcher) viewSwitcher.hidden = true;
    if (viewInDashboardBtn) viewInDashboardBtn.hidden = true;

    if (wantAdmin && !authorized) {
      updateAdminAuthCopy();
    } else if (authorized) {
      refreshDashboardLogs();
    }
  }

  tabCheckIn.addEventListener("click", () => switchView("checkin"));
  tabAdmin.addEventListener("click", () => switchView("admin"));
  if (viewInDashboardBtn) {
    viewInDashboardBtn.addEventListener("click", () => switchView("admin"));
  }
  if (backToVisitorBtn) {
    backToVisitorBtn.addEventListener("click", () => {
      if (window.location.hash === "#admin") {
        window.history.replaceState(null, "", window.location.pathname + window.location.search);
      }
      switchView("checkin");
    });
  }
  if (adminLogoutBtn) {
    adminLogoutBtn.addEventListener("click", () => {
      setAdminSessionToken("");
      remoteLogs = null;
      if (adminTokenInput) adminTokenInput.value = "";
      switchView("admin");
    });
  }

  if (adminAuthForm) {
    adminAuthForm.addEventListener("submit", async (e) => {
      e.preventDefault();
      if (adminAuthAlert) {
        adminAuthAlert.hidden = true;
        adminAuthAlert.textContent = "";
      }
      setError("err-adminToken", "");

      const rawToken = (adminTokenInput ? adminTokenInput.value : "").trim();
      if (rawToken.length < 6) {
        setError("err-adminToken", "Enter at least 6 characters.");
        return;
      }

      if (adminUnlockBtn) adminUnlockBtn.disabled = true;
      try {
        if (endpointUrl && endpointUrl.startsWith("https://")) {
          const sep = endpointUrl.includes("?") ? "&" : "?";
          const res = await fetch(`${endpointUrl}${sep}action=logs&token=${encodeURIComponent(rawToken)}`);
          const data = res.ok ? await res.json() : null;
          if (!res.ok || !data || data.ok === false) {
            throw new Error((data && data.error) || "Invalid Admin Access Token.");
          }
          remoteLogs = Array.isArray(data.entries) ? data.entries : [];
          setAdminSessionToken(rawToken);
        } else {
          const digest = await sha256Hex(rawToken);
          const existingHash = getStoredLocalHash();
          if (!existingHash) {
            setStoredLocalHash(digest);
            setAdminSessionToken(digest);
          } else if (existingHash !== digest) {
            throw new Error("Incorrect owner passphrase.");
          } else {
            setAdminSessionToken(digest);
          }
        }
        if (adminTokenInput) adminTokenInput.value = "";
        switchView("admin");
      } catch (err) {
        if (adminAuthAlert) {
          adminAuthAlert.textContent = err.message || "Admin verification failed.";
          adminAuthAlert.hidden = false;
        }
      } finally {
        if (adminUnlockBtn) adminUnlockBtn.disabled = false;
      }
    });
  }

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
    if (endpointUrl && endpointUrl.startsWith("https://")) {
      try {
        const sep = endpointUrl.includes("?") ? "&" : "?";
        const token = getAdminSessionToken();
        const res = await fetch(`${endpointUrl}${sep}action=logs&token=${encodeURIComponent(token)}`);
        if (res.ok) {
          const data = await res.json();
          if (data && data.ok === false) {
            setAdminSessionToken("");
            switchView("admin");
            return;
          }
          if (data && Array.isArray(data.entries)) {
            remoteLogs = data.entries;
          }
        }
      } catch (_) {}
    }
    renderAdminDashboard();
  }

  function getFilteredLogs() {
    const fromVal = filterFromDate.value;
    const toVal = filterToDate.value;
    const statusVal = filterStatus.value;
    const query = filterSearch.value.trim().toLowerCase();

    return getActiveLogs()
      .filter((entry) => {
        const entryDate = entry.dateKey || toIstDateKey(entry.submittedAtIso);
        if (fromVal && entryDate && entryDate < fromVal) return false;
        if (toVal && entryDate && entryDate > toVal) return false;
        const status = entry.visitStatus === "CHECKED_OUT" ? "CHECKED_OUT" : "CHECKED_IN";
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

  function renderAdminDashboard() {
    const rows = getFilteredLogs();
    const totalRegistrations = rows.length;
    const totalArrivalGuests = rows.reduce((sum, r) => sum + (Number(r.visitorCount) || 1), 0);
    const activeRows = rows.filter((r) => r.visitStatus !== "CHECKED_OUT");
    const activeGuestCount = activeRows.reduce((sum, r) => sum + (Number(r.visitorCount) || 1), 0);
    const checkedOutCount = totalRegistrations - activeRows.length;

    totalArrivalsValue.textContent = String(totalArrivalGuests);
    totalArrivalsSub.textContent = `${totalRegistrations} ${totalRegistrations === 1 ? "entry" : "entries"} in range`;
    activeGuestsValue.textContent = String(activeGuestCount);
    activeGuestsSub.textContent = `${activeRows.length} active ${activeRows.length === 1 ? "visit" : "visits"} on premises`;
    checkedOutValue.textContent = String(checkedOutCount);
    logsCountLabel.textContent = `${totalRegistrations} ${totalRegistrations === 1 ? "entry" : "entries"}`;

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

  visitorLogsBody.addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-checkout-id]");
    if (!btn) return;
    const entryId = btn.getAttribute("data-checkout-id");
    if (!entryId) return;

    const nowIso = new Date().toISOString();
    const nowIst = formatIstTimestamp(nowIso);

    if (endpointUrl && endpointUrl.startsWith("https://")) {
      try {
        await fetch(endpointUrl, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ action: "checkout", entryId, token: getAdminSessionToken() })
        });
      } catch (_) {}
    }

    const updateList = (list) =>
      list.map((item) =>
        item.entryId === entryId && item.visitStatus !== "CHECKED_OUT"
          ? {
              ...item,
              visitStatus: "CHECKED_OUT",
              checkedOutAtIso: nowIso,
              checkOutIst: nowIst
            }
          : item
      );

    if (Array.isArray(remoteLogs)) {
      remoteLogs = updateList(remoteLogs);
    }
    saveLocalLogs(updateList(readLocalLogs()));
    renderAdminDashboard();
  });

  document.getElementById("refreshLogsBtn").addEventListener("click", refreshDashboardLogs);

  document.getElementById("exportCsvBtn").addEventListener("click", () => {
    const rows = getFilteredLogs();
    const headers = [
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
    const csvLines = [headers.join(",")].concat(
      rows.map((r) =>
        [
          r.entryId,
          r.visitorName,
          r.purpose,
          r.residentRoom,
          r.visitorCount,
          r.vehicleNumber || "",
          r.checkInIst || formatIstTimestamp(r.submittedAtIso),
          r.visitStatus === "CHECKED_OUT" ? r.checkOutIst || formatIstTimestamp(r.checkedOutAtIso) : "",
          r.visitStatus || "CHECKED_IN"
        ]
          .map((cell) => `"${String(sanitizeSpreadsheetText(cell)).replace(/"/g, '""')}"`)
          .join(",")
      )
    );
    const blob = new Blob([csvLines.join("\n")], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `pg_visitor_logs_${toIstDateKey(new Date())}.csv`;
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
    submitAlert.hidden = true;
    submitAlert.textContent = "";
  }

  function setError(id, msg) {
    const el = document.getElementById(id);
    if (el) el.textContent = msg;
  }

  function validateForm() {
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

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = validateForm();
    if (!payload) return;

    submitBtn.disabled = true;
    submitBtnText.textContent = "Recording Entry...";

    try {
      if (endpointUrl && endpointUrl.startsWith("https://")) {
        const res = await fetch(endpointUrl, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload)
        });
        if (!res.ok) {
          throw new Error("Server returned HTTP " + res.status);
        }
      }

      const existing = readLocalLogs();
      if (!existing.some((item) => item.requestId === payload.requestId)) {
        saveLocalLogs([payload].concat(existing));
      }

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

  document.getElementById("registerAnotherBtn").addEventListener("click", () => {
    form.reset();
    clearErrors();
    updateStepper(1);
    remarksCounter.textContent = "0/300";
    remarksLabel.innerHTML = 'Additional Remarks <span class="optional">(Optional)</span>';
    requestId = generateRequestId();
    successCard.hidden = true;
    formCard.hidden = false;
  });

  // Initialize Today date-range filter & explicit admin route (?view=admin / #admin)
  applyDatePreset("today");
  if (window.location.hash === "#admin" || params.get("view") === "admin") {
    switchView("admin");
  } else {
    switchView("checkin");
  }
})();
