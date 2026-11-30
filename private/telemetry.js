// telemetry.js – adds three live panels to atisa-issue-tracker.html
// Panel 1: Hotfix Burn‑down & Severity breakdown (from local ISSUES array)
function renderHotfixChart() {
  const highOpen = ISSUES.filter(i => i.status === "OPEN" && i.severity === "HIGH");
  const mediumOpen = ISSUES.filter(i => i.status === "OPEN" && i.severity === "MEDIUM");
  const lowOpen = ISSUES.filter(i => i.status === "OPEN" && i.severity === "LOW");
  const ctx = document.getElementById('chart-burn').getContext('2d');
  new Chart(ctx, {
    type: 'doughnut',
    data: {
      labels: ['High', 'Medium', 'Low'],
      datasets: [{
        data: [highOpen.length, mediumOpen.length, lowOpen.length],
        backgroundColor: ['#fb923c', '#f59e0b', '#2dd4bf']
      }]
    },
    options: { plugins: { title: { display: true, text: 'Hotfix Open by Severity' } } }
  });
}

// Panel 2: GitHub Release & Commit pulse (public API, unauthenticated)
async function renderGitHubChart() {
  const repo = 'commandantekaustav/resistance-pinboard';
  try {
    const commitsResp = await fetch(`https://api.github.com/repos/${repo}/commits?per_page=30`);
    const commits = await commitsResp.json();
    const dates = commits.map(c => new Date(c.commit.author.date).toLocaleDateString());
    const counts = {};
    dates.forEach(d => counts[d] = (counts[d] || 0) + 1);
    const labels = Object.keys(counts);
    const data = Object.values(counts);
    const ctx = document.getElementById('chart-github').getContext('2d');
    new Chart(ctx, {
      type: 'bar',
      data: { labels, datasets: [{ label: 'Commits per Day', data, backgroundColor: '#2dd4bf' }] },
      options: { plugins: { title: { display: true, text: 'Recent GitHub Commits' } }, scales: { x: { display: false } } }
    });
    // latest release badge
    const releaseResp = await fetch(`https://api.github.com/repos/${repo}/releases/latest`);
    const release = await releaseResp.json();
    const releaseDiv = document.createElement('div');
    releaseDiv.style.fontFamily = 'var(--mono)';
    releaseDiv.textContent = `Latest Release: ${release.name || release.tag_name}`;
    document.querySelector('.wrap[style]').appendChild(releaseDiv);
  } catch (e) {
    console.warn('GitHub telemetry error', e);
  }
}

// Panel 3: Firestore live snapshot (requires telemetry-config.js with firebaseConfig)
function initFirestoreTelemetry() {
  if (typeof firebaseConfig === 'undefined') { console.warn('telemetry-config.js missing'); return; }
  firebase.initializeApp(firebaseConfig);
  const db = firebase.firestore();
  const totals = { projects: 0, open: 0, completed: 0, brainDumps: 0 };
  db.collection('projects').onSnapshot(snap => {
    totals.projects = snap.size;
    updateFirestoreChart();
  });
  db.collection('tasks').onSnapshot(snap => {
    let open = 0, completed = 0;
    snap.forEach(doc => {
      const data = doc.data();
      if (data.status === 'OPEN') open++; else if (data.status === 'COMPLETED') completed++;
    });
    totals.open = open; totals.completed = completed;
    updateFirestoreChart();
  });
  db.collection('brain_dumps').onSnapshot(snap => {
    totals.brainDumps = snap.size;
    updateFirestoreChart();
  });
  function updateFirestoreChart() {
    const ctx = document.getElementById('chart-firestore').getContext('2d');
    if (window.firestoreChart) window.firestoreChart.destroy();
    window.firestoreChart = new Chart(ctx, {
      type: 'bar',
      data: {
        labels: ['Projects', 'Open Tasks', 'Completed Tasks', 'Brain Dumps'],
        datasets: [{ data: [totals.projects, totals.open, totals.completed, totals.brainDumps], backgroundColor: ['#2dd4bf', '#fb923c', '#f59e0b', '#2dd4bf'] }]
      },
      options: { plugins: { title: { display: true, text: 'Firestore Live Metrics' } } }
    });
  }
}

// Initialize all panels after DOM ready
document.addEventListener('DOMContentLoaded', () => {
  renderHotfixChart();
  renderGitHubChart();
  initFirestoreTelemetry();
});
