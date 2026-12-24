# CLAUDE.md

Guidance for AI assistants (Claude Code and others) working in this repository.

## What Personae is

**Personae** (user-facing name; the GitHub repository and internal
Gradle/package identifiers remain `lifegame` for upgrade compatibility
— see "Naming" below) — "A customizable app to gamify habits and
objectives." A native Android app whose reward language is
**relationship**, not points. The user authors a small pantheon of
personifications (**daemons**) that ask things of them in a voice
they wrote themselves.

The product thesis, entity model, loop, MVP cut, and risks live in
[`docs/design/daemons-and-quests.md`](docs/design/daemons-and-quests.md).
**Read it before changing core mechanics.** If something in this CLAUDE.md
conflicts with the design doc, the design doc wins for product
decisions; this file wins for engineering conventions.

## Project status

The whole plan in
[`docs/design/critica-y-plan-post-v0.0.18.md`](docs/design/critica-y-plan-post-v0.0.18.md)
is built (v0.0.19 to v0.1.0). Older design docs describe attention, levels,
decay and streaks; those no longer exist. Per-voice pages are in
[`docs/design/voices.md`](docs/design/voices.md).

**The day.** `AskPlanner` picks at most five asks (three per daemon, one for
everybody but the week's leader, one on a "small" day). It is pure and stable
through the day. Every ask takes *done*, *smaller* or *not today*; three
refusals in a row make the daemon ask whether the act still belongs. Anything
else sits behind "I can do more". `DailyViewModel` + `DaemonDay` serve both
Today and the daemon's own page.

**Pacts.** `major_quests` rows are pacts. They ripen by `ripenDays` of
*company* (distinct days in `act_log`; slow acts count for more, never for
more days than have passed) or by a milestone act. `closePact` pays a wish
only if ripe, writes a Scripture entry and opens the next round with every
unfinished act, so leaving an audience midway loses nothing.

**The bond** (`domain/bond`). Five stages, derived from company and pacts,
never lost. `stageSeen` marks what has been celebrated; each new stage brings
one wish. `Memories` feeds recollections, admissions, gossip, the one secret
and the user's own line into greetings, from records only.

**Coming and going.** `noteVisit` runs once per local day. After three days
without a visit one daemon asks how to go on (`awaySince`, `answerReturn`).
`NudgePolicy`: one message a day for the whole pantheon, none after three days
away, one letter on day seven, then silence.

**The council** (`domain/Council.kt`). Sundays, open until Tuesday. Two
daemons have a conversation, the user may put a word in and picks who leads.
Conversations are written whole, per pair of voices, in
`resources/scenes/en/<a>+<b>.json` (`Scenes`): never assemble one from
separate lines. A scene knows only who had something done for them (`when`);
the screen lists the acts, so nobody in it announces them.

**Rest.** Pacts can rest (`pausedAt`) and be called back; daemons can be laid
to rest (`retiredAt`) and keep their Scripture. Use `getActive()` wherever a
daemon might be asked to speak; `getAll()` is for backups and the council.

**Dialogue** has two sources. `lines/*.kt` + `DialogueEngine`: predicate-gated
openers, nudges and closing lines. `VoiceBook` + `resources/voices/en/*.json`:
what a voice says at moments the app creates. New writing goes to the JSON
files, base files or `EverydayLines.kt`; the 200 files in `lines/themed/` are
**frozen** and `RetiredLines` silences the ones that failed review. Rule: *a
line may state only what its trigger proves.* Never shame, moralise about
food, prescribe, or guess why someone was away.

**Design system** (`ui/theme`, `ui/common`). Every colour role is set
(`PaletteTest`); each voice owns an accent. Grenze (`SpeechStyle`, via
`spoken()`) is for daemons, Alegreya Sans for the app. `DaemonPortrait` draws
faces as lines so they can show a `Mood` or draw themselves. `HoldButton` times
the hold itself, so it still works with animations turned off. One request at
a time: return, council, permission on Today; stage, audience, boon, doubt
within a daemon.

**Data.** Room v14, backup format v7. `act_log` is the history everything else
is derived from: never drop rows from it except through undo.

Not built: undo for Vanish daemon; regions other than Barcelona; COMPLETION
and SCREEN corpus lines (authored, never requested); translations.

## Tech stack

- **Kotlin 2.0.21** with the Kotlin **Compose** compiler plugin (not the
  old AGP-managed `composeOptions { kotlinCompilerExtensionVersion }`).
- **AGP 8.7.3**, **Gradle 8.11.1** (pinned in
  `gradle/wrapper/gradle-wrapper.properties`).
- **Jetpack Compose** with Material 3, Compose BOM `2024.12.01`.
- **Navigation Compose** for the graph in `ui/nav`.
- **Room 2.6.1** via **KSP** (`com.google.devtools.ksp`) — *not* kapt.
- **kotlinx.serialization 1.7.3** for the JSON backup format. Room
  entities carry `@Serializable` directly (single source of truth);
  `BuildConfig.VERSION_NAME` stamps the export.
- **Manual DI**: `LifegameApplication.repository` is the single source.
  No Hilt yet. Don't introduce it until a second component needs it.
- **JDK 17** target; the CI matrix is JDK 17 on `ubuntu-latest`.
- **minSdk 26**, **target/compileSdk 35**.

All versions live in `gradle/libs.versions.toml`. Add new dependencies
there with a named alias and reference them via `libs.x.y` in
`app/build.gradle.kts`.

## Repository layout

```
app/src/main/java/com/grcarmenaty/lifegame/
├── LifegameApplication.kt, MainActivity.kt
├── data/                 # Room entities, DAOs, migrations, Transactor
├── domain/
│   ├── PantheonRepository.kt, AskPlanner.kt, Council.kt, LocalDay.kt, Backup.kt
│   ├── bond/             # stages, memories
│   ├── calendar/         # Catalan holidays
│   ├── catalog/          # quest library, one file per theme
│   ├── dialogue/         # engine, predicates, VoiceBook, lines/
│   └── notify/           # NudgePolicy, worker, prefs
└── ui/                   # nav, theme, common, daily, daemon, audience,
                          # council, summoning, settings
app/src/main/resources/voices/en/   # one JSON file per voice
app/src/main/resources/scenes/en/   # one JSON file per pair of voices
app/schemas/                        # exported Room schemas
docs/design/                        # plan, voices, older designs
```

## Development workflows

All commands assume the repo root.

- Configure / sanity-check: `./gradlew :app:tasks`
- Build debug APK: `./gradlew :app:assembleDebug`
- Build release APK (signed with the committed keystore): `./gradlew :app:assembleRelease`
- Kotlin compile only (faster than full build): `./gradlew :app:compileDebugKotlin`
- JVM unit tests: `./gradlew test`
- Lint: `./gradlew :app:lint`
- Install on connected device: `./gradlew :app:installDebug`

**Wrapper note:** `gradlew` and `gradle/wrapper/gradle-wrapper.jar` are
committed. If they go missing, regenerate with `gradle wrapper
--gradle-version 8.11.1 --distribution-type bin`.

### MANDATORY pre-push build discipline

**`./gradlew :app:tasks` only validates Gradle configuration. It does
NOT run the Kotlin compiler, KSP, or any Room schema validation.** It
will happily pass while the codebase has dangling references, missing
imports, removed types still being called, or schema-vs-entity drift.
The v0.0.10 release blew up on `compileReleaseKotlin` with seven
errors after I refactored a data class — `:app:tasks` had said the
project was "clean."

**Rule: before every push that touches `.kt`, `.kts`, schema, or
manifest files, run at minimum:**

```
./gradlew :app:compileDebugKotlin
```

This is fast (~30s incremental, ~2min cold) and catches the entire
class of "I renamed/removed a type but missed a caller" errors that
`:app:tasks` misses. For changes touching Room entities/DAOs/migrations,
also run `./gradlew :app:kspDebugKotlin` (Room schema validation) and
`./gradlew :app:testDebugUnitTest` (the dialogue and simulation tests).
For changes touching Compose, prefer `:app:assembleDebug` which
exercises resource processing too. CI and the release workflow run
`testDebugUnitTest`, so a red test blocks a release.

**Android SDK requirement:** the SDK is not always present in the
ephemeral sandbox. Install with:
```
mkdir -p /tmp/android-sdk/cmdline-tools && cd /tmp/android-sdk/cmdline-tools
curl -sSL https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -o cmdline.zip
unzip -q cmdline.zip && mv cmdline-tools latest
export ANDROID_HOME=/tmp/android-sdk
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
yes | sdkmanager --licenses >/dev/null
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
echo "sdk.dir=/tmp/android-sdk" > local.properties
```
The `local.properties` is gitignored. Clean it up before commit if
needed.

**Common refactor-time failure modes the rule catches:**
1. Removed a data class field → all read sites are stale references.
2. Renamed a property → call sites unresolved.
3. Removed a top-level type → composables still take it as a parameter.
4. Removed an enum value → `when` statements lose exhaustiveness.
5. Renamed/moved a function → callers fail import resolution.
6. Added a Room entity field without a matching migration ALTER →
   schema mismatch (caught by `kspDebugKotlin` + runtime validator).

**This rule is unconditional. There is no class of edit small enough
to skip it for.** A one-line cosmetic edit can break compilation
(e.g., changing a `when` branch on a sealed class). The build cost is
trivial compared to a failed release and the recovery turn it forces.

### Naming

- **User-facing app name** (Android launcher label, README headline,
  CLAUDE.md headline): **Personae**.
- **GitHub repository slug**: `lifegame` (stays — renaming the repo
  would break every commit URL, the release workflow's existing tags,
  every previously-shipped APK download link).
- **Gradle root project name** (`settings.gradle.kts`): `personae`
  (renamed v0.0.11). Internal-only; affects `:app` module paths in
  `./gradlew` invocations? No — `:app` stays `:app`. Affects nothing
  user-visible.
- **Android `applicationId` and Kotlin package** (`com.grcarmenaty.lifegame`):
  unchanged. Changing them would make the new APK a different app
  from Android's perspective (different launcher icon, no upgrade
  path over installed v0.0.10 builds) — which directly fights the
  in-place-update guarantee we set up with the stable keystore in
  v0.0.8. If a full package rename is wanted later, it'd be a
  deliberate one-time uninstall cost like v0.0.7 → v0.0.8 was.
- **Database file** (`lifegame.db`): unchanged for the same upgrade-
  compat reason.
- **Keystore file** (`app/lifegame.keystore`): unchanged. The
  filename doesn't appear in the APK; renaming it would require
  updating `signingConfigs.release.storeFile` and adds zero value.

## CI / Release

- **`.github/workflows/ci.yml`** runs on every push to `main` and
  `claude/**`, and on every PR. Builds a debug APK and uploads it as a
  workflow artifact (`lifegame-debug-<sha>`).
- **`.github/workflows/release.yml`** cuts releases two ways:
  - **Auto** — on every push to `main`, it reads `versionName` from
    `app/build.gradle.kts`; if tag `v<version>` doesn't exist yet, it
    builds the release variant and publishes a GitHub Release, creating
    the tag from inside Actions via `GITHUB_TOKEN`. So bumping the
    version and merging to `main` *is* the release.
  - **Manual** — pushing a `v*` tag yourself always releases that
    commit (fallback path; useful for re-releasing or tagging an
    arbitrary ref).
  Either way the APK is attached with auto-generated notes.

**Signing:** the `release` build type is wired to a **stable keystore
committed to the repo** at `app/lifegame.keystore` (since v0.0.8). All
credentials are intentionally public (`storePassword = keyPassword =
"lifegame"`, alias `lifegame`). This is fine because:

- The app is distributed via GitHub Releases, not Play Store.
- The keystore lets Android verify "this update is from the same
  app" — that's the whole purpose. The previous setup used the AGP
  auto-generated `~/.android/debug.keystore`, which on CI was a fresh
  random keystore per run, breaking in-place updates.
- A stable keystore committed in the open is exactly equivalent in
  threat model to Android's standard `debug.keystore` (everyone has
  it, password is "android"). Anyone who wants to sign a malicious
  APK can do so trivially with their own keystore anyway; the
  signature only ever matters to the user's existing install
  accepting an update.

**To upgrade from v0.0.7 to v0.0.8 you must uninstall once** — the
signature differs from earlier CI-debug-keystore builds. v0.0.8
onward installs in place forever.

**If you ever ship to Play Store**, swap to a private keystore via
GitHub Actions secrets:

1. Generate a fresh keystore: `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias lifegame`
2. Base64-encode it and store as the GitHub secret `RELEASE_KEYSTORE_B64`.
3. Store `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`,
   `RELEASE_KEY_PASSWORD` as secrets.
4. In `app/build.gradle.kts` `signingConfigs.release`, read from
   `System.getenv("RELEASE_KEYSTORE_PATH")` etc.
5. Decode the keystore in `release.yml` before `assembleRelease`,
   delete `app/lifegame.keystore`, re-ignore it.

To cut a release, bump the version and merge to `main`:

```
# edit app/build.gradle.kts: versionName = "0.0.2"
git commit -am "Bump versionName to 0.0.2"
git push origin <branch>   # then merge/push to main
```

The push to `main` triggers the release. Pushing a `v*` tag manually
still works as a fallback.

## Conventions

- **Language:** Kotlin, official style. ktlint/detekt not yet wired up
  — propose one when adding it; commit the config alongside.
- **UI:** Jetpack Compose only. Don't introduce XML layouts.
- **Async:** coroutines + `Flow`. No RxJava.
- **DI:** manual via `LifegameApplication`. Don't add Hilt yet.
- **Persistence:** Room for structured data; DataStore (Preferences)
  for settings when we need them. No raw `SharedPreferences`.
- **Tests:** Robolectric runs the real repository on an in-memory DB via
  `TestPantheon` (movable clock). `NinetyDaysTest` lives 90 days with each
  voice: run it after touching the engine, corpus, nudges or lapse logic.
- **Schema migrations:** add the version to `MigrationTest`. From v2 onwards `exportSchema = true` and the
  KSP arg `room.schemaLocation = $projectDir/schemas` writes JSON
  schemas under `app/schemas/`. Commit the v_N_ JSON when bumping the
  schema version and write a hand-rolled `Migration` that matches it
  byte-for-byte (recreate-table for column drops or FK-add, since
  SQLite < 3.35 can't drop columns natively and `ALTER ... ADD ...
  REFERENCES` is inert on existing rows). Don't ship destructive
  migrations.
- **Architecture:** single-module. Split into feature modules only when
  build time or ownership demands it.
- **Voice presets:** a new preset needs an entry in `domain/VoicePreset.kt`,
  base lines, a JSON voice file with every `VoiceBook.Slot`, scenes with every
  other voice, and an accent. Lines are
  template-safe by default; the only sanctioned interpolations are
  `{label}` (personal dates) and `{quest}` (open minor title, must be
  quoted “{quest}” and gated on `HasOpenQuest` — lint-enforced).
- **Comments:** explain *why*, not *what*. Named identifiers describe
  what the code does.

## Files never to commit

Already in `.gitignore`; do not bypass it:

- `local.properties` (absolute SDK paths)
- `*.jks`, `*.keystore` (signing material — use GitHub secrets)
- `google-services.json` (Firebase config — may contain API keys)
- Anything under `build/`, `.gradle/`, `.idea/`

If a secret needs to be shared, route it through GitHub Actions secrets
or Gradle properties — never check it in.

## Git workflow

- `main` is the default branch.
- AI-generated work goes on the harness-assigned `claude/...` branch.
- **Do not push to `main` directly.** Push to the assigned branch; the
  user opens the PR.
- Don't open PRs automatically unless explicitly asked.
- Commit messages explain *why*; the diff covers *what*.

## When updating this file

- Keep it short and current. Delete sections that no longer apply.
- If reality contradicts something here, **fix the doc** (or ask before
  changing code that's load-bearing).
- The design doc (`docs/design/daemons-and-quests.md`) is the source of
  truth for product decisions; this file is the source of truth for
  engineering conventions.
