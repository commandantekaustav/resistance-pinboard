#!/usr/bin/env node
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
execFileSync("git", ["config", "core.hooksPath", ".githooks"], { cwd: root, stdio: "inherit" });

const hookPath = path.join(root, ".githooks", "post-commit");
if (process.platform !== "win32" && fs.existsSync(hookPath)) {
  fs.chmodSync(hookPath, 0o755);
}
console.log("Installed Git hooks path -> .githooks");
