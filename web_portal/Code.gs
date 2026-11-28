/**
 * PG Visitor Register — Google Apps Script Backend (Google Sheets + Admin Feed + Daily Digest)
 *
 * Security & Concurrency:
 * - No visitor/resident login required on QR form doGet() / doPost() submissions.
 * - ?action=logs returns sanitized visitor & resident movement logs for the Admin Dashboard.
 * - Uses LockService.getScriptLock() for atomic writes, check-outs, returns & requestId deduplication.
 * - Server-generated Asia/Kolkata (IST) timestamps prevent clock tampering.
 * - Sanitizes values starting with =, +, -, @ against CSV/Sheets formula injection.
 */

const SHEET_LOG = "Visitor_Log";
const SHEET_RESIDENT_LOG = "Resident_Out_In";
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

  let residentSheet = ss.getSheetByName(SHEET_RESIDENT_LOG);
  if (!residentSheet) {
    residentSheet = ss.insertSheet(SHEET_RESIDENT_LOG);
    residentSheet.appendRow([
      "Entry ID",
      "Request ID",
      "Recorded Timestamp (IST)",
      "Student / Resident Name",
      "Room Number",
      "Personal / PG ID",
      "Mobile Number",
      "Purpose for Leaving",
      "Time Out (Scan IST)",
      "Time In (Scan IST)",
      "Expected Return Time",
      "Channel",
      "Status",
      "Returned Timestamp (IST)",
      "ISO Date (IST)"
    ]);
    residentSheet.setFrozenRows(1);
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
    .setTitle("Shri Ganesh Boys PG — Visitor & Resident QR Portal")
    .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.DEFAULT);
}

function fetchVisitorLogs() {
  setupSheets();
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = ss.getSheetByName(SHEET_LOG);
  const entries = (!sheet || sheet.getLastRow() < 2)
    ? []
    : sheet.getDataRange().getValues().slice(1)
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

  const resSheet = ss.getSheetByName(SHEET_RESIDENT_LOG);
  const residentEntries = (!resSheet || resSheet.getLastRow() < 2)
    ? []
    : resSheet.getDataRange().getValues().slice(1)
        .filter((r) => r[0])
        .map((r) => ({
          entryId: String(r[0] || ""),
          requestId: String(r[1] || ""),
          recordedAtIst: String(r[2] || ""),
          studentName: String(r[3] || ""),
          roomNumber: String(r[4] || ""),
          residentId: String(r[5] || ""),
          mobileNumber: String(r[6] || ""),
          purpose: String(r[7] || ""),
          timeOutIst: String(r[8] || ""),
          timeInIst: String(r[9] || ""),
          expectedReturnTime: String(r[10] || ""),
          submissionChannel: String(r[11] || "QR_WEB"),
          movementStatus: String(r[12] || "OUT"),
          returnedAtIst: String(r[13] || ""),
          dateKey: String(r[14] || "")
        }))
        .reverse();

  return { ok: true, entries, residentEntries };
}

function sanitizeCell(val) {
  const str = String(val || "").replace(/\s+/g, " ").trim();
  return /^[=+\-@]/.test(str) ? "'" + str : str;
}

function fetchLogsFromClient(token) {
  if (!isAuthorizedAdminRequest(token || "")) {
    return { ok: false, error: "Unauthorized admin access token." };
  }
  return fetchVisitorLogs();
}

function submitEntryFromClient(raw) {
  return processPostPayload(raw || {});
}

function checkOutFromClient(entryId, token) {
  return processPostPayload({ action: "checkout", entryId: entryId, token: token || "" });
}

function markReturnedFromClient(entryId, token) {
  return processPostPayload({ action: "markReturned", entryId: entryId, token: token || "" });
}

function doPost(e) {
  try {
    const raw = JSON.parse((e && e.postData && e.postData.contents) || "{}");
    return jsonResponse(processPostPayload(raw));
  } catch (err) {
    return jsonResponse({ ok: false, error: String(err) });
  }
}

function processPostPayload(raw) {
  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    setupSheets();

    if (raw.action === "checkout" && raw.entryId) {
      if (!isAuthorizedAdminRequest(raw.token || "")) {
        return { ok: false, error: "Unauthorized admin access token." };
      }
      const updated = markVisitorCheckedOutLocked(String(raw.entryId));
      return {
        ok: updated,
        entryId: String(raw.entryId),
        status: updated ? "CHECKED_OUT" : "NOT_FOUND"
      };
    }

    if (raw.action === "markReturned" && raw.entryId) {
      if (!isAuthorizedAdminRequest(raw.token || "")) {
        return { ok: false, error: "Unauthorized admin access token." };
      }
      const updated = markResidentReturnedLocked(String(raw.entryId));
      return {
        ok: updated,
        entryId: String(raw.entryId),
        status: updated ? "RETURNED" : "NOT_FOUND"
      };
    }

    const requestId = String(raw.requestId || "").trim();
    if (!requestId || requestId.length < 8 || requestId.length > 64) {
      return { ok: false, error: "Invalid requestId" };
    }

    const ss = SpreadsheetApp.getActiveSpreadsheet();
    const now = new Date();
    const serverTimestampIst = Utilities.formatDate(now, TIME_ZONE, "dd MMM yyyy, hh:mm a");
    const isoDateIst = Utilities.formatDate(now, TIME_ZONE, "yyyy-MM-dd");

    if (String(raw.entryType || "").toUpperCase() === "RESIDENT") {
      const resSheet = ss.getSheetByName(SHEET_RESIDENT_LOG);
      const existingResIds = resSheet.getRange(1, 2, Math.max(1, resSheet.getLastRow()), 1).getValues().flat();
      if (existingResIds.indexOf(requestId) !== -1) {
        return { ok: true, duplicatePrevented: true, entryId: raw.entryId || "" };
      }

      const studentName = sanitizeCell(raw.studentName);
      const roomNumber = sanitizeCell(raw.roomNumber);
      const residentId = sanitizeCell(raw.residentId);
      const mobileNumber = sanitizeCell(raw.mobileNumber);
      const purpose = sanitizeCell(raw.purpose);
      const timeOutIst = sanitizeCell(raw.timeOutIst || serverTimestampIst);
      const timeInIst = sanitizeCell(raw.timeInIst || serverTimestampIst);
      const expectedReturnTime = sanitizeCell(raw.expectedReturnTime);

      if (
        studentName.length < 2 ||
        !roomNumber ||
        residentId.length < 2 ||
        !mobileNumber ||
        !purpose ||
        !timeOutIst ||
        !timeInIst ||
        !expectedReturnTime
      ) {
        return { ok: false, error: "All resident movement fields are mandatory." };
      }

      const entryId = sanitizeCell(raw.entryId || ("PGR-" + requestId.replace(/-/g, "").slice(0, 8).toUpperCase()));
      resSheet.appendRow([
        entryId,
        requestId,
        serverTimestampIst,
        studentName,
        roomNumber,
        residentId,
        mobileNumber,
        purpose,
        timeOutIst,
        timeInIst,
        expectedReturnTime,
        sanitizeCell(raw.submissionChannel || "QR_WEB"),
        "OUT",
        "",
        isoDateIst
      ]);

      return {
        ok: true,
        entryId: entryId,
        recordedAtIst: serverTimestampIst,
        dateKey: isoDateIst
      };
    }

    const sheet = ss.getSheetByName(SHEET_LOG);
    const existingIds = sheet.getRange(1, 2, Math.max(1, sheet.getLastRow()), 1).getValues().flat();
    if (existingIds.indexOf(requestId) !== -1) {
      return { ok: true, duplicatePrevented: true, entryId: raw.entryId || "" };
    }

    const visitorName = sanitizeCell(raw.visitorName);
    const purpose = sanitizeCell(raw.purpose);
    const residentRoom = sanitizeCell(raw.residentRoom);
    if (visitorName.length < 2 || !purpose || !residentRoom) {
      return { ok: false, error: "Missing required visitor registration fields" };
    }

    const count = Math.min(20, Math.max(1, parseInt(raw.visitorCount || "1", 10) || 1));
    const entryId = sanitizeCell(raw.entryId || ("PGV-" + requestId.replace(/-/g, "").slice(0, 8).toUpperCase()));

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

    return {
      ok: true,
      entryId: entryId,
      recordedAtIst: serverTimestampIst,
      dateKey: isoDateIst
    };
  } catch (err) {
    return { ok: false, error: String(err) };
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

function markResidentReturnedLocked(entryId) {
  const sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(SHEET_RESIDENT_LOG);
  if (!sheet || sheet.getLastRow() < 2) return false;
  const rows = sheet.getDataRange().getValues();
  for (let i = 1; i < rows.length; i++) {
    if (rows[i][0] === entryId && rows[i][12] !== "RETURNED") {
      const returnTime = Utilities.formatDate(new Date(), TIME_ZONE, "dd MMM yyyy, hh:mm a");
      sheet.getRange(i + 1, 13).setValue("RETURNED");
      sheet.getRange(i + 1, 14).setValue(returnTime);
      return true;
    }
  }
  return false;
}

function jsonResponse(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
