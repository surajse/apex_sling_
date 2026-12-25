# Apex Sling — Project State Ledger (<80 lines)

## Platform & Identity
- Stack: Kotlin + Jetpack Compose `Canvas` + Coroutines (single-activity, no NDK, no XML layouts)
- App ID: `com.aistudio.apexsling.kqxmvz` | Namespace: `com.example` | Name: `Apex Sling`
- Icon: Custom adaptive vector-style icon (`#07132B` bg + glowing cyan/crimson arc)

## Completed Files (Sprints 1–2)
- `physics/` (pure Kotlin, 0 Android imports): `Vec2.kt`, `PhysicsConstants.kt`, `PhysicsBody.kt`, `TetherConstraint.kt`, `CollisionSolver.kt`, `PhysicsWorld.kt`
- `world/` (pure Kotlin, 0 Android imports): `SeededRng.kt`, `BiomePalette.kt`, `ReachabilityValidator.kt`, `ChunkGenerator.kt`
- `state/`: `GameState.kt` (`sealed interface`), `RunTelemetry.kt`, `GameViewModel.kt`
- `ui/render/`: `ParticlePool.kt`, `TrailPool.kt`, `GameCanvas.kt`, `PhysicsVisionHud.kt`
- `ui/screens/`: `GameScreen.kt` (edge-to-edge, raw `pointerInput`, `BackHandler`, Spacebar/Gamepad A)
- `MainActivity.kt` (wired to `GameScreen` + `GameViewModel`)
- `app/src/test/java/com/example/PhysicsEngineUnitTest.kt`: 7 deterministic unit tests

## 6-Sprint MVP Checklist
- [x] **Sprint 0**: Blueprint analysis, `/goal`, package scaffold, custom icon
- [x] **Sprint 1**: Pure-Kotlin Velocity Verlet physics (polar S1 rigid swing), world gen, 7 tests
- [x] **Sprint 2**: Zero-alloc Compose `Canvas`, pools (128/32 sparks, 64 trail, 6-node scarf), raw touch, Physics Vision HUD
- [ ] **Sprint 3**: 4 Biomes polish + Void OLED/Daylight themes, 4 Tether Materials (`DataStore`), procedural audio, haptics, PB finish banner
- [ ] **Sprint 4**: Firebase Auth + Firestore Daily Global Seed, App Check, PNG scorecard share
- [ ] **Sprint 5**: `/delusional-opt` (<4ms draw), edge-case hardening, allocation guard test

## Verification Status (Empirical Results — Sprint 2)
- Zero Android imports in `physics/` & `world/`: **CONFIRMED**
- Static alloc audit (`GameCanvas.kt` + `PhysicsVisionHud.kt` draw scope): **0 per-frame `Path`/`Paint`/`Stroke`/`List`/`BlurMaskFilter`** (sky `Brush` cached per 10m bucket)
- `energyConservationTest`: **PASS** (`maxDrift=0.0015%`, `finalDrift=0.0001%`, `peakTension=2060.1 N`)
- `tensionSnapThresholdTest`: **PASS** (`diff=0.0000 N`, tick 3 snap, bungee survived 60 ticks)
- `hookesSpringDampingTest`: **PASS** (`135.00 N`, `62.2%` dissipated)
- `sweptCollisionNoTunnelingTest`: **PASS** (`rubber60=-55.20`, `steel120=-90.00`, `cushion40=-8.00`)
- `deterministicSeedReachabilityTest`: **PASS** (3 seeds, 60 chunks, 467 anchors, 0 unreachable)
- `angularMomentumReelInAndTuckDragTest` + `nanAndZeroVectorGuardTest`: **PASS**
- `compile_applet`: **Build succeeded**

## Active Blockers / Unverified Gaps
- Real-device touch latency & visual frame timing unverified (test via WebUSB after Sprint 2 preview).

## Next Milestone
- Sprint 3: Procedural audio, haptics, `DataStore` offline saves, 4 unlockable tether materials, OLED/Daylight themes, PB finish banner.
