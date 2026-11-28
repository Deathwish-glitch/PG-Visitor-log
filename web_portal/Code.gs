/**
 * PG Visitor Register — Google Apps Script Backend (Google Sheets + Admin Feed + Daily Digest)
 *
 * Security & Concurrency:
 * - No visitor login required on QR form doGet() / doPost() submissions.
 * - ?action=logs returns sanitized visitor log rows for the Admin Dashboard.
 * - Uses LockService.getScriptLock() for atomic writes, check-outs & requestId deduplication.
 * - Server-generated Asia/Kolkata (IST) timestamps prevent visitor clock tampering.
 * - Sanitizes values starting with =, +, -, @ against CSV/Sheets formula injection.
 */

const SHEET_LOG = "Visitor_Log";
const SHEET_SETTINGS = "Settings";
const TIME_ZONE = "Asia/Kolkata";

function setupSheets() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  let logSheet = ss.getSheetByName(SHEET_LOG);
  if (!logSheet) {
    logSheet = ss.insertSheet(SHEET_LOG);
    logSheet.appendRow([
      "Entry ID",
      "Request ID",
      "Check-In Timestamp (IST)",
      "Visitor Name",
      "Purpose of Visit",
      "Resident / Room",
      "Mobile Number",
      "Visitor Count",
      "Vehicle Number",
      "Remarks",
      "Channel",
      "Status",
      "Check-Out Timestamp (IST)",
      "ISO Date (IST)"
    ]);
    logSheet.setFrozenRows(1);
  }

  let settingsSheet = ss.getSheetByName(SHEET_SETTINGS);
  if (!settingsSheet) {
    settingsSheet = ss.insertSheet(SHEET_SETTINGS);
    settingsSheet.appendRow(["Key", "Value"]);
    settingsSheet.appendRow(["pgName", "Shri Ganesh Boys PG"]);
    settingsSheet.appendRow(["ownerEmails", ""]);
    settingsSheet.appendRow(["dailySummaryTime", "21:00"]);
    settingsSheet.appendRow(["dailyEmailEnabled", "true"]);
    settingsSheet.appendRow(["sendSummaryWhenNoVisitors", "true"]);
  }
}

function isAuthorizedAdminRequest(providedToken) {
  const configuredToken = PropertiesService.getScriptProperties().getProperty("ADMIN_ACCESS_TOKEN");
  if (!configuredToken || !configuredToken.trim()) {
    return true;
  }
  return String(providedToken || "").trim() === configuredToken.trim();
}

function doGet(e) {
  const action = (e && e.parameter && e.parameter.action) || "";
  if (action === "logs") {
    const token = (e && e.parameter && e.parameter.token) || "";
    if (!isAuthorizedAdminRequest(token)) {
      return jsonResponse({ ok: false, error: "Unauthorized admin access token." });
    }
    return jsonResponse(fetchVisitorLogs());
  }
  return HtmlService.createHtmlOutputFromFile("index")
    .setTitle("PG Visitor Register — Portal & Admin Dashboard")
    .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.DEFAULT);
}

function fetchVisitorLogs() {
  setupSheets();
  const sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(SHEET_LOG);
  if (!sheet || sheet.getLastRow() < 2) {
    return { ok: true, entries: [] };
  }
  const rows = sheet.getDataRange().getValues().slice(1);
  const entries = rows
    .filter((r) => r[0])
    .map((r) => ({
      entryId: String(r[0] || ""),
      requestId: String(r[1] || ""),
      checkInIst: String(r[2] || ""),
      visitorName: String(r[3] || ""),
      purpose: String(r[4] || ""),
      residentRoom: String(r[5] || ""),
      visitorCount: Number(r[7]) || 1,
      vehicleNumber: String(r[8] || ""),
      submissionChannel: String(r[10] || "WEB"),
      visitStatus: String(r[11] || "CHECKED_IN"),
      checkOutIst: String(r[12] || ""),
      dateKey: String(r[13] || "")
    }))
    .reverse();
  return { ok: true, entries };
}

function sanitizeCell(val) {
  const str = String(val || "").replace(/\s+/g, " ").trim();
  return /^[=+\-@]/.test(str) ? "'" + str : str;
}

function doPost(e) {
  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    setupSheets();
    const raw = JSON.parse((e && e.postData && e.postData.contents) || "{}");

    if (raw.action === "checkout" && raw.entryId) {
      if (!isAuthorizedAdminRequest(raw.token || "")) {
        return jsonResponse({ ok: false, error: "Unauthorized admin access token." });
      }
      const updated = markVisitorCheckedOutLocked(String(raw.entryId));
      return jsonResponse({
        ok: updated,
        entryId: String(raw.entryId),
        status: updated ? "CHECKED_OUT" : "NOT_FOUND"
      });
    }

    const requestId = String(raw.requestId || "").trim();
    if (!requestId || requestId.length < 8 || requestId.length > 64) {
      return jsonResponse({ ok: false, error: "Invalid requestId" });
    }

    const ss = SpreadsheetApp.getActiveSpreadsheet();
    const sheet = ss.getSheetByName(SHEET_LOG);
    const existingIds = sheet.getRange(1, 2, Math.max(1, sheet.getLastRow()), 1).getValues().flat();
    if (existingIds.indexOf(requestId) !== -1) {
      return jsonResponse({ ok: true, duplicatePrevented: true, entryId: raw.entryId || "" });
    }

    const visitorName = sanitizeCell(raw.visitorName);
    const purpose = sanitizeCell(raw.purpose);
    const residentRoom = sanitizeCell(raw.residentRoom);
    if (visitorName.length < 2 || !purpose || !residentRoom) {
      return jsonResponse({ ok: false, error: "Missing required visitor registration fields" });
    }

    const now = new Date();
    const count = Math.min(20, Math.max(1, parseInt(raw.visitorCount || "1", 10) || 1));
    const entryId = sanitizeCell(raw.entryId || ("PGV-" + requestId.replace(/-/g, "").slice(0, 8).toUpperCase()));
    const serverTimestampIst = Utilities.formatDate(now, TIME_ZONE, "dd MMM yyyy, hh:mm a");
    const isoDateIst = Utilities.formatDate(now, TIME_ZONE, "yyyy-MM-dd");

    sheet.appendRow([
      entryId,
      requestId,
      serverTimestampIst,
      visitorName,
      purpose,
      residentRoom,
      sanitizeCell(raw.mobileNumber || ""),
      count,
      sanitizeCell(raw.vehicleNumber || ""),
      sanitizeCell(raw.remarks || ""),
      sanitizeCell(raw.submissionChannel || "WEB"),
      "CHECKED_IN",
      "",
      isoDateIst
    ]);

    return jsonResponse({
      ok: true,
      entryId: entryId,
      recordedAtIst: serverTimestampIst,
      dateKey: isoDateIst
    });
  } catch (err) {
    return jsonResponse({ ok: false, error: String(err) });
  } finally {
    lock.releaseLock();
  }
}

function markVisitorCheckedOutLocked(entryId) {
  const sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(SHEET_LOG);
  if (!sheet || sheet.getLastRow() < 2) return false;
  const rows = sheet.getDataRange().getValues();
  for (let i = 1; i < rows.length; i++) {
    if (rows[i][0] === entryId && rows[i][11] !== "CHECKED_OUT") {
      const outTime = Utilities.formatDate(new Date(), TIME_ZONE, "dd MMM yyyy, hh:mm a");
      sheet.getRange(i + 1, 12).setValue("CHECKED_OUT");
      sheet.getRange(i + 1, 13).setValue(outTime);
      return true;
    }
  }
  return false;
}

function jsonResponse(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
