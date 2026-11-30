# Atisa Issue Tracker – Public Telemetry Visualizer

This folder contains a **static HTML dashboard** (`atisa-issue-tracker.html`) that visualises live issue‑tracker data using Chart.js, the GitHub REST API and a Firestore onSnapshot listener.

## Publishing options

1. **GitHub Pages** (recommended for a public URL)
   ```bash
   # Ensure you are on a clean branch (e.g., telemetry-documentation)
   git add private/atisa-issue-tracker.html private/telemetry.js private/telemetry-config.example.js private/README.md
   git commit -m "Add public telemetry tracker UI"
   # Push to a gh‑pages branch (creates it if missing)
   git push origin HEAD:gh-pages
   ```
   After the push, GitHub will serve the file at `https://<USERNAME>.github.io/<REPO>/private/atisa-issue-tracker.html`.

2. **Local static server** (quick testing or internal use)
   ```bash
   cd private
   python -m http.server 8000   # or `npx http-server`
   # Open http://localhost:8000/atisa-issue-tracker.html in a browser
   ```

## Important reminder
- The real Firebase config lives in `private/telemetry-config.js`. **It is git‑ignored** and never committed. The example file (`telemetry-config.example.js`) contains only placeholder values.
- Keep `private/telemetry-config.js` out of the public repo to avoid exposing credentials.

## Mobile‑first design
- The dashboard uses CSS grid with media queries (`@media (max-width:720px)`) to collapse the KPI cards to two columns on small screens and stack them on very narrow viewports.
- KPI cards now show a bright solved/total label in the top‑left corner (e.g., `8/21`).

Feel free to adjust the layout or add additional telemetry panels as needed.
