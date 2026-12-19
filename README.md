# Zork v2

[![Quality Gate](https://github.com/Stephen-Agyemang/Zork-v2/actions/workflows/quality-gate.yml/badge.svg?branch=main)](https://github.com/Stephen-Agyemang/Zork-v2/actions/workflows/quality-gate.yml)
![Line coverage](https://img.shields.io/badge/line%20coverage-85.9%25-brightgreen)
![Tests](https://img.shields.io/badge/tests-62%20passing-brightgreen)

**▶ Play it live: [zork-v2.onrender.com](https://zork-v2.onrender.com)**

Zork v2 is a full-stack text adventure set on the DePauw University campus. A Spring Boot REST API runs the game world and keeps each player's session separate. A React/Vite frontend shows it as a terminal-style interface with selectable themes, a callsign screen, and global and DePauw-only leaderboards.

> **Project status:** This is an independent, noncommercial student project created to explore Java, full-stack development, and the software development lifecycle. It began as class work and continued as a personal learning project inspired by classic parser-based interactive fiction. It is not affiliated with or endorsed by Microsoft, Activision, or the original creators of Zork.

## Demo

![Zork v2 gameplay: callsign setup, exploring campus, the treadmill typing sprint, the stadium bonus, and theme switching](docs/demo.gif)

*Captured from the real UI running locally: callsign setup → exploring East College, Olin and CDI → picking up the phone (Sasha's call) → jumping to Lilly → the treadmill typing sprint → the Monon Bell stadium bonus → quest progress → switching between the amber, archive and green themes.*

### A quest, step by step

The DNA delivery quest has a 3-move limit. This is real server output:

```text
> go south
You are now at Olin. Biology building for the super nerds!
Exits: east → Hoover | south → CDI | north → East College

> take batman-dna from pcrmachine
You took batman-dna from pcrmachine.

> go south
You are now at CDI. Center for Diversity and Inclusion, a place to celebrate diversity on campus.
DNA sample integrity: 2 moves left.
Exits: east → Julian | north → Olin | jump → Lilly Building

> go east
You are now at Julian. The Percy Lavon Julian Science Building — ...
Hurry! The DNA will spoil after one more move.
Exits: east → Lilly Building | north → Hoover | west → CDI

> drop batman-dna
You dropped batman-dna. The lab tech secures the sample. DNA delivery complete! +15 points.

> quests
=== MISSION PROGRESS ===
[ ] The Music Show
[✓] DNA Delivery
[ ] Endangered Salmon
...
1 / 7 core missions complete
```

## Features

- **15 campus locations**: East College (start), Julian, Olin, GCPA, Roy Library, CDI, Lilly Building, The Union Building, Hoover, The Fluttering Duck, Administration Building, Mason Hall, Reese Hall, Humbert Hall, and Stadium
- **7 core quests + 1 bonus**: DNA delivery (3-move limit; a spoiled sample can be retried), music show assembly, salmon rescue, snake containment, MacBook recovery, ancient artifact return, treadmill typing sprint, and the unlockable Stadium/Monon Bell bonus
- Cardinal movement (`go north/south/east/west`, 1 move) plus `jump` and `cross` (2 moves each)
- Every move and `look` lists the exits with their destinations (`east → Roy Library | south → Olin`)
- Inventory, container, and item interactions: `take`, `take … from …`, `drop`, `examine`, `open`, `put … in …`, `use`
- Hunger and food spoilage, dining-hall coupons and a one-dining-hall rule, the DNA countdown, and typing challenges (including a penalty drill after 5 unrecognized commands)
- End-of-run bonuses: efficiency (all quests in under 70 moves) and a hidden high-risk route bonus; 162 points is the maximum
- Live RANK label in the sidebar (NOVICE → WANDERER → ADVENTURER → EXPLORER → LEGEND)
- 5 terminal UI themes: Cast Iron Amber, Fallout Green, Steampunk Copper, Phantom White, Archive
- **Leaderboards**: global top 10, plus a DePauw-only top 10 for callsigns ending in `_dpu` or `.dpu`
  - Scores are read from the server-side game state, never from the browser
  - One entry per callsign, replaced only when a new run is better (higher score, or the same score in fewer moves)
  - Profanity filtering, score bounds checks, and at least one completed mission are required
  - Scores are saved on `quit`, when every core quest is finished, and on REBOOT
- **Multiplayer-safe sessions**: each browser tab gets its own isolated game world
  - At most 400 concurrent sessions. The cap is claimed atomically, so a burst of simultaneous starts can't overshoot it. Past the cap, `/game/start` returns `503`
  - Sessions idle for 60 minutes are swept automatically, freeing their slots
  - Load-tested at the cap: see [loadtest/README.md](loadtest/README.md) for latency and memory results

## Tech Stack

- **Backend:** Java 21, Spring Boot 3.5, Spring Data JPA
- **Database:** PostgreSQL on Supabase in production (leaderboard); H2 in-memory for local development
- **Frontend:** React + Vite
- **Testing:** JUnit, JaCoCo coverage
- **Build/Deploy:** Maven (wrapper included), Docker multi-stage build, GitHub Actions, hosted on Render

## Getting Started

**Prerequisites:** Java 21. Node isn't needed for the backend build because Maven downloads its own copy to build the frontend. You only need Node 20+ for the Vite dev server.

### Backend (serves the built frontend too)

```bash
cd myproject
./mvnw spring-boot:run
```

Open `http://localhost:8080`. Without database environment variables, the app uses an in-memory H2 database, so the leaderboard resets on restart.

### Frontend (hot-reload dev mode)

```bash
cd frontend
npm install
npm run dev
```

Vite proxies `/game` and `/leaderboard` requests to the backend on port 8080.

### Production database

Set these environment variables to point the app at PostgreSQL (for example Supabase):

| Variable | Purpose |
| --- | --- |
| `SPRING_DATASOURCE_URL` | JDBC URL, e.g. `jdbc:postgresql://<host>:5432/<db>` |
| `SPRING_DATASOURCE_USERNAME` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `PORT` | HTTP port (defaults to `8080`) |

### Quick CLI playthrough

A small shell client is included for playing against a local server without the frontend:

```bash
./game.sh                # plays as OPERATOR_01
./game.sh Tiger_dpu      # pick a callsign
BASE_URL=http://localhost:8123 ./game.sh   # different server
```

### Manual API walkthrough

```bash
# Start a session
curl -X POST http://localhost:8080/game/start \
  -H "Content-Type: application/json" \
  -d '{"callsign":"OPERATOR_01"}'
# -> { "sessionId": "...", "message": "..." }

# Send a command (sessionId from above, required on every call)
curl -X POST http://localhost:8080/game/command \
  -H "Content-Type: text/plain" \
  -H "X-Session-ID: <sessionId>" \
  -d "look"

# View current game state
curl http://localhost:8080/game/state -H "X-Session-ID: <sessionId>"
```

## Terminal Commands

| Command | Description |
| --- | --- |
| `look` | Redisplay current location, items, and exits |
| `items` | List just the items at your location |
| `exits` / `connections` | List all exits with destination names |
| `go <direction>` | Move north/south/east/west (1 move) |
| `jump` / `cross` | Special movement actions where available (2 moves) |
| `inventory` | List carried items |
| `take <item>` | Pick up an item |
| `take <item> from <container>` | Take an item out of a container |
| `drop <item>` | Drop an item |
| `examine <item>` | Inspect an item (`examine help` opens the full game guide) |
| `open <container>` | See what's inside a container |
| `put <item> in <container>` | Place an item into a container |
| `use <item>` | Use a fixed object (e.g. `use treadmill`) or eat food |
| `status` / `score` | Show score, move count, food, coupons, and location |
| `quests` | Show progress on the 7 core missions |
| `help` | Points you to your Help guide (or where you dropped it) |
| `skip` | During a typing challenge: bail out and forfeit its bonus |
| `continue` / `reward` | After the treadmill: take the stadium challenge, or keep your points |
| `clear` / `cls` | Wipe the terminal log (progress unaffected) |
| `quit` | End the run, apply bonuses, save your score, and show final stats |

## API Endpoints

### Game

- `POST /game/start`: body `{ "callsign": "..." }` (optional; trimmed and capped at 32 chars). Returns `{ sessionId, message }`, or `503` when the server is at its 400-session cap
- `POST /game/command`: plain-text command in the body (max 200 chars), `X-Session-ID` header. Returns the game's text response; `400` for an invalid command, `404` for an unknown or expired session
- `GET /game/state`: `X-Session-ID` header. Returns the full game state as JSON (used by the HUD), or `404`

### Leaderboard

- `POST /leaderboard/save`: `X-Session-ID` header, no body. Records the session's finished run from server-side state. Returns `401` for an unknown session, `409` if the run hasn't ended, and `503` if the database is unavailable. A run that's filtered out still returns `200` but isn't saved
- `GET /leaderboard/top`: top 10 scores, one per callsign (highest score first, fewest moves breaks ties)
- `GET /leaderboard/top-dpu`: the same, limited to callsigns ending in `_dpu` or `.dpu`

## Testing

```bash
cd myproject
./mvnw clean verify
```

This builds the frontend, compiles the backend, runs the full test suite, and writes a coverage report to `myproject/target/site/jacoco/index.html`.

### Coverage

Measured with JaCoCo (December 2026, 62 tests):

| Area | Line coverage |
| --- | --- |
| `GameController`, `LeaderboardController` | 100% |
| `SessionManager` (session cap, idle eviction) | 100% |
| `ProfanityFilter`, `WorldBuilder` | 100% |
| `QuestSystem` | 97.4% |
| `DNASystem` | 94.0% |
| `TypingChallengeSystem` | 91.5% |
| `FoodSystem` | 87.4% |
| `CommandRouter` | 70.4% |
| **Overall** | **85.9% lines · 66.9% branches** |

The build fails if overall coverage drops below 80% of lines or 60% of branches. Every Quality Gate run posts the current totals on its summary page and uploads the full HTML report as a downloadable artifact.

### Test suites

| Suite | What it covers |
| --- | --- |
| [`AppIntegrationTest`](myproject/src/test/java/com/mygroup/AppIntegrationTest.java) | Boots the full Spring app on an in-memory database and drives it over HTTP: the frontend page, starting a game, commands, `/game/state` JSON, unknown-session errors, and a finished run saved to both leaderboards |
| [`FullPlaythroughTest`](myproject/src/test/java/com/mygroup/FullPlaythroughTest.java) | One player completes every quest plus the stadium bonus, start to finish, and finishes with the maximum 162 points and the CAMPUS LEGEND rank |
| [`QuestRulesTest`](myproject/src/test/java/com/mygroup/QuestRulesTest.java) | Failure paths: DNA spoilage and retrying with a fresh sample, the snake penalty, coupons and the 3-food limit, starvation, typing-challenge escalation, skip, and recovery, the treadmill and stadium offer, and music-case assembly |
| [`SessionManagerTest`](myproject/src/test/java/com/mygroup/SessionManagerTest.java) | Session isolation, the 400-session cap under a 600-thread concurrent burst, slot release on removal, and idle-session eviction |
| [`GameControllerTest`](myproject/src/test/java/com/mygroup/GameControllerTest.java) | `/game/*` status codes, callsign normalization, input limits, and the `503` at capacity |
| [`LeaderboardControllerTest`](myproject/src/test/java/com/mygroup/LeaderboardControllerTest.java) | Session-bound saves, ended-run and mission gates, profanity and bounds filtering, best-score upserts, tie-breaking, the DePauw board, and database-outage handling (`503`) |
| [`ProfanityFilterTest`](myproject/src/test/java/com/mygroup/ProfanityFilterTest.java) | Callsigns with profanity are blocked, including disguised ones (`f.u.c.k`, `BigDick`), while ordinary names that contain a short word (`Cassie`, `Hancock`, `Ashton`) are allowed |
| [`GameMechanicsTest`](myproject/src/test/java/com/mygroup/GameMechanicsTest.java) | Regressions: jump moves count fully toward hunger, and the second dining hall needs confirmation before its penalty applies |

For load and latency numbers under 400 concurrent sessions, see [loadtest/README.md](loadtest/README.md).

## CI/CD

The **Quality Gate** workflow runs on every pull request to `main` and every push to `main`. It starts from a clean workspace and runs the full `./mvnw clean verify` (frontend build, backend compile, all tests, and coverage). It then builds the production Docker image, starts it, and runs [smoke-test.sh](.github/scripts/smoke-test.sh), which plays a short game and reads the leaderboard over HTTP. If any step fails, nothing is published.

On successful `main` builds, it also:

- publishes the runnable JAR as a 14-day GitHub Actions artifact
- triggers a Render deployment, if the `RENDER_DEPLOY_HOOK_URL` repository secret is set

The gate is mandatory: a ruleset on `main` requires a pull request and a passing **Test and build** check before anything can merge. Dependabot opens weekly update PRs for Maven, npm, and GitHub Actions, and each one has to pass the same gate.

## Build

Create a runnable JAR. This also builds the React frontend into the JAR's static resources, so one process serves both:

```bash
cd myproject
./mvnw -DskipTests package
java -jar target/myproject-1.0-SNAPSHOT.jar
```

### Docker

```bash
docker build -t zork-v2 .
docker run -p 8080:8080 zork-v2
```

The image is a multi-stage build. The first stage runs the full `mvn clean verify`, so an image only exists if every test passed. A slim `eclipse-temurin` 21 JRE image then runs the JAR.

## Project Structure

**Backend:** [myproject/src/main/java/com/mygroup/](myproject/src/main/java/com/mygroup/)

- [App.java](myproject/src/main/java/com/mygroup/App.java): Spring Boot entry point (enables the scheduled session sweep)
- [GameController.java](myproject/src/main/java/com/mygroup/GameController.java): `/game` REST endpoints
- [LeaderboardController.java](myproject/src/main/java/com/mygroup/LeaderboardController.java): `/leaderboard` REST endpoints and score rules
- [SessionManager.java](myproject/src/main/java/com/mygroup/SessionManager.java): per-player sessions, the 400-session cap, and idle eviction
- [GameEngine.java](myproject/src/main/java/com/mygroup/GameEngine.java): one player's game; wires the subsystems together
- [CommandRouter.java](myproject/src/main/java/com/mygroup/CommandRouter.java): command parsing, movement, items, and quest triggers
- [WorldBuilder.java](myproject/src/main/java/com/mygroup/WorldBuilder.java): builds locations, items, containers, and connections
- [GameState.java](myproject/src/main/java/com/mygroup/GameState.java): the state model (also served as JSON to the HUD)
- [QuestSystem.java](myproject/src/main/java/com/mygroup/QuestSystem.java): quest completion, finale, ranking tiers, and the end-game summary
- [TypingChallengeSystem.java](myproject/src/main/java/com/mygroup/TypingChallengeSystem.java): typing drills, the treadmill sprint, and the stadium bonus
- [FoodSystem.java](myproject/src/main/java/com/mygroup/FoodSystem.java): hunger, spoilage, coupons, and dining-hall rules
- [DNASystem.java](myproject/src/main/java/com/mygroup/DNASystem.java): the 3-move DNA delivery countdown

**Frontend:** [frontend/src/](frontend/src/)

- [App.jsx](frontend/src/App.jsx): app root, terminal UI, theming, and leaderboard modals
- [components/Sidebar.jsx](frontend/src/components/Sidebar.jsx): operator profile, rank, campus intel, and compass
- [components/RightPanel.jsx](frontend/src/components/RightPanel.jsx): session dashboard and quest tracker
- [components/StoryPanel.jsx](frontend/src/components/StoryPanel.jsx): the terminal log
- [components/CommandInput.jsx](frontend/src/components/CommandInput.jsx): command bar, autocomplete, and quick-command buttons

**Other:** tests, tooling, and CI

- [myproject/src/test/](myproject/src/test/java/com/mygroup/): test suites (see [Testing](#testing))
- [loadtest/](loadtest/): zero-dependency HTTP load test for the session cap
- [game.sh](game.sh): terminal client for a local server
- [.github/workflows/quality-gate.yml](.github/workflows/quality-gate.yml): CI/CD pipeline
