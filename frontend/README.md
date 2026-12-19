# Zork v2 — Frontend

The React + Vite terminal UI for Zork v2. See the [main README](../README.md) for the full project.

## Development

Start the backend first (`cd ../myproject && ./mvnw spring-boot:run`), then:

```bash
npm install
npm run dev
```

Vite serves the UI with hot reload and proxies `/game` and `/leaderboard` to the backend on port 8080.

## Production build

```bash
npm run build
```

This writes the built UI to `../myproject/src/main/resources/static/`, so the Spring Boot JAR serves it. You don't normally need to run this yourself: `./mvnw package` builds the frontend automatically.

## Layout

- `src/App.jsx`: app root, callsign screen, terminal UI, theming, typing-challenge pop-up, and leaderboard modals
- `src/components/`: `Sidebar` (operator profile, rank, compass), `RightPanel` (session dashboard, quest tracker), `StoryPanel` (terminal log), `CommandInput` (command bar and quick buttons)
- `src/utils/profanity.js`: callsign filter; keep its word lists in sync with the backend's `ProfanityFilter.java`
- `src/utils/audio.js`: UI sound effects
