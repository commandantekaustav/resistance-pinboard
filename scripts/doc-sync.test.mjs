import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { decryptPayload, encryptPayload, runDocSync } from "./doc-sync.mjs";

function makeTempFixture() {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "atisa-devdox-"));
  const dataFile = path.join(dir, "devdox-data.json");
  const encFile = path.join(dir, "data.enc.json");
  fs.writeFileSync(
    dataFile,
    JSON.stringify(
      {
        issues: [
          {
            id: "ATS-001",
            status: "OPEN",
            severity: "HIGH",
            area: "RBAC",
            title: "Restrict task completion",
            detail: "Detail",
            evidence: "Pending",
          },
        ],
        logs: [
          {
            id: "LOG-001",
            timestamp: "2026-11-29T21:30:00+05:30",
            formattedTime: "2026-11-29 21:30 IST",
            tag: "SETUP",
            branch: "main",
            commit: "abc1234",
            title: "Initial log",
            description: "Init",
            evidence: "git",
          },
        ],
      },
      null,
      2
    ),
    "utf8"
  );
  return { dir, dataFile, encFile };
}

test("log, issue, and issue-add retain existing entries and encrypt bundle", () => {
  const { dataFile, encFile } = makeTempFixture();
  const resLog = runDocSync([
    "log",
    "--data-file", dataFile,
    "--enc-file", encFile,
    "--team-id", "atisa-team",
    "--password", "s3cr3t-pass",
    "--tag", "RBAC",
    "--title", "Add permission check",
    "--desc", "Enforced owner/assignee rule",
    "--evidence", "ProjectPermissionTest",
    "--branch", "main",
    "--commit", "def5678",
  ]);
  assert.equal(resLog.id, "LOG-002");
  assert.equal(resLog.encrypted, true);

  runDocSync([
    "issue",
    "--data-file", dataFile,
    "--enc-file", encFile,
    "--team-id", "atisa-team",
    "--password", "s3cr3t-pass",
    "--id", "ATS-001",
    "--status", "RESOLVED",
    "--evidence", "Fixed in PR #12",
  ]);

  const resAdd = runDocSync([
    "issue-add",
    "--data-file", dataFile,
    "--enc-file", encFile,
    "--team-id", "atisa-team",
    "--password", "s3cr3t-pass",
    "--severity", "LOW",
    "--area", "UI/UX",
    "--title", "Polish spacing",
    "--detail", "Adjust padding",
  ]);
  assert.equal(resAdd.id, "ATS-002");

  const saved = JSON.parse(fs.readFileSync(dataFile, "utf8"));
  assert.equal(saved.logs.length, 2);
  assert.equal(saved.issues.length, 2);
  assert.equal(saved.issues[0].status, "RESOLVED");

  const bundle = JSON.parse(fs.readFileSync(encFile, "utf8"));
  const decrypted = decryptPayload(bundle, "atisa-team", "s3cr3t-pass");
  assert.equal(decrypted.logs.length, 2);
  assert.equal(decrypted.issues.length, 2);
  assert.throws(() => decryptPayload(bundle, "atisa-team", "wrong-pass"));
});

test("encryptPayload / decryptPayload round-trips arbitrary UTF-8 data", () => {
  const sample = { issues: [{ title: "₹0 runway & অতীশ" }], logs: [] };
  const bundle = encryptPayload(sample, "team-1", "pass-1");
  const out = decryptPayload(bundle, "team-1", "pass-1");
  assert.deepEqual(out, sample);
});
