# Apex Sling — Project State Ledger (<80 lines)

## Platform & Identity
- Stack: Kotlin + Jetpack Compose + Coroutines (single-activity, no NDK, no XML layouts)
- App ID: `com.aistudio.apexsling.kqxmvz` | Namespace: `com.example` | Name: `Apex Sling`
- Icon: Custom adaptive vector-style icon (`#07132B` bg + glowing cyan/crimson arc)

## Completed Files (Sprint 1)
- `physics/` (pure Kotlin, zero Android imports): `Vec2.kt`, `PhysicsConstants.kt`, `PhysicsBody.kt`, `TetherConstraint.kt`, `CollisionSolver.kt`, `PhysicsWorld.kt`
- `world/` (pure Kotlin, zero Android imports): `SeededRng.kt`, `BiomePalette.kt`, `ReachabilityValidator.kt`, `ChunkGenerator.kt`
- `state/`: `GameState.kt` (`sealed interface`), `RunTelemetry.kt`
- `ui/theme/`: `Color.kt`, `Theme.kt` (Dawn Canyon dark M3 palette)
- `MainActivity.kt`: Edge-to-edge Sprint 1 launch shell with live boot verification readout
- `app/src/test/java/com/example/PhysicsEngineUnitTest.kt`: 7 deterministic unit tests

## 6-Sprint MVP Checklist
- [x] **Sprint 0**: Blueprint analysis, `/goal` alignment, package scaffold, custom icon
- [x] **Sprint 1**: Pure-Kotlin Velocity Verlet physics, RATTLE tether, world gen, 5+ tests
- [ ] **Sprint 2**: Zero-alloc Compose `Canvas`, raw `pointerInput`, scarf/spark pools, Physics Vision HUD
- [ ] **Sprint 3**: 4 Biomes, 4 Tether Materials (`DataStore`), procedural audio, haptics, <350ms restart
- [ ] **Sprint 4**: Firebase Auth + Firestore Daily Global Seed, App Check, PNG scorecard share
- [ ] **Sprint 5**: `/delusional-opt` (<4ms draw), edge-case hardening, Android Go Lite Mode

## Verification Status (Empirical Results — Sprint 1)
- Zero Android imports in `physics/` & `world/`: **CONFIRMED** (`grep` clean)
- `energyConservationTest`: **PASS** (drift max `0.0015%`, final `0.0001%`, peak `2060.1 N`)
- `tensionSnapThresholdTest`: **PASS** (diff `0.0000 N`, snapped tick 3, bungee survived)
- `hookesSpringDampingTest`: **PASS** (`135.00 N` exact, `62.2%` energy dissipated)
- `sweptCollisionNoTunnelingTest`: **PASS** (`60/120 m/s` zero tunnel, exact restitution)
- `deterministicSeedReachabilityTest`: **PASS** (3 seeds, 60 chunks, 467 anchors, 0 unreachable)
- `angularMomentumReelInAndTuckDragTest` + `nanAndZeroVectorGuardTest`: **PASS**

## Active Blockers
- None yet.

## Next Milestone
- Sprint 2: Interactive zero-allocation Compose `Canvas` gameplay vertical slice.
