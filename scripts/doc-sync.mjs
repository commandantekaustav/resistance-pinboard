#!/usr/bin/env node
/**
 * Offline, zero-token documentation sync for private/devdox-data.json
 * and encrypted team bundle docs/devdox/data.enc.json.
 *
 * Subcommands:
 *   node scripts/doc-sync.mjs sync-commit [HEAD] [--dry-run]
 *   node scripts/doc-sync.mjs log --tag TAG --title TITLE --desc DESC [--evidence EV] [--branch BR] [--commit HASH]
 *   node scripts/doc-sync.mjs issue --id ATS-010 --status RESOLVED [--evidence EV]
 *   node scripts/doc-sync.mjs issue-add --severity HIGH --area AREA --title TITLE --detail DETAIL [--evidence EV]
 *   node scripts/doc-sync.mjs encrypt
 *   node scripts/doc-sync.mjs decrypt
 */

import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import vm from "node:vm";
import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const DEFAULT_ROOT = path.resolve(__dirname, "..");
const PBKDF2_ITERS = 310000;

function parseArgs(argv) {
  const args = { _: [] };
  for (let i = 0; i < argv.length; i++) {
    const token = argv[i];
    if (token.startsWith("--")) {
      const key = token.slice(2);
      const next = argv[i + 1];
      if (!next || next.startsWith("--")) {
        args[key] = true;
      } else {
        args[key] = next;
        i++;
      }
    } else {
      args._.push(token);
    }
  }
  return args;
}

function loadEnv(rootDir) {
  const env = { ...process.env };
  const envPath = path.join(rootDir, ".env");
  if (!fs.existsSync(envPath)) return env;
  for (const line of fs.readFileSync(envPath, "utf8").split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith("#")) continue;
    const eq = trimmed.indexOf("=");
    if (eq === -1) continue;
    const k = trimmed.slice(0, eq).trim();
    const v = trimmed.slice(eq + 1).trim().replace(/^["']|["']$/g, "");
    if (!(k in env)) env[k] = v;
  }
  return env;
}

function getDevDoxCredentials(rootDir, args) {
  const env = loadEnv(rootDir);
  const teamId = String(args["team-id"] || env.DEVDOX_TEAM_ID || "").trim();
  const password = String(args.password || env.DEVDOX_PASSWORD || "");
  if (!teamId || !password) return null;
  return { teamId, password };
}

export function encryptPayload(dataObj, teamId, password) {
  const salt = crypto.randomBytes(16);
  const iv = crypto.randomBytes(12);
  const key = crypto.pbkdf2Sync(`${teamId.trim()}:${password}`, salt, PBKDF2_ITERS, 32, "sha256");
  const cipher = crypto.createCipheriv("aes-256-gcm", key, iv);
  const plaintext = Buffer.from(JSON.stringify(dataObj), "utf8");
  const encrypted = Buffer.concat([cipher.update(plaintext), cipher.final()]);
  const tag = cipher.getAuthTag();
  return {
    v: 1,
    alg: "PBKDF2-SHA256-AES-256-GCM",
    iter: PBKDF2_ITERS,
    salt: salt.toString("base64"),
    iv: iv.toString("base64"),
    ct: Buffer.concat([encrypted, tag]).toString("base64"),
  };
}

export function decryptPayload(bundle, teamId, password) {
  const salt = Buffer.from(bundle.salt, "base64");
  const iv = Buffer.from(bundle.iv, "base64");
  const raw = Buffer.from(bundle.ct, "base64");
  const encrypted = raw.subarray(0, raw.length - 16);
  const tag = raw.subarray(raw.length - 16);
  const key = crypto.pbkdf2Sync(`${teamId.trim()}:${password}`, salt, bundle.iter || PBKDF2_ITERS, 32, "sha256");
  const decipher = crypto.createDecipheriv("aes-256-gcm", key, iv);
  decipher.setAuthTag(tag);
  const decrypted = Buffer.concat([decipher.update(encrypted), decipher.final()]);
  return JSON.parse(decrypted.toString("utf8"));
}

function formatIstTimestamp(date = new Date()) {
  const istOffsetMs = 5.5 * 60 * 60 * 1000;
  const ist = new Date(date.getTime() + istOffsetMs);
  const yyyy = ist.getUTCFullYear();
  const mm = String(ist.getUTCMonth() + 1).padStart(2, "0");
  const dd = String(ist.getUTCDate()).padStart(2, "0");
  const hh = String(ist.getUTCHours()).padStart(2, "0");
  const min = String(ist.getUTCMinutes()).padStart(2, "0");
  const ss = String(ist.getUTCSeconds()).padStart(2, "0");
  return {
    iso: `${yyyy}-${mm}-${dd}T${hh}:${min}:${ss}+05:30`,
    formatted: `${yyyy}-${mm}-${dd} ${hh}:${min} IST`,
  };
}

export function extractArrayBlock(html, varName) {
  const marker = `const ${varName} = [`;
  const start = html.indexOf(marker);
  if (start === -1) throw new Error(`Could not find '${marker}'.`);
  const arrayStart = start + marker.length - 1;
  let depth = 0, inString = false, quote = "", escaped = false;
  for (let i = arrayStart; i < html.length; i++) {
    const ch = html[i];
    if (inString) {
      if (escaped) escaped = false;
      else if (ch === "\\") escaped = true;
      else if (ch === quote) inString = false;
      continue;
    }
    if (ch === '"' || ch === "'" || ch === "`") { inString = true; quote = ch; }
    else if (ch === "[") depth++;
    else if (ch === "]") {
      depth--;
      if (depth === 0) return vm.runInNewContext(`(${html.slice(arrayStart, i + 1)})`, {});
    }
  }
  throw new Error(`Unclosed array for '${varName}'.`);
}

function readCanonicalData(dataFile) {
  if (!fs.existsSync(dataFile)) return { issues: [], logs: [] };
  const parsed = JSON.parse(fs.readFileSync(dataFile, "utf8"));
  return {
    issues: Array.isArray(parsed.issues) ? parsed.issues : [],
    logs: Array.isArray(parsed.logs) ? parsed.logs : [],
  };
}

function writeCanonicalAndBundle(rootDir, dataFile, encFile, data, args, dryRun) {
  if (!dryRun) {
    fs.mkdirSync(path.dirname(dataFile), { recursive: true });
    fs.writeFileSync(dataFile, JSON.stringify(data, null, 2) + "\n", "utf8");
  }
  const creds = getDevDoxCredentials(rootDir, args);
  let encrypted = false;
  if (creds && encFile) {
    const bundle = encryptPayload(data, creds.teamId, creds.password);
    if (!dryRun) {
      fs.mkdirSync(path.dirname(encFile), { recursive: true });
      fs.writeFileSync(encFile, JSON.stringify(bundle, null, 2) + "\n", "utf8");
    }
    encrypted = true;
  }
  return { encrypted };
}

function nextId(items, prefix) {
  let max = 0;
  for (const item of items) {
    const m = String(item.id || "").match(new RegExp(`^${prefix}-(\\d+)$`));
    if (m) max = Math.max(max, Number(m[1]));
  }
  return `${prefix}-${String(max + 1).padStart(3, "0")}`;
}

function inferTag(subject, files) {
  const lower = subject.toLowerCase();
  const joined = files.join(" ").toLowerCase();
  if (lower.includes("release") || lower.includes("bump")) return "RELEASE";
  if (lower.includes("auth") || joined.includes("authmanager")) return "AUTH";
  if (joined.includes("firestore.rules") || joined.includes("firestore.test")) return "FIRESTORE";
  if (lower.includes("rbac") || lower.includes("permission") || lower.includes("role")) return "RBAC";
  if (joined.includes("src/test/") || lower.startsWith("test")) return "TEST";
  if (joined.includes("ui/screens/") || joined.includes("ui/components/") || joined.includes("mainactivity") || joined.includes("docs/devdox/")) return "UI/UX";
  if (lower.startsWith("docs")) return "DOCS";
  return "MAINT";
}

function git(root, ...args) {
  return execFileSync("git", args, { cwd: root, encoding: "utf8" }).trim();
}

export function runDocSync(argv, rootDir = DEFAULT_ROOT) {
  const args = parseArgs(argv);
  const cmd = args._[0];
  const dryRun = Boolean(args["dry-run"]);
  const dataFile = args["data-file"] || path.join(rootDir, "private", "devdox-data.json");
  const encFile = args["enc-file"] === false ? null : (args["enc-file"] || path.join(rootDir, "docs", "devdox", "data.enc.json"));

  if (cmd === "migrate-html") {
    const trackerHtml = fs.readFileSync(path.join(rootDir, "private", "atisa-issue-tracker.html"), "utf8");
    const logHtml = fs.readFileSync(path.join(rootDir, "private", "progress-log.html"), "utf8");
    const data = {
      issues: extractArrayBlock(trackerHtml, "ISSUES"),
      logs: extractArrayBlock(logHtml, "LOGS"),
    };
    const { encrypted } = writeCanonicalAndBundle(rootDir, dataFile, encFile, data, args, dryRun);
    return { ok: true, issues: data.issues.length, logs: data.logs.length, encrypted, dryRun };
  }

  if (cmd === "encrypt") {
    const creds = getDevDoxCredentials(rootDir, args);
    if (!creds) throw new Error("Set DEVDOX_TEAM_ID and DEVDOX_PASSWORD in .env or env vars.");
    const data = readCanonicalData(dataFile);
    const { encrypted } = writeCanonicalAndBundle(rootDir, dataFile, encFile, data, args, dryRun);
    return { ok: true, issues: data.issues.length, logs: data.logs.length, encrypted, dryRun };
  }

  if (cmd === "decrypt") {
    const creds = getDevDoxCredentials(rootDir, args);
    if (!creds) throw new Error("Set DEVDOX_TEAM_ID and DEVDOX_PASSWORD in .env or env vars.");
    const bundle = JSON.parse(fs.readFileSync(encFile, "utf8"));
    const data = decryptPayload(bundle, creds.teamId, creds.password);
    if (!dryRun) {
      fs.mkdirSync(path.dirname(dataFile), { recursive: true });
      fs.writeFileSync(dataFile, JSON.stringify(data, null, 2) + "\n", "utf8");
    }
    return { ok: true, issues: data.issues.length, logs: data.logs.length, dryRun };
  }

  if (cmd === "log") {
    const data = readCanonicalData(dataFile);
    const { iso, formatted } = formatIstTimestamp();
    const branch = args.branch || (() => {
      try { return git(rootDir, "rev-parse", "--abbrev-ref", "HEAD"); } catch { return "unknown"; }
    })();
    const id = nextId(data.logs, "LOG");
    data.logs = [
      {
        id,
        timestamp: iso,
        formattedTime: formatted,
        tag: String(args.tag || "MAINT").toUpperCase(),
        branch,
        commit: String(args.commit || "HEAD (uncommitted)"),
        title: String(args.title || "Milestone update"),
        description: String(args.desc || ""),
        evidence: String(args.evidence || "Recorded via scripts/doc-sync.mjs"),
      },
      ...data.logs,
    ];
    const { encrypted } = writeCanonicalAndBundle(rootDir, dataFile, encFile, data, args, dryRun);
    return { ok: true, id, encrypted, dryRun };
  }

  if (cmd === "issue") {
    const targetId = String(args.id || "").toUpperCase();
    if (!targetId) throw new Error("Missing --id ATS-XXX");
    const data = readCanonicalData(dataFile);
    let found = false;
    data.issues = data.issues.map((item) => {
      if (item.id !== targetId) return item;
      found = true;
      return {
        ...item,
        status: args.status ? String(args.status).toUpperCase() : item.status,
        evidence: args.evidence ? String(args.evidence) : item.evidence,
      };
    });
    if (!found) throw new Error(`Issue ${targetId} not found.`);
    const { encrypted } = writeCanonicalAndBundle(rootDir, dataFile, encFile, data, args, dryRun);
    return { ok: true, id: targetId, encrypted, dryRun };
  }

  if (cmd === "issue-add") {
    const data = readCanonicalData(dataFile);
    const id = nextId(data.issues, "ATS");
    data.issues = [
      ...data.issues,
      {
        id,
        status: String(args.status || "OPEN").toUpperCase(),
        severity: String(args.severity || "MEDIUM").toUpperCase(),
        area: String(args.area || "General"),
        title: String(args.title || "Untitled issue"),
        detail: String(args.detail || ""),
        evidence: String(args.evidence || "Logged via scripts/doc-sync.mjs"),
      },
    ];
    const { encrypted } = writeCanonicalAndBundle(rootDir, dataFile, encFile, data, args, dryRun);
    return { ok: true, id, encrypted, dryRun };
  }

  if (cmd === "sync-commit") {
    const ref = args._[1] || "HEAD";
    const meta = git(rootDir, "show", "--no-patch", "--format=%H%n%h%n%s%n%b%n---END---", ref);
    const [fullHash, shortHash, subject, ...rest] = meta.split("\n");
    const body = rest.join("\n").replace(/\n?---END---\s*$/, "").trim();
    if (`${subject}\n${body}`.includes("[skip-doc]")) {
      return { ok: true, skipped: "skip-doc marker" };
    }
    const filesRaw = git(rootDir, "diff-tree", "--no-commit-id", "--name-only", "-r", ref);
    const files = filesRaw ? filesRaw.split(/\r?\n/).filter(Boolean) : [];
    const significantFiles = files.filter((f) => !f.startsWith("private/") && f !== "scripts/doc-sync.mjs" && f !== "docs/devdox/data.enc.json");
    if (significantFiles.length === 0) {
      return { ok: true, skipped: "no non-private files changed" };
    }

    const branch = git(rootDir, "rev-parse", "--abbrev-ref", "HEAD");
    const { iso, formatted } = formatIstTimestamp();
    const tag = inferTag(subject, significantFiles);
    const data = readCanonicalData(dataFile);

    let logUpdated = false;
    if (!data.logs.some((l) => l.commit === shortHash || String(l.evidence).includes(shortHash))) {
      data.logs = [
        {
          id: nextId(data.logs, "LOG"),
          timestamp: iso,
          formattedTime: formatted,
          tag,
          branch,
          commit: shortHash,
          title: subject,
          description: body || `Updated ${significantFiles.slice(0, 6).join(", ")}${significantFiles.length > 6 ? ` (+${significantFiles.length - 6} more)` : ""}.`,
          evidence: `git commit ${fullHash} | Files: ${significantFiles.slice(0, 5).join(", ")}`,
        },
        ...data.logs,
      ];
      logUpdated = true;
    }

    const issueIds = [...new Set((`${subject}\n${body}`).match(/ATS-\d{3,}/gi) || [])].map((s) => s.toUpperCase());
    const resolvedIssues = [];
    if (issueIds.length > 0) {
      data.issues = data.issues.map((item) => {
        if (!issueIds.includes(item.id)) return item;
        resolvedIssues.push(item.id);
        return {
          ...item,
          status: "RESOLVED",
          evidence: `Resolved in commit ${shortHash}: ${subject}`,
        };
      });
    }

    const { encrypted } = writeCanonicalAndBundle(rootDir, dataFile, encFile, data, args, dryRun);
    return { ok: true, commit: shortHash, logUpdated, resolvedIssues, encrypted, dryRun };
  }

  throw new Error(`Unknown command '${cmd}'.`);
}

if (process.argv[1] && path.resolve(process.argv[1]) === path.resolve(fileURLToPath(import.meta.url))) {
  try {
    const out = runDocSync(process.argv.slice(2));
    console.log(JSON.stringify(out, null, 2));
  } catch (err) {
    console.error(err.message);
    process.exit(1);
  }
}
