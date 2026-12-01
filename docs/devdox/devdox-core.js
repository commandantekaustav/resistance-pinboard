const SESSION_KEY = "devdox_session_v1";

function b64ToBytes(b64) {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

export function esc(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

export async function unlockAndStore(teamId, password) {
  const res = await fetch("./data.enc.json", { cache: "no-store" });
  if (!res.ok) throw new Error("Encrypted bundle not found (data.enc.json).");
  const bundle = await res.json();

  const enc = new TextEncoder();
  const baseKey = await crypto.subtle.importKey(
    "raw",
    enc.encode(`${teamId.trim()}:${password}`),
    "PBKDF2",
    false,
    ["deriveKey"]
  );
  const aesKey = await crypto.subtle.deriveKey(
    { name: "PBKDF2", salt: b64ToBytes(bundle.salt), iterations: bundle.iter || 310000, hash: "SHA-256" },
    baseKey,
    { name: "AES-GCM", length: 256 },
    false,
    ["decrypt"]
  );
  const plainBuf = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv: b64ToBytes(bundle.iv) },
    aesKey,
    b64ToBytes(bundle.ct)
  );
  const data = JSON.parse(new TextDecoder().decode(plainBuf));
  sessionStorage.setItem(SESSION_KEY, JSON.stringify({ teamId: teamId.trim(), data }));
  return data;
}

export function requireSession(activePage) {
  const raw = sessionStorage.getItem(SESSION_KEY);
  if (!raw) {
    const next = encodeURIComponent(activePage || "index.html");
    window.location.replace(`./login.html?next=${next}`);
    return null;
  }
  const session = JSON.parse(raw);
  renderTopbar(activePage, session.teamId);
  return session.data;
}

export function renderTopbar(activePage, teamId) {
  const mount = document.getElementById("topbar");
  if (!mount) return;
  const links = [
    ["index.html", "Home"],
    ["issues.html", "Issues"],
    ["telemetry.html", "Telemetry"],
    ["logs.html", "Progress Log"],
  ];
  mount.innerHTML = `
    <div class="brand">DEVDOX · ${esc(teamId)}</div>
    <nav class="nav">
      ${links.map(([href, label]) => `<a href="./${href}" class="${activePage === href ? "active" : ""}">${label}</a>`).join("")}
      <button type="button" class="btn-ghost" id="devdox-logout">Sign out</button>
    </nav>
  `;
  document.getElementById("devdox-logout")?.addEventListener("click", () => {
    sessionStorage.removeItem(SESSION_KEY);
    window.location.replace("./login.html");
  });
}
