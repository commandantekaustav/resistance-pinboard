/* Atisa OS — Precision Architectural 3D Lamp & Orbital Horizon (Three.js)
 * Honors prefers-reduced-motion for neurodivergent sensory comfort.
 */
(function () {
  const canvas = document.getElementById("atisa-3d-canvas");
  if (!canvas || typeof THREE === "undefined") return;

  const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));

  const scene = new THREE.Scene();
  const camera = new THREE.PerspectiveCamera(42, 1, 0.1, 100);
  camera.position.set(0, 0.35, 5.4);

  const root = new THREE.Group();
  scene.add(root);

  // Subtle architectural lighting
  const keyLight = new THREE.DirectionalLight(0x2dd4bf, 1.35);
  keyLight.position.set(4, 5, 4);
  scene.add(keyLight);

  const warmLight = new THREE.PointLight(0xf59e0b, 1.6, 12);
  warmLight.position.set(-2.5, -1.5, 2.5);
  scene.add(warmLight);

  scene.add(new THREE.AmbientLight(0x93a0ae, 0.45));

  // Core: Faceted Octahedral Lamp (Bodhipathapradipa — Lamp for the Path)
  const coreGeo = new THREE.OctahedronGeometry(1.05, 0);
  const coreMat = new THREE.MeshStandardMaterial({
    color: 0x12171e,
    metalness: 0.55,
    roughness: 0.25,
    emissive: 0x0f3b37,
    emissiveIntensity: 0.55,
    flatShading: true,
  });
  const coreMesh = new THREE.Mesh(coreGeo, coreMat);
  root.add(coreMesh);

  // Crisp 1px architectural wireframe overlay on the core
  const edgeGeo = new THREE.EdgesGeometry(coreGeo);
  const edgeMat = new THREE.LineBasicMaterial({ color: 0x2dd4bf, transparent: true, opacity: 0.9 });
  const coreEdges = new THREE.LineSegments(edgeGeo, edgeMat);
  coreMesh.add(coreEdges);

  // Inner warm lamp filament octahedron
  const innerGeo = new THREE.OctahedronGeometry(0.42, 0);
  const innerMat = new THREE.MeshBasicMaterial({ color: 0xf59e0b, wireframe: true, transparent: true, opacity: 0.85 });
  const innerMesh = new THREE.Mesh(innerGeo, innerMat);
  root.add(innerMesh);

  // Three Precision Orbital Rings: Execution (Teal), Runway (Amber), Compliance (Indigo)
  function createRing(radius, color, tiltX, tiltZ) {
    const geo = new THREE.TorusGeometry(radius, 0.014, 12, 96);
    const mat = new THREE.MeshBasicMaterial({ color, transparent: true, opacity: 0.6 });
    const mesh = new THREE.Mesh(geo, mat);
    mesh.rotation.x = tiltX;
    mesh.rotation.z = tiltZ;
    return mesh;
  }

  const ringExecution = createRing(1.65, 0x2dd4bf, Math.PI * 0.36, 0.25);
  const ringRunway = createRing(2.05, 0xf59e0b, Math.PI * 0.58, -0.45);
  const ringCompliance = createRing(2.42, 0x818cf8, Math.PI * 0.22, 0.85);
  root.add(ringExecution, ringRunway, ringCompliance);

  // Subtle spatial coordinate ticks (zero noisy particle spam)
  const tickCount = 60;
  const positions = new Float32Array(tickCount * 3);
  for (let i = 0; i < tickCount; i++) {
    const theta = (i / tickCount) * Math.PI * 2;
    const r = 2.65 + (i % 3) * 0.25;
    positions[i * 3] = Math.cos(theta) * r;
    positions[i * 3 + 1] = ((i % 5) - 2) * 0.38;
    positions[i * 3 + 2] = Math.sin(theta) * r;
  }
  const ptsGeo = new THREE.BufferGeometry();
  ptsGeo.setAttribute("position", new THREE.BufferAttribute(positions, 3));
  const ptsMat = new THREE.PointsMaterial({ color: 0x93a0ae, size: 0.032, transparent: true, opacity: 0.5 });
  const points = new THREE.Points(ptsGeo, ptsMat);
  root.add(points);

  let targetX = 0;
  let targetY = 0;
  if (!reducedMotion) {
    window.addEventListener(
      "pointermove",
      (e) => {
        targetX = (e.clientX / window.innerWidth - 0.5) * 0.45;
        targetY = (e.clientY / window.innerHeight - 0.5) * 0.35;
      },
      { passive: true }
    );
  }

  function resize() {
    const rect = canvas.parentElement.getBoundingClientRect();
    const w = Math.max(1, rect.width);
    const h = Math.max(1, rect.height);
    renderer.setSize(w, h, false);
    camera.aspect = w / h;
    camera.updateProjectionMatrix();
  }

  resize();
  window.addEventListener("resize", resize);

  if (reducedMotion) {
    coreMesh.rotation.set(0.35, 0.65, 0);
    renderer.render(scene, camera);
    return;
  }

  function animate() {
    requestAnimationFrame(animate);
    coreMesh.rotation.y += 0.0045;
    coreMesh.rotation.x += 0.0018;
    innerMesh.rotation.y -= 0.008;
    ringExecution.rotation.z += 0.0025;
    ringRunway.rotation.z -= 0.0018;
    ringCompliance.rotation.y += 0.0014;
    points.rotation.y += 0.0008;

    root.rotation.y += (targetX - root.rotation.y) * 0.04;
    root.rotation.x += (targetY - root.rotation.x) * 0.04;

    renderer.render(scene, camera);
  }

  animate();
})();

/* Interactive 2-Minute Ignition Micro-Start Demo */
(function () {
  const startBtn = document.getElementById("demo-ignition-btn");
  const resetBtn = document.getElementById("demo-reset-btn");
  const clockEl = document.getElementById("demo-clock");
  const barEl = document.getElementById("demo-horizon-fill");
  const statusEl = document.getElementById("demo-status");
  if (!startBtn || !clockEl || !barEl) return;

  const TOTAL = 120;
  let remaining = TOTAL;
  let timer = null;

  function render() {
    const m = String(Math.floor(remaining / 60)).padStart(2, "0");
    const s = String(remaining % 60).padStart(2, "0");
    clockEl.textContent = `${m}:${s}`;
    const frac = remaining / TOTAL;
    barEl.style.width = `${Math.max(0, frac * 100)}%`;
    barEl.style.backgroundColor = frac >= 0.45 ? "#2dd4bf" : frac >= 0.2 ? "#f59e0b" : "#fb923c";
  }

  startBtn.addEventListener("click", () => {
    if (timer) {
      clearInterval(timer);
      timer = null;
      startBtn.textContent = startBtn.dataset.resumeLabel || "Resume 2m Start";
      return;
    }
    startBtn.textContent = startBtn.dataset.pauseLabel || "Pause";
    if (statusEl) statusEl.textContent = statusEl.dataset.runningText || "IGNITION ACTIVE";
    timer = setInterval(() => {
      remaining = Math.max(0, remaining - 1);
      render();
      if (remaining === 0) {
        clearInterval(timer);
        timer = null;
        startBtn.textContent = startBtn.dataset.startLabel || "Start 2m Ignition";
        if (statusEl) statusEl.textContent = statusEl.dataset.doneText || "MOMENTUM +1";
      }
    }, 1000);
  });

  if (resetBtn) {
    resetBtn.addEventListener("click", () => {
      if (timer) {
        clearInterval(timer);
        timer = null;
      }
      remaining = TOTAL;
      render();
      startBtn.textContent = startBtn.dataset.startLabel || "Start 2m Ignition";
      if (statusEl) statusEl.textContent = statusEl.dataset.idleText || "READY";
    });
  }

  render();
})();
