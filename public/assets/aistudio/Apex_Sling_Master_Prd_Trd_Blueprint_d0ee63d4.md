# Apex Sling: Master PRD, TRD, $0 Free Tech Stack, Monetization Playbook & End-to-End Build Blueprint

**Product:** Apex Sling — Real-Physics One-Thumb Pendulum Momentum & Tether Runner  
**Target Platform:** Android (Kotlin + Jetpack Compose `Canvas` + Coroutines, single-activity) built via Google AI Studio (`aistudio.google.com/apps`) powered by **Gemini Helium (`gemini-helium`)**  
**Methodology:** Lauren Tan (`@poteto`) Agent & Prompt Engineering System  
**Audience:** Solo Vibe Coder, Game Engineer, Computer Scientist & Entrepreneur  

---

## 1. Executive Thesis & Market Research (Why *Apex Sling*?)

As a computer scientist, game engineer, and entrepreneur building solo with AI, your unfair advantage is **not** competing against 200-person studios on 3D art pipelines—it is combining **mathematically authentic, deterministic systems engineering** with **instant, zero-friction viral arcade feel**.

### 1.1 Grounded 2026 Market Reality
- **Android dominates global volume and ad share**: Android generated **57% of mobile game ad revenue share in Q1 2026** versus 43% for iOS, and runs on **94.84% of mobile devices in India** (StatCounter, Oct 2026).
- **India as the 500M-download launchpad**: India has **511–555 million mobile gamers** and accounts for roughly **1 in 6 global mobile game downloads**. Following India's *Promotion and Regulation of Online Gaming Act, 2025* (which outlawed real-money online games), pure free-to-play (F2P) gaming is the legally clean growth engine—reaching **US$1.5 billion in 2025** (+17% YoY, Lumikai) and projected to hit **US$3.2 billion by 2030**. Crucially, **80% of Indian paying players use UPI**, which Google Play supports natively.
- **Rewarded-first economics beat interstitial spam**: In 2026 benchmarks, rewarded video clears **$15–$40 eCPM in Tier-1 markets** (with US Android rewarded video at **$16.49 eCPM** per Tenjin 2026) and **~$2.43 eCPM in India** (Lumikai), compared to under **$2 eCPM** for banners. Designing voluntary, high-value reward loops protects retention *and* maximizes eCPM.
- **Why Pure-Kotlin 2D Physics wins in Google AI Studio**: Google AI Studio's Android builder natively scaffolds **Kotlin + Jetpack Compose** projects with a 1200p HD audio-enabled browser emulator, one-click screenshot debugging, WebUSB phone install, Firebase provisioning, and Google Play internal testing publishing—with hard limits of **single-activity, single-module, no XML, and no C/C++ NDK**. A pure-Kotlin Velocity Verlet 2D pendulum physics engine plays 100% to these strengths, keeps the APK under **20 MB**, runs smoothly on budget mid-range Android devices, and works **100% offline**.

---

## 2. Product Requirements Document (PRD)

### 2.1 Product Vision
Build a zero-bloat, sub-20 MB Android physics action game where **one thumb controls real Newtonian momentum**—pairing instant arcade accessibility with an optional **Physics Vision** telemetry HUD and **Daily Global Seeds** so casual commuters, hardcore speedrunners, and STEM creators all obsess over the same 60-second loop.

### 2.2 Target User Personas

| Persona | Profile & Device | Core Motivation | Key Requirement |
| :--- | :--- | :--- | :--- |
| **The Daily Commuter (Mass Market)** | 14–35 yrs, mid-range Android (₹10k–₹25k / $120–$300), often on 4G or offline | 60-second stress-relief flow during transit or chai breaks | Instant <2s launch, one-thumb Portrait play, <20 MB APK, 100% offline |
| **The Physics Speedrunner** | 16–30 yrs, 90/120 Hz Android phone, watches Shorts/Reels | Mastering angular-momentum whips, redline tension, and Daily Top 1% | Deterministic 120 Hz physics, instant 350 ms restart, Ghost Replay, global daily ranks |
| **The STEM Student / Creator** | High school / CS / engineering students & science YouTubers | Seeing real $T = mg\cos\theta + \frac{mv^2}{L}$, energy conservation, and wild gravity experiments | Toggleable Physics Vision vector overlay + Sandbox Lab ($g, \rho, k, e$ sliders) |

### 2.3 Core Functional Requirements

| Priority | Feature Area | Requirement Specification |
| :--- | :--- | :--- |
| **P0 (MVP)** | **One-Thumb Physics Loop** | Whole-screen tap-and-hold attaches tether to optimal forward anchor; release launches tangentially; mid-air hold/double-tap tucks to cut quadratic air drag |
| **P0 (MVP)** | **Authentic Physics Core** | Fixed-timestep ($\Delta t = 1/120\text{ s}$) Velocity Verlet engine with centripetal tension snap, Hooke's law elastic bungees, quadratic drag, angular-momentum reel-in, and swept impulse collisions |
| **P0 (MVP)** | **Procedural World & Validator** | Seeded infinite course generator with rigid anchors, bungee anchors, angled bumpers, and hazards—validated for guaranteed reachability before spawning |
| **P0 (MVP)** | **Physics Vision & Telemetry** | Toggleable live force vector arrows ($\vec{F}_g, \vec{T}, \vec{v}, \vec{F}_d$), `KE/PE` energy conservation bar, and numeric FPS / speed / tension / G-force HUD |
| **P0 (MVP)** | **Feedback & Persistence** | Procedural pitch-mapped audio, crisp Android haptics, instant <350 ms restart, and offline `DataStore` high-score persistence |
| **P1 (v1.0)** | **Daily Global Seed** | Deterministic UTC daily 1,500m course synced with Firebase Auth (optional sign-in) + Cloud Firestore leaderboard with App Check & physical bound validation |
| **P1 (v1.0)** | **Biomes & Tether Materials** | 4 smoothly interpolated biomes + 4 physics-distinct tether materials (Nylon, Kevlar, Bungee, Graphene) unlockable purely through skill |
| **P1 (v1.0)** | **Viral Share Engine** | Custom string-hashed seed codes (e.g., `SLING-7K4M` or player's name) + 1-tap dark-mode PNG scorecard export via Android Share Sheet |
| **P2 (Post-MVP)** | **Ghost Replay & Sandbox Lab** | Deterministic ~2 KB input-tick Ghost Replay, 30-stage Newton Trials, Pass-and-Play local party mode, and optional Gemini Helium AI Physics Coach |

### 2.4 Non-Functional Requirements & North-Star KPIs
- **Performance**: Locked 60 FPS on entry-level Android (`minSdk = 24`/`26`, 3 GB RAM) and 120 FPS on flagship displays; zero per-frame GC allocations inside `Canvas { ... }`.
- **Reliability**: Crash-free session rate **>99.5%** (protecting Google Play Android Vitals discovery ranking); zero `NaN`/`Infinity` physics escapes.
- **Footprint & Privacy**: Release `.aab`/APK **<20 MB**; zero invasive permissions (no location, contacts, camera, or microphone); 100% offline core play.
- **Target KPIs**: Day-1 Retention **>40%**, Day-7 Retention **>18%**, Day-30 Retention **>8%**, Average Sessions/Day **>2.5**, Play Store Rating **≥4.6★**.

---

## 3. Complete Product & Game Design Document (GDD)

### 3.1 Visual Identity & 4-Biome Palette System
Apex Sling uses a **high-contrast neo-minimalist vector aesthetic** engineered for crisp Compose `Canvas` rendering without heavy textures. Every 500 meters, sky gradients, parallax ridges, and ambient particles interpolate smoothly across 4 biomes:

| Biome (Distance) | Sky Top Hex | Sky Bottom Hex | Primary Anchor / Accent | Hazard Accent | Ambient Effect |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1. Dawn Canyon (0m–500m)** | `#141926` | `#2B2233` | `#38BDF8` (Cyan) | `#FB7185` (Coral Red) | Drifting warm dust motes |
| **2. Neon Monsoon (500m–1000m)** | `#090D16` | `#13233A` | `#22D3EE` (Electric Teal) | `#F43F5E` (Crimson) | Galilean diagonal rain ($\vec{v}_{\text{rain}} - \vec{v}_{\text{player}}$) |
| **3. Solar Zenith (1000m–1500m)** | `#1C1310` | `#3B1E14` | `#FBBF24` (Solar Amber) | `#EF4444` (Flare Red) | Rising thermal embers |
| **4. Stratosphere (1500m+)** | `#05050A` | `#120E24` | `#A78BFA` (Starlight Violet) | `#F97316` (Plasma Orange) | Warp-stretched starlight above 45 m/s |

*(Plus a free **Void OLED** `#000000` pure-black theme in Settings for AMOLED battery savings and a **High-Contrast Daylight** mode for outdoor play.)*

### 3.2 Visual Grammar & Diegetic UI (Zero-Text Readability)
- **Strict Silhouette Language**:
  - **Rigid Cable Anchor**: Crisp hexagon node + subtle pulsing target reticle when it is the active lock candidate.
  - **Elastic Bungee Anchor**: Glowing concentric circle that renders a dynamic sine-wave spring coil when stretched.
  - **Bounce Bumper**: Angled beveled bar color-coded by restitution $e$ (Emerald Rubber $e=0.92$, Slate Steel $e=0.75$, Amber Cushion $e=0.20$).
  - **Hazard**: Jagged pulsing crimson edge with diagonal stripes.
- **Diegetic Tension Feedback**: As centripetal tension $T$ approaches $T_{\max}$, the tether shifts Cyan → Amber → Crimson, vibrates visibly, sheds orange spark particles, rises in audio pitch, and triggers crisp haptic ticks.
- **Player Character**: Articulated minimalist runner silhouette leaning dynamically into its velocity vector, paired with a lightweight 6-node Verlet scarf that acts as a natural flight-path ribbon.

### 3.3 Tether Material Physics Matrix (Skill-Balanced, Zero Pay-to-Win)

| Tether Material | Unlock Condition | Stiffness / Type | Tensile Limit ($T_{\max}$) | Reel Whip Factor | Strategic Trade-Off |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Braided Nylon** | Default (Free) | Rigid + 3% micro-flex | 1,100 N (Balanced) | 1.0x | Forgiving all-rounder for learning apex timing |
| **Super-Elastic Bungee** | Reach 500m Endless | Hooke's Law ($k = 42\text{ N/m}$, $c = 4.5$) | Never snaps | 0.7x | Huge vertical slingshot rebound; slower tight whips |
| **High-Tension Kevlar** | Survive 5.5 G without snapping | Rigid (0% flex) | 1,750 N (Ultra-high) | 1.15x | Handles massive drops and deep arcs safely |
| **Graphene Micro-Wire** | Complete 3 Daily Seeds | Ultra-rigid, low drag | 950 N (Narrow margin) | 1.35x | Insane speedrun potential; punishes greedy bottom-arc swings |

### 3.4 Screen-by-Screen UX Flow
1. **Live Launch Screen (0–2s)**: No static menu wall. The runner gently swings on a live starter pendulum. Top corners hold 3 quiet translucent icons: *Daily Seed*, *Tether & Sandbox Lab*, and *Settings/Physics Vision*. First tap anywhere launches immediately into gameplay.
2. **Active Gameplay HUD**: Minimalist top bar (padded with `WindowInsets.safeDrawing`) showing Distance (`m`), Speed (`m/s` or `km/h` in tabular numerals `tnum`), Combo badge (`×4`), and tiny top-left Pause icon. When **Physics Vision** is toggled on, sleek color-coded force vectors draw directly around the runner plus a thin `KE | PE` bar.
3. **Game-Over & Instant Retry Overlay (450 ms accidental-tap guard)**: Shows witty 2-word physics epitaph (*"Over-Tensioned!"*, *"Newton Wins!"*), Distance vs. Personal Best delta (*"18m from record!"*), Peak Speed, Max G-Force, and three clean actions: huge center **Instant Restart** (<350 ms), optional **Revive (1× Endless only)**, and **Share Telemetry Card**.

---

## 4. Technical Requirements Document (TRD) & Full $0 Free Tech Stack Architecture

### 4.1 The 100% Free-Tier Tech Stack (Zero Monthly Burn to Launch)
Everything required to engineer, test, host, and operate Apex Sling up to tens of thousands of daily active users runs on **$0/month free tiers** (the only mandatory platform fee is Google Play's one-time **$25** developer registration fee):

| Layer | Tool / Technology | Free Tier Quota (Verified 2026) | Role in Apex Sling |
| :--- | :--- | :--- | :--- |
| **AI Coding IDE & Builder** | **Google AI Studio Build** (`aistudio.google.com/apps`) + **Gemini Helium** (`gemini-helium`) | Free tier available in AI Studio (1M unified context window, 64K output cap, 5 thinking levels) | Scaffold Kotlin/Compose Android app, iterate visually in 1200p HD audio emulator, WebUSB install, Play internal testing publish |
| **Game Language & UI** | **Kotlin + Jetpack Compose `Canvas` + Coroutines** | 100% Free & Open Source | Pure-Kotlin Verlet physics engine, zero-allocation vector rendering, raw `pointerInput` touch handling |
| **Local Storage** | **Jetpack `DataStore`** | 100% Free (on-device) | Instant offline saves (high scores, unlocked tethers, settings, pending daily scores) |
| **Authentication** | **Firebase Authentication** (Spark Plan) | **50,000 MAUs/month free** (no payment method needed) | Optional Google Sign-In / anonymous auth for Daily Global Seed submissions |
| **Database & Leaderboards** | **Cloud Firestore** (Spark Plan — Standard) | **1 GiB storage, 10 GiB/mo egress, 50K reads/day, 20K writes/day, 20K deletes/day** | Daily Global Seed leaderboards, cached Top-100 summary doc, compact 2 KB ghost input logs |
| **Security & Anti-Cheat** | **Firebase App Check** (Play Integrity) | **No-cost** (subject to attestation provider quotas) | Blocks tampered APKs and automated spam bots from writing fake scores |
| **Analytics & Stability** | **Firebase Analytics + Crashlytics + A/B Testing + FCM + App Distribution** | **No-cost** (even at millions of users) | Track D1/D7 retention, monitor >99.5% crash-free rate, A/B test tuning parameters |
| **Web Teaser Funnel** | **Firebase Hosting** (Spark Plan) | **10 GB storage, 360 MB/day transfer** | Host a 1-swing browser playable teaser (built in AI Studio Web mode) funneling players to Play Store |
| **Optional In-Game AI Coach** | **Firebase AI Logic** + `gemini-helium` (`minimal`/`low`) | SDK free-of-charge; Gemini Developer API free tier on Spark (Blaze pay-as-you-go with spend caps at scale) | Optional post-run 1-line physics coaching tip analyzing run telemetry JSON |
| **Post-MVP Local IDE** | **Android Studio + GitHub + Gradle** | 100% Free | ZIP export from AI Studio when scaling to AdMob/AppLovin mediation, Play Billing, and KMP iOS |

### 4.2 Modular Package Architecture (Enforcing Lauren Tan's Layer 1)
Keep the codebase strictly separated so Gemini Helium never tangles UI code with physics math:

```text
app/src/main/java/com/apexsling/
├── physics/
│   ├── Vec2.kt                  // Inline value/primitive vector math (NaN-guarded)
│   ├── PhysicsConstants.kt      // SI units: g = 9.81f, FIXED_DT = 1f/120f, rho, materials
│   ├── PhysicsBody.kt           // Position, prevPos, velocity, acceleration, mass, tuckState
│   ├── TetherConstraint.kt      // Rigid radial projection, T = mg*cos(theta) + mv^2/L, Hooke's law
│   ├── CollisionSolver.kt       // Swept circle-vs-segment + impulse restitution j = -(1+e)(v·n)m
│   └── PhysicsWorld.kt          // Pure-Kotlin fixed-timestep Velocity Verlet step()
├── world/
│   ├── SeededRng.kt             // Deterministic string/date hash -> kotlin.random.Random
│   ├── ChunkGenerator.kt        // Procedural rigid/bungee/bumper/hazard chunk builder
│   ├── ReachabilityValidator.kt // Conservative parabolic arc verifier (zero impossible gaps)
│   └── BiomePalette.kt          // 4 smoothly interpolated color & weather states
├── state/
│   ├── GameState.kt             // sealed interface: Menu, Playing, RopeSnapped, Crashed, Paused
│   ├── RunTelemetry.kt          // Peak speed, max G, tension ratio, KE/PE, input tick log
│   └── GameViewModel.kt         // Coroutine loop orchestration, DataStore & Firestore sync
├── ui/
│   ├── render/
│   │   ├── GameCanvas.kt        // Zero-allocation Compose Canvas draw pipeline
│   │   ├── ParticlePool.kt      // Pre-allocated FloatArray(128 * STRIDE) spark/rain pool
│   │   ├── TrailPool.kt         // Pre-allocated FloatArray(64 * 2) ribbon & 6-node scarf
│   │   └── PhysicsVisionHud.kt  // Live vector arrows (Fg, T, v, Fd) & KE/PE bars
│   ├── screens/
│   │   ├── GameScreen.kt        // Edge-to-edge layout, raw pointerInput, BackHandler
│   │   ├── DailySeedSheet.kt    // Daily UTC countdown, Global/Country/Friends board
│   │   └── SandboxLabSheet.kt   // Tether selector + real-time g, rho, k, e sliders
├── feedback/
│   ├── ProceduralAudio.kt       // SoundPool impacts + pitch-shifted tension/wind cues
│   └── HapticEngine.kt          // VibrationEffect predefined clicks & redline pulses
└── data/
    ├── LocalPreferences.kt      // Jetpack DataStore offline persistence
    └── LeaderboardRepository.kt // Cloud Firestore + App Check + offline write queue
```

### 4.3 Deep Physics Engine Specification (Pure Kotlin)

#### Fixed-Timestep Accumulator & Interpolation
- `FIXED_DT = 1f / 120f` ($8.333\text{ ms}$) — guarantees identical physics on 60 Hz, 90 Hz, and 120 Hz phones.
- Clamp `frameDt = min(rawDeltaSeconds, 0.05f)` to prevent physics explosions after OS pauses or notifications.
- Accumulate `accumulator += frameDt`; step `PhysicsWorld.step(FIXED_DT)` while `accumulator >= FIXED_DT`; compute `alpha = accumulator / FIXED_DT` and draw `lerp(prevPos, pos, alpha)` on Compose `Canvas`.

#### Velocity Verlet + Forces + Constraints (Per 120 Hz Sub-Step)
1. **Forces at $t$**:
   - Gravity: $\vec{F}_g = (0, m g)$ (or custom Sandbox gravity vector).
   - Quadratic Aerodynamic Drag: $\vec{F}_d = -\frac{1}{2}\rho |\vec{v}_{\text{rel}}|^2 C_d A_{\text{eff}} \hat{v}_{\text{rel}}$, where $A_{\text{eff}} = 0.45 A_0$ during mid-air tuck.
   - Hooke's Law Bungee (if attached to elastic anchor and $|\vec{d}| > L_0$): $\vec{F}_s = (-k(|\vec{d}| - L_0) - c v_{\text{radial}})\hat{d}$.
2. **Position & Velocity Verlet Update**:
   - $\vec{x}_{t+\Delta t} = \vec{x}_t + \vec{v}_t \Delta t + \frac{1}{2}\vec{a}_t \Delta t^2$
   - Recompute forces $\vec{F}_{t+\Delta t}$ and $\vec{a}_{t+\Delta t} = \vec{F}_{t+\Delta t}/m$
   - $\vec{v}_{t+\Delta t} = \vec{v}_t + \frac{1}{2}(\vec{a}_t + \vec{a}_{t+\Delta t})\Delta t$
3. **Rigid Tether Constraint & Tension Snap**:
   - If $|\vec{x} - \vec{p}_{\text{anchor}}| > L$: project $\vec{x}$ back onto radius $L$, cancel positive outward radial velocity $v_{\text{radial}} = \vec{v} \cdot \hat{r} > 0$.
   - If reeling in ($\Delta L < 0$): apply bounded angular-momentum boost $v_{\text{tan}}' = v_{\text{tan}} \cdot \min\left(\frac{L_{\text{old}}}{L_{\text{new}}}, 1.04\right)$.
   - Compute real centripetal tension: $T = m g \cos\theta + \frac{m v_{\text{tan}}^2}{L}$.
   - Increment `overTensionTicks` when $T > T_{\max}$; if `overTensionTicks >= 3` (25 ms plastic-yield grace), transition to `RopeSnapped`, spawn 16 sparks, and trigger heavy haptic click.
4. **Continuous Swept Collision Solver**:
   - Check segment $(\vec{x}_t \to \vec{x}_{t+\Delta t})$ against nearby bumper segments (broad-phase X-range cull).
   - Apply positional separation + impulse $j = -(1 + e)(\vec{v} \cdot \vec{n})m$ with low kinetic slope friction $\mu_k = 0.08$.

### 4.4 Firestore Schema & Free-Tier Read/Write Optimization
To stay comfortably inside Spark's **50K reads/day & 20K writes/day** during early launch:
- `daily_seeds/{YYYY-MM-DD}/summary/top100` — **1 single document** storing the Top 100 array + total participant count (1 read per user session instead of 100 reads!).
- `daily_seeds/{YYYY-MM-DD}/scores/{uid}` — Written **only when a player beats their own daily best** (never on every failed run).
- **Firestore Security Rules Anti-Cheat**: Enforce `request.auth != null && request.auth.uid == uid`, validate `distanceMeters <= elapsedSeconds * 75.0` (physically plausible max average velocity), and require App Check token enforcement.

---

## 5. End-to-End Build Playbook: Google AI Studio + Gemini Helium + Lauren Tan's Techniques

### 5.1 Optimizing Gemini Helium (`gemini-helium`) Thinking Levels
Gemini Helium gives you a **1M-token unified context window**, **64K output cap**, **95% implicit prefix caching** (for prompts ≥4,096 tokens), and **5 thinking levels**—match the thinking level to each engineering phase:

| Engineering Task | Recommended Thinking Level | Why |
| :--- | :--- | :--- |
| **Physics math, collision edge cases, concurrency bugs** | `xhigh` (or pair with `gemini-4-carbon`) | Deepest multi-step verification for Velocity Verlet, swept segments, and invariant proofs |
| **Core feature building & unit test generation** | `high` (default) | Best balance of coding intelligence, multi-file edits, and speed |
| **Compose `Canvas` layout, colors, biome tweaks** | `medium` | Lower token use and fast visual iteration with HD emulator screenshots |
| **In-game optional AI Physics Coach (Firebase AI Logic)** | `minimal` or `low` | Sub-second latency and lowest cost for 1-line post-run telemetry tips |

### 5.2 Mapping Lauren Tan's 5-Layer Inverse Pyramid of Trust
1. **Layer 1 — Architecture & Types**: Strict package separation + `sealed interface GameState` so overlapping UI/physics bugs cannot compile.
2. **Layer 2 — Deterministic Unit & Property Tests**: Prove physics invariants automatically (`energyConservationTest`, `tensionSnapThresholdTest`, `noTunnelingHighSpeedTest`, `deterministicSeedTest`, `reachabilityValidatorTest`).
3. **Layer 3 — Runtime Visual & Empirical Verification**: Run inside AI Studio's **1200p HD audio emulator**, inspect live FPS/frame-time telemetry, and send **one-click emulator screenshots** directly to the agent for UI fixes.
4. **Layer 4 — Minimal High-Signal Prose**: Never paste bloated 3-page rule dumps into every prompt; keep prompts tight, scoped, and empirical.
5. **Layer 5 — Human Sampling**: Test feel weekly on a real mid-range Android phone via **Install on Device (WebUSB)**.

### 5.3 Copy-Paste 6-Sprint Prompt Sequence for `aistudio.google.com/apps`

*(Select **Android** in the platform picker before Sprint 0.)*

#### Sprint 0: Intent Alignment & Architecture Lock (`/in-your-own-words` + `/reframe`)
```text
I am building "Apex Sling", a 2D real-physics one-thumb pendulum momentum game in Kotlin and Jetpack Compose (Canvas + Coroutines, single-activity, no NDK).

Before generating any files:
1. Restate in your own words my core gameplay loop, physics invariants, and architectural boundaries. Surface any ambiguities or edge cases.
2. Propose the exact modular package tree separating pure-Kotlin physics/ (zero Android imports), world/, state/ (sealed interface GameState), ui/render/ (zero-allocation Compose Canvas), feedback/, and data/.
3. List 5 automated Kotlin unit tests you will write in physics/ and world/ to prove the engine works empirically.

Wait for my confirmation before writing code.
```

#### Sprint 1: Pure-Kotlin Physics Engine + Automated Proof Tests ("Prove It Works")
```text
Approved. Implement ONLY the pure-Kotlin physics/ and world/ packages plus unit tests first:
- Fixed-timestep Velocity Verlet (FIXED_DT = 1f/120f) with NaN-guarded Vec2 math.
- Rigid pendulum constraint with centripetal tension T = m*g*cos(theta) + m*v^2/L, 3-tick yield buffer before RopeSnapped, and bounded angular-momentum reel-in.
- Hooke's law damped spring bungee anchors (F = -k*dx - c*v).
- Quadratic air drag (F_d = -0.5 * rho * v^2 * C_d * A) with mid-air tuck reducing A by 55%.
- Swept circle-vs-segment collision solver with configurable restitution e.
- Deterministic SeededRng + ChunkGenerator + ReachabilityValidator.

Write and run all 5 unit tests (including frictionless energy conservation drift < 0.5% over 1,000 steps). Apply "prove it works": show actual test pass results and measured drift numbers, not just a build log.
```

#### Sprint 2: Zero-Allocation Compose `Canvas`, Controls & Physics Vision HUD
```text
Now implement state/ and ui/render/ connected to PhysicsWorld:
- Fixed-timestep loop inside LaunchedEffect using withFrameNanos (frameDt clamped at 0.05f) with alpha position interpolation.
- Zero per-frame allocations inside Canvas { ... }: pre-allocate FloatArray pools for 128 sparks and 64 trail vertices, plus a 6-node Verlet runner scarf.
- Raw pointerInput (Press/Release) whole-screen touch controls with 80 ms anchor input buffer, live forward anchor target reticle, and optional mid-air tuck.
- Dynamic velocity-based camera zoom-out and forward look-ahead.
- Toggleable "Physics Vision" HUD drawing live scaled force vectors (Gravity, Tension, Velocity, Drag), a KE/PE energy bar, and tabular-numeral (tnum) telemetry (FPS, frame time ms, speed m/s, tension N, G-force).
- Edge-to-edge WindowInsets.safeDrawing padding and BackHandler pause guard.
```

#### Sprint 3: 4 Biomes, 4 Tether Materials, Procedural Audio & Haptics
```text
Add game feel and replay depth without breaking our physics unit tests:
- Smooth 500m biome color transitions (Dawn Canyon, Neon Monsoon with Galilean diagonal rain, Solar Zenith embers, Stratosphere warp stars) + Void OLED dark theme toggle.
- 4 skill-unlockable tether materials (Nylon, Bungee, Kevlar, Graphene) with distinct real physical constants (k, c, T_max, whip factor) persisted offline in Jetpack DataStore.
- Procedural audio cues (latch click, tension-pitch-mapped creak, wind whoosh scaled by v^2, snap crack) that duck gracefully with background music.
- Crisp Android VibrationEffect haptics (latch tick, redline pulse, snap heavy click) + Haptics and Reduced Motion toggles.
- Instant <350 ms restart flow with 450 ms accidental-tap guard on Game Over and Personal Best world finish banner.
```

#### Sprint 4: Firebase Auth, Daily Global Seed & Anti-Cheat Firestore
```text
Enable Firebase (Authentication, Cloud Firestore, App Check):
- Add Daily Global Seed mode using deterministic UTC date seed (1,500m sprint) with live reset countdown and custom 6-character / name-hashed seed code generator.
- Keep core gameplay 100% offline-first; prompt optional Google Sign-In only when submitting to the Daily Global Leaderboard.
- Store Top 100 leaderboard in a single summary document to minimize Spark-plan Firestore reads, and write user score only when beating their daily personal best.
- Draft Firestore Security Rules validating uid ownership and physical upper bounds (distance vs elapsed time) with App Check enabled.
- Add 1-tap dark-mode PNG Telemetry Scorecard export via Android Share Sheet.
```

#### Sprint 5: Lauren Tan "Delusional Optimization" & Empirical Verification Pass
```text
Perform a structural optimization and hardening pass on the full project:
1. Eliminate every remaining per-frame object allocation inside GameCanvas.kt and PhysicsWorld.kt so frame render time stays comfortably under 4 ms on mid-range hardware.
2. Audit all edge cases: corner bumper pinches, rapid tap-spam exploits, lifecycle pause/resume state loss, and Android Go low-RAM Lite Mode (auto-reducing particles to 32).
3. Re-run all physics unit tests and report exact before-and-after metrics (allocations removed, test pass status, and frame-time telemetry).
```

---

## 6. MVP Scope & 4-Week Solo Execution Plan

### 6.1 Ruthless MVP Scope Gate (What to Build vs. Cut)

| In MVP (Ship in Weeks 1–4) | Explicitly Cut from MVP (Move to Post-MVP) |
| :--- | :--- |
| Pure-Kotlin Velocity Verlet physics engine + 5 unit tests | Real-time PvP multiplayer servers |
| 1-thumb grapple/release + mid-air tuck + 80 ms buffer | Complex 20-node multi-pivot rope wrapping |
| Rigid cables, elastic bungees, angled bumpers, chasm hazards | 50 cosmetic skins / store economy / loot boxes |
| Physics Vision HUD + FPS/G-force telemetry overlay | 30-level handcrafted campaign (Newton Trials) |
| 4 biomes + 4 physics-balanced tether materials | AdMob/AppLovin mediation SDKs (add in v1.5 after Play feel is proven) |
| Daily Global Seed (Firebase Auth + Firestore + App Check) | iOS Kotlin Multiplatform (KMP) port |
| 1-tap PNG Telemetry Scorecard + Custom Seed Codes | Complex in-game social chat or clan systems |

### 6.2 Week-by-Week Execution Timeline (2–3 Hours/Day Solo Founder)

| Week | Milestone | Key Activities & Verification Gate |
| :--- | :--- | :--- |
| **Week 1** | **Playable Physics Vertical Slice** | Run Sprints 0–2 in `aistudio.google.com/apps` with Gemini Helium. Verify all 5 physics unit tests pass (<0.5% energy drift). Install on your real Android phone via WebUSB and tune touch feel until 5 friends replay 5+ times voluntarily. |
| **Week 2** | **Game Feel, Audio, Biomes & Tethers** | Run Sprint 3. Test live audio in AI Studio's 1200p HD emulator, use one-click screenshots to polish HUD contrast & spacing, and verify 60+ FPS with zero GC stutter on a budget Android device. |
| **Week 3** | **Daily Global Seed, Viral Cards & Hardening** | Run Sprints 4–5. Enable Firebase Auth, Firestore, App Check, custom seed codes, and PNG scorecard export. Publish signed `.aab` directly from AI Studio (`Settings → Publish`) to Google Play Internal Testing (one-time $25 Play Developer account). |
| **Week 4** | **Open Beta, ASO & v1.0 Launch** | Soft-launch Open Beta to 50–200 testers (India + 1–2 test regions). Verify Android Vitals (>99.5% crash-free), record a 20-second 1200p HD emulator promo trailer, localize Play Store listing + `strings.xml`, and promote to Google Play Production. |

---

## 7. Complete Monetization Playbook: 7 Ethical Ways to Earn Money

Apex Sling uses a **hybrid rewarded-first + fair regional IAP + STEM/creator ecosystem model**—zero pay-to-win, zero banner clutter, zero forced ads during the first 5 minutes.

### 7.1 The 7 Revenue Streams

| # | Revenue Stream | Implementation Details | Grounded 2026 Economics / Platform Rules |
| :--- | :--- | :--- | :--- |
| **1** | **Opt-In Rewarded Video Ads** *(Primary Scale Driver)* | Two high-value voluntary placements: (a) **1× Revive** in Endless mode only (never Daily Seed), and (b) **2× Momentum Sparks** on post-run summary. Integrate **AdMob + AppLovin** mediation (~52% combined Android share). | US Android rewarded video clears **$16.49 eCPM** (Tier-1 range **$15–$40**, Tenjin/AppLovin 2026); India rewarded video clears **~$2.43 eCPM** (Lumikai 2026). |
| **2** | **One-Time Regional IAP ("Pro / Ad-Free + Sandbox Lab+")** | Permanent Ad-Free + full Sandbox Lab gravity/drag/spring sliders + Void/Blueprint Pro themes. Zero subscriptions. | Priced via Google Play regional PPP: **₹99 in India** (80% pay via UPI) and **$2.99 in Tier-1**. Enrolled in Google Play's **15% service fee tier** on the first **$1M USD** annual earnings (30% above $1M). |
| **3** | **Procedural Cosmetic Packs** | Pure-`Canvas` vector trails (Plasma Ribbon, Spectrum Wave, Cosmic Singularity) and custom runner silhouettes—0% gameplay advantage, 1-run free preview. | ₹29–₹79 (India) / $0.99–$1.99 (Tier-1). Near-zero marginal cost and zero APK bloat. |
| **4** | **Natural-Break Supplementary Interstitials** | Shown *only* to non-paying, non-rewarded-engaged veterans after Day 2 at genuine session breaks (never mid-run or during onboarding). | **$5–$15 eCPM** in Tier-1 markets; captures incremental revenue from players who never tap rewarded videos while protecting FTUE retention. |
| **5** | **STEM / Classroom Lab Edition (B2B / Education)** | Ad-free school-safe license with preset high-school mechanics labs (Pendulum Tension, Hooke's Law, Terminal Velocity) and **CSV telemetry export**. | Direct institutional/EdTech licensing or Google Play for Education distribution—high-trust recurring B2B upside. |
| **6** | **Creator & Branded Weekend Seeds** | Partner with STEM YouTubers, physics creators, or tech/gaming brands to sponsor themed weekend Global Seeds (e.g., *"Mars Gravity Challenge"*). | Fixed sponsorship fees + massive organic download spikes with $0 paid UA spend. |
| **7** | **Web Teaser Funnel & Cross-Platform KMP Expansion** | Free 1-swing browser demo hosted on Firebase Hosting drives Android Play Store installs; post-MVP **Kotlin Multiplatform (KMP)** iOS port unlocks Apple App Store ($19.63 US iOS rewarded video eCPM). | Doubles Tier-1 ARPDAU without rewriting the pure-Kotlin physics core. |

### 7.2 Illustrative Monthly Revenue Model (Blended Global Traffic)
*Assumptions (illustrative estimates grounded in 2026 benchmarks): 30% DAU/MAU ratio; 25% Tier-1 traffic (blended $16 rewarded eCPM) + 75% Emerging Market traffic (blended $2.40 rewarded eCPM) = ~$5.80 blended eCPM; 1.8 rewarded impressions/DAU/day; 1.5% monthly IAP conversion at $1.80 net blended ARPU after Google Play's 15% fee tier.*

| Scale Tier | Monthly Active Users (MAU) | Daily Active Users (DAU) | Est. Monthly Ad Revenue | Est. Monthly Net IAP Revenue | Est. Total Monthly Net Revenue |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Indie Traction** | 100,000 | 30,000 | ~$9,400 | ~$2,700 | **~$12,100 / mo** |
| **Breakout Hit** | 1,000,000 | 300,000 | ~$94,000 | ~$27,000 | **~$121,000 / mo** |
| **Global Phenomenon** | 10,000,000 | 3,000,000 | ~$940,000 | ~$270,000 | **~$1.21M / mo** |
| **500M-Download Tier** | 50,000,000 | 15,000,000 | ~$4.7M+ | ~$1.35M+ | **~$6.0M+ / mo** |

*(Note: Actual revenue varies widely by geo mix, D7/D30 retention, ad fill rate, and regional pricing. Firebase Blaze infrastructure costs at scale remain a small fraction of revenue when Firestore reads are cached via summary documents.)*

---

## 8. What Comes After the MVP (Post-MVP Roadmap: v1.1 to 500M Scale)

Shipping the v1.0 MVP proves **core physics joy and Day-1 retention**. Everything after MVP is sequenced strictly to compound retention, monetization, and global scale:

### Stage 1: v1.1 — Retention & Viral Multipliers (Months 2–3, Still Inside AI Studio)
- **Deterministic Ghost Replay (~2 KB)**: Record tap-down/tap-up tick numbers so players can race their Personal Best Ghost, Friend Seed Ghosts, and spectate the Daily #1 world record run at 0.5x or 1.0x speed.
- **30-Stage "Newton Trials" Campaign**: Handcrafted bite-sized physics puzzles (each teaching one real concept: *Apex Release*, *Angular Whip*, *Bungee Transfer*, *Terminal Velocity Tuck*).
- **Zero-Internet "Pass & Play" Mode**: 2-to-4 player local couch/road-trip tournament on a single Android phone.
- **15-Language Localization & Android Go Lite Mode**: Translate the compact ~60-string `strings.xml` (Hindi, Bengali, Spanish, Portuguese, Indonesian, Arabic, Russian, Japanese, Korean, etc.) and auto-enable 32-particle Lite Mode on low-RAM devices.

### Stage 2: v1.5 — Export to Android Studio & Full Monetization Engine (Months 4–6)
- **ZIP Export from AI Studio → Android Studio + GitHub CI**: Graduate cleanly from AI Studio's single-module builder to full Android Studio with automated GitHub Actions running your pure-Kotlin physics unit tests on every commit.
- **Monetization & Play Store Growth**: Integrate **Google Play Billing** (regional UPI pricing + 15% fee tier enrollment) and **AdMob + AppLovin** rewarded-first mediation. Run continuous **Google Play Store Listing A/B Experiments** on icons, screenshots, and trailer pacing.
- **Stratosphere "Gravity Well" Biome (1,500m+)**: Add Newtonian inverse-square orbital anchors ($F = G\frac{m_1 m_2}{r^2}$) so players seamlessly transition from pendulum swinging into real orbital slingshots.
- **Optional Gemini Helium AI Physics Coach**: Wire **Firebase AI Logic** (`gemini-helium` at `minimal`/`low` thinking with Blaze spend caps) so players can tap *"Analyze My Run"* for a sharp 1-line coaching breakdown of their real release angles and G-forces.

### Stage 3: v2.0 — 50M to 500M Global Platform (Months 7–18)
- **Kotlin Multiplatform (KMP) iOS Launch**: Share the exact pure-Kotlin `physics/` and `world/` packages unchanged onto iOS (SwiftUI/Metal renderer) so Android and iPhone friends compete on the exact same Daily Global Seed.
- **Physics Sandbox Lab Creator Economy**: Let players tune full physics presets ($g$, $\rho$, wind vectors, restitution, bungee $k$), generate shareable seed links, and vote on the **Community Seed of the Week**.
- **Seasonal Physics Modifiers & Live-Ops**: Lightweight server-driven remote configs (Firebase Remote Config) triggering global weekend events (*Moon Gravity Weekend*, *Monsoon Hurricane*, *Zero-Drag Hyper Sprint*) without requiring app store binary updates.
- **Cloud Autoscaling**: Upgrade Firebase to Blaze with Cloud Functions aggregating Top-100 leaderboards every 60 seconds, keeping Firestore read costs minimal even at 15M+ DAU.
