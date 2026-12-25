# Apex Sling — Project State Ledger (<80 lines)

## Platform & Identity
- Stack: Kotlin + Jetpack Compose `Canvas` + Coroutines + `DataStore` (single-activity, no NDK, no XML layouts)
- App ID: `com.aistudio.apexsling.kqxmvz` | Namespace: `com.example` | Name: `Apex Sling`
- Permissions: `android.permission.VIBRATE` only (zero invasive permissions)
- Icon: Custom adaptive vector-style icon (`#07132B` bg + glowing cyan/crimson arc)

## Completed Files (Sprints 1–3)
- `physics/` (pure Kotlin, 0 Android imports): `Vec2.kt`, `PhysicsConstants.kt`, `PhysicsBody.kt`, `TetherConstraint.kt`, `CollisionSolver.kt`, `PhysicsWorld.kt`
- `world/` (pure Kotlin, 0 Android imports): `SeededRng.kt`, `BiomePalette.kt`, `ReachabilityValidator.kt`, `ChunkGenerator.kt`
- `state/`: `GameState.kt`, `RunTelemetry.kt`, `GameViewModel.kt`
- `feedback/`: `ProceduralAudio.kt` (zero-asset PCM + audio ducking), `HapticEngine.kt` (API 24–37)
- `data/`: `LocalPreferences.kt` (`DataStore`, `VisualTheme`, `SpeedUnit`, `TetherUnlockRules`)
- `ui/render/`: `ParticlePool.kt`, `TrailPool.kt`, `GameCanvas.kt`, `PhysicsVisionHud.kt`
- `ui/screens/`: `GameScreen.kt`, `TetherAndSettingsSheet.kt`
- Tests: `PhysicsEngineUnitTest.kt` (7 tests) + `Sprint3ProgressionUnitTest.kt` (3 tests)

## 6-Sprint MVP Checklist
- [x] **Sprint 0**: Blueprint analysis, `/goal`, package scaffold, custom icon
- [x] **Sprint 1**: Pure-Kotlin Velocity Verlet physics (polar S1 rigid swing), world gen, 7 tests
- [x] **Sprint 2**: Zero-alloc Compose `Canvas`, pools (128/32 sparks, 64 trail, 6-node scarf), raw touch, Physics Vision HUD
- [x] **Sprint 3**: Procedural audio, haptics, `DataStore`, 4 tether materials, Void OLED/Daylight themes, PB ribbon, accessibility toggles
- [ ] **Sprint 4**: Firebase Auth + Firestore Daily Global Seed, App Check, PNG scorecard share
- [ ] **Sprint 5**: `/delusional-opt` (<4ms draw), edge-case hardening, allocation guard test

## Verification Status (Empirical Results — Sprint 3)
- Zero Android imports in `physics/` & `world/`: **CONFIRMED**
- Static alloc audit (`GameCanvas.kt` draw scope): **0** `Path`/`Paint`/`Brush`/`Stroke`/`List`/`BlurMaskFilter`
- `PhysicsEngineUnitTest` (7/7): **PASS** (`energyDrift max=0.0015% final=0.0001%`, `tensionDiff=0.0000 N`, `chunks=60 unreachable=0`)
- `Sprint3ProgressionUnitTest` (3/3): **PASS** (all 4 unlocks, snap blocked Kevlar, `10m/s -> 36.0 km/h / 22.4 mph`, OLED `#000000`)
- `compile_applet`: **Build succeeded**

## Active Blockers / Unverified Gaps
- Real-device WebUSB audio/haptic feel & physical GPU frame timing unverified.

## Next Milestone
- Sprint 4: Firebase Auth, Daily Global Seed (UTC + custom seed codes), anti-cheat Firestore Top-100 summary doc, App Check, PNG scorecard share.
