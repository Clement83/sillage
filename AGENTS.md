# Sillage — instructions for agents

Android companion app for singletrack (internal code name: `singletrackCompanion`). It records a
mountain-bike ride without any network, drops key moments in one tap, exports as GPX/KML and, optionally,
talks to a singletrack server (outings, paired account, track upload, offline maps).

Developed on Clément's machine (no agentRunner). The Kanboard board is both the spec and the tracker.

## Non-negotiable principles

- **Independence**: Sillage and singletrack each work without the other. With no server (or an old
  one), everything local stays usable; network features degrade cleanly. Usage logic (suggesting an
  outing, syncing or not) lives in the app, never as a rule added on the server for the app.
- **Recording never depends on the network.** Recording, key moments, export and import work in
  airplane mode, without an account. singletrack is optional.
- **F-Droid, not the Play Store**: no proprietary dependency. No Google Play Services (location through
  `LocationManager`), no ML Kit (QR through ZXing), no Firebase/FCM. Before adding a dependency, check
  its license and that it pulls in nothing proprietary.
- **AGPL v3 or later**, public repository. No secrets and no private addresses in the repository.
  Third-party code keeps its own license and is listed in the README.
- `applicationId` = `io.github.clement83.sillage`, **never to be changed** (F-Droid would treat it as a
  new app).
- No default singletrack server and no server address hard-coded in the app: the URL comes from the
  Settings, a pairing QR code or an outing's link.
- OpenTopoMap for display only: **never bulk-prefetch tiles** (terms of use).

## Stack

- Kotlin 2.2, Jetpack Compose (Material 3), navigation-compose, AGP 8.13, Gradle 8.14 (wrapper).
- minSdk 26, compile/targetSdk 36. Versions in `gradle/libs.versions.toml`.
- Map: MapLibre Native Android (`org.maplibre.gl:android-sdk`).
- Persistence: Room (recordings, points, key moments), DataStore (settings).
- Manual dependency injection: `AppContainer`, created by `SillageApp`.
- `MainActivity` extends `AppCompatActivity` for per-app language on Android 13+.

## Code layout (`app/src/main/java/io/github/clement83/sillage/`)

- `settings/` settings (DataStore) and URL validation.
- `map/` MapLibre integration (`MapView` lifecycle, styles).
- `ui/` Compose screens, one folder per screen; `ui/theme/` colors.
- Pure logic (geo computations, filtering, GPX/KML) goes into functions with no Android dependency,
  covered by JVM unit tests (`app/src/test`).

## Commands

```sh
./gradlew assembleDebug testDebugUnitTest   # build + unit tests
./gradlew lintDebug                         # lint (run by the CI)
./gradlew installDebug                      # install on the connected phone (adb)
```

The Android SDK is in `~/Android/Sdk` (`local.properties`, not versioned). Android Studio is not
needed.

## Copy and language

- All visible text goes through `strings.xml`: English in `values/`, French in `values-fr/`. Every new
  string exists in both.
- The French copy addresses the user with the informal "tu".
- All visible text follows the `ux-writing` skill (`.claude/skills/ux-writing/`): short, no technical
  detail and no server address, buttons as "verb + object", errors as "what happened + what to do".
- README, code comments and commit messages in English.

## Test device

Clément's phone: **Unihertz Jelly 2**, Android 11 (API 30), 480×854 screen at 220 dpi (about
349×621 dp). Every screen must stay usable at that size: no clipped content, action buttons at least
48 dp (64 dp for the key moment, usable with gloves).

## Kanboard — tracking

- **Kanboard project**: sillage (`project_id: 56`). Server side: singletrack (`project_id: 54`).
- **Always follow the singletrack board (`project_id: 54`) too.** The `/api/app/*` routes, the releases
  and the production version (`/api/health`) are tracked there. Looking at the sillage board alone gives
  an incomplete picture.
- A feature that involves the server only works after the matching singletrack release: check the
  [MEP] ticket (and `/api/health`) before announcing that it works.
- Columns: BACKLOG → TODO → WIP → HUMAN REVIEW → DONE. Taking a ticket = moving it to WIP; done on the
  code side = HUMAN REVIEW, with a comment saying what is done, what remains to check on the phone, and
  any deviation from the spec.
- Order: standalone Phase 1 (without singletrack) first, then Phase 2 (see epic #1732).
- A decision made in a comment must also be copied into the ticket's description.
