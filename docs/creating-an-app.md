# Creating a new app

This repo is a foundation for many independent Android apps. A new app is a small module under
`apps/<name>/`. It holds the app's configuration, its brand resources, and one file that lists the
features it uses. The shared modules (`core/*`, and later `feature/*`) provide the rest: the launcher
activity, splash, theme, navigation, networking, storage and the design system.

The examples create an app named `globex`: sign-in, a local notes feature and the shared
settings. Creating an app touches only `apps/<name>/**` and `settings.gradle.kts`.

## 0. Before you start

- **Pick a short, lowercase name** for the module, e.g. `globex`. It becomes the Gradle path
  `:apps:globex` and the folder `apps/globex/`.
- **Know the app's backend.** Every app has its own backend, built from the backend starter
  (`../backend-api`):
  - **Shared-mode backend** (several tenants on one deployment): the tenant must exist. In the
    backend repo, run `npm run tenant -- create --slug globex --name "Globex"`. You'll set
    `api.tenant=globex`.
  - **Dedicated backend** (one tenant per deployment): leave `api.tenant` out. No `X-Client-Id`
    header is sent.

## 1. Create the folder

```
apps/globex/
  app.properties
  build.gradle.kts
  proguard-rules.pro       (app-specific R8 rules; the build always reads this file)
  lint.xml                 (lint settings for brand resources)
  src/main/AndroidManifest.xml
  src/main/kotlin/com/whitelabel/apps/globex/GlobexApp.kt
  src/main/kotlin/com/whitelabel/apps/globex/GlobexDefinition.kt
  src/main/res/            (icons, splash, brand colors; see step 3)
  src/test/kotlin/com/whitelabel/apps/globex/GlobexIdentityTest.kt
```

The quickest start is to copy `apps/showcase`, without its `build/` folder, then rename the
Kotlin package, the classes and every mention of Showcase:

```bash
# Never copy another app's signing material: each app signs with its own key.
rsync -a --exclude build --exclude signing.properties --exclude keys \
  --exclude '*.jks' --exclude '*.keystore' --exclude '*.p12' apps/showcase/ apps/globex/
cd apps/globex
for d in src/main/kotlin src/test/kotlin; do mv $d/com/whitelabel/apps/showcase $d/com/whitelabel/apps/globex; done
for f in $(find src -name 'Showcase*.kt'); do mv "$f" "$(echo "$f" | sed 's/Showcase/Globex/')"; done
# Text files only (GNU sed: -i without '')
grep -rl -i showcase --include='*.kt' --include='*.kts' --include='*.xml' --include='*.properties' . \
  | xargs sed -i '' -e 's/Showcase/Globex/g' -e 's/showcase/globex/g'
```

Then go through steps 2 to 7. The copied values are placeholders until you replace them.

## 2. `app.properties`: identity and API

The build validates this file and reports every problem at once, naming the file and key.

| Key | Example | Rule |
|---|---|---|
| `app.applicationId` | `com.whitelabel.globex` | Java package syntax; unique across apps |
| `app.name` | `Globex` | Launcher label. Any text; quotes and apostrophes are fine. No control characters |
| `app.versionCode` | `1` | Integer, 1..2100000000 |
| `app.versionName` | `1.0.0` | Non-blank |
| `app.deepLinkScheme` | `globex` | `^[a-z][a-z0-9+.-]*$`; unique across apps |
| `api.debug.baseUrl` | `http://10.0.2.2:3000/api/v1/` | Optional, together with `api.release.baseUrl`. `http` only to `10.0.2.2` or `localhost`; otherwise `https` |
| `api.release.baseUrl` | `https://api.globex.example/api/v1/` | Optional, together with `api.debug.baseUrl`. `https`, and not a local host |
| `api.tenant` | `globex` | Optional. The backend tenant slug, `^[a-z0-9][a-z0-9-]{1,62}$`. Needs the base URLs |
| `defaults.support.email` | `support@globex.example` | Optional |
| `defaults.legal.privacyPolicyUrl` | `https://globex.example/privacy` | `https` |
| `defaults.legal.termsUrl` | `https://globex.example/terms` | `https` |
| `defaults.features` | `catalog,profile` | Optional. Flagged features that are on when remote config is unavailable |
| `firebase.enabled` | `debug` | Optional: `false` (default), `true` or `debug`. `true` needs `apps/<name>/google-services.json` (or one per build type in `src/debug/` and `src/release/`, each from its own Firebase project) and the two AdMob app IDs below; `debug` runs a fake Firebase in Debug unless the Debug file and the ID exist. See [firebase.md](firebase.md) |
| `ads.android.appId`, `ads.ios.appId` | `ca-app-pub-1234567890123456~1234567890` | The app's AdMob app IDs (Google's consent SDK needs them). Required with `firebase.enabled=true` or `ads.enabled=true`; validated when present |
| `ads.enabled` | `debug` | Optional: `false` (default), `true` or `debug` (Debug builds, Google's test units). `true` needs both app IDs and `ads.android.banner.<placement>` / `ads.ios.banner.<placement>` units (`ads.android.native.<placement>` / `ads.ios.native.<placement>` for a native placement). See [ads.md](ads.md) |
| `ads.ios.requestTracking`, `ads.ios.trackingMessage` | `true`, `We use this to show relevant ads.` | Optional iOS App Tracking Transparency prompt; the message is required when it is on |
| `ads.nonPersonalized` | `true` | Optional: `false` (default) or `true`. Every ad request on both platforms asks for a non-personalized ad (AdMob's `npa=1`), unless a platform key below overrides it. See [ads.md](ads.md) |
| `ads.android.nonPersonalized`, `ads.ios.nonPersonalized` | `true` | Optional: `false` or `true`. Overrides `ads.nonPersonalized` for that platform only. See [ads.md](ads.md) |

- **Base URLs** are the versioned API root. A missing trailing `/` is added for you.
- **No backend:** leave out both base URLs (and `api.tenant`) for a local-only app. The shell then
  skips the startup config fetch, and the app refuses to start if its definition includes a feature
  that signs in or calls the API (`auth()`, or any entry with `requiresBackend`). Setting only one
  base URL is a build error.
- **Environment:** debug builds are `DEVELOPMENT` (with an `.debug` application ID suffix) and
  release builds are `PRODUCTION`.
- **More detail:** see [api-environments.md](api-environments.md).

## 3. Icon, splash and colors (`src/main/res`)

**Required** (the build fails without them):

| File | What it is |
|---|---|
| `mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml` | Adaptive launcher icon: background color, foreground and monochrome drawables |
| `drawable/ic_launcher_foreground.xml`, `drawable/ic_launcher_monochrome.xml` | The glyph, inside the 66dp safe zone of the 108dp canvas |
| `drawable/brand_splash_icon.xml` | Splash-screen icon |
| `values/*.xml` declaring `<color name="brand_splash_background">` and `<color name="ic_launcher_background">` | Splash and icon background |

**Optional:** any `brand_light_*`/`brand_dark_*` color role, the corner radii and the fonts. Anything you
leave out uses the design-system default. [branding.md](branding.md) lists every name and the
contrast rule. Android Studio's *Image Asset* tool can produce the icon files; export them into
`src/main/res`.

## 4. The two Kotlin files

```kotlin
// GlobexApp.kt: the Application class (named in the manifest) says what the app contains.
class GlobexApp : FoundationApplication() {
    override fun definition() = globexDefinition()
}
```

```kotlin
// GlobexDefinition.kt: everything the app contains, in one readable list.
fun globexDefinition(): AppDefinition = appDefinition {
    auth()                  // shared: sign-in gates the whole app
    notes()                 // app-specific feature (step 6)
    settings()              // shared: theme, language, notifications, about, sign out
    modules(globexModule)   // optional: the app's own Koin bindings (its repositories, …)
    startTab(NotesRoute)    // optional; defaults to the first tab
}
```

`FoundationApplication` starts the app's Koin graph from this definition: the shared layers, each
feature's module, then the app's own `modules(...)`.

- **Features:** each one you add is a single call, and the order is the order of the bottom-bar
  tabs.
- **Diagnostics:** debug builds get a diagnostics screen (identity, backend ping, design-system
  catalog) under Settings › About. It is not in release builds, and you don't add it. The shared features, their options and flag keys are listed in
  [shared-features.md](shared-features.md).
- **Sign-in:** `auth()` makes the whole app sign-in only. Features that need a session (profile,
  home, catalog) refuse to start without it, with a message naming `auth()`. Without `auth()` the
  app is public.
- **Tabs and the bottom bar:** an app needs at least one tab. The bottom bar (the iOS tab bar)
  appears when two or more tabs are visible, on both platforms; a one-tab app has none.
- **Firebase:** `firebase()` in the definition (with `firebase.enabled` in `app.properties`) gives the
  app remote values, analytics and crash reports behind the user's consent. Put
  `PrivacyChoicesRow()` in the app's own settings section. See [firebase.md](firebase.md).
- **Ads:** `ads { placement("home", underTab = HomeRoute) }` in the definition (with `ads.enabled` in
  `app.properties`) shows a banner under a tab, after consent and never on launch 1; `native("list")`
  declares a native ad the app shows as a list item (`rememberNativeAd` + `NativeAdItem`). Real units go
  in `ads.android.banner.<placement>` / `ads.ios.banner.<placement>` (`…native.<placement>` for native).
  See [ads.md](ads.md).
- **Remote flags:** a feature with a flag key can be switched off remotely. When the remote config
  is unavailable, it falls back to `defaults.features`.
- **Content gate (app lock):** see [Content gate](#content-gate-app-lock) below.

### Content gate (app lock)

An app can put its own lock screen in front of the whole app. It's optional: without it the shell
runs exactly as before. The app opts in with two halves, and startup fails when only one is there
(`contentGate() needs a ContentGate bound in the app's modules` /
`a ContentGate is bound but the app definition doesn't call contentGate()`):

```kotlin
fun globexDefinition(): AppDefinition = appDefinition {
    // …features…
    modules(globexModule)               // binds single<ContentGate> { get<GlobexLock>() }
    contentGate { GlobexLockRoot() }    // the lock screen (Compose)
}
```

On iOS it's `AppDefinition(…, lockScreen: { AnyView(LockView()) }) { … }` with the same Koin binding
(see [ios.md](ios.md#content-gate-app-lock)).

The app's `ContentGate` (shared Kotlin, `com.whitelabel.core.shell.model`) must keep this contract:

- `state` is `PENDING` until the app knows whether it's locked; the splash stays meanwhile. It must
  leave `PENDING` quickly and **never return to it** (it has no timeout: falling back to content
  would defeat the lock). Then `LOCKED` shows the lock screen and `OPEN` the app.
- `onAppForeground()` updates `state` **synchronously** (no suspend, no dispatch), so the first frame
  after returning is already the lock. Android calls it once at launch too and iOS doesn't; the
  result must not depend on that. `onAppBackground()` is the app going to the background (process
  level: not on rotation, not for one iPad scene).
- Bind it as a `single`: the lock screen, the shell and the lifecycle must hold the same instance.
  The shell resolves it once while the app starts (Android: `Application.onCreate`) and reads that
  instance afterwards, so creating it must be cheap and must not throw. A gate that fails to build
  fails startup; the app never runs unlocked because of wiring.
- `protectsAppSwitcher`: true while `PENDING` and whenever the lock is on. On Android the shell then
  hides the recents snapshot (API 33+ `setRecentsScreenshotEnabled(false)`, API 26–32 `FLAG_SECURE`,
  which also blocks the user's own screenshots; the shell clears only a `FLAG_SECURE` it set). On iOS the app draws its own switcher cover.
- The shell never unlocks: the lock screen does, through the app's own implementation.

What the lock holds: the lock **replaces** the app in composition, so nothing under it exists. No
screens, dialogs, sheets (Compose) or banners (so no ATT prompt either), and no deep link opens: a link that
arrives while locked waits and opens after unlock. Launch consent (UMP) waits for the first unlock.
A consent form already open when the app relocks is hidden under the lock on Android and shows
again after unlock. On iOS it stays open **under** the lock and is still there after unlock.

What survives a relock: the back stack, `rememberSaveable` state and ViewModels. Plain `remember`
state doesn't. Each unlock logs one `screen_view` for the current screen (the screen is viewed
again; screen name only).

On iOS the lock shows in its own window above everything the app presents. Sheets, full-screen
covers and SwiftUI alerts, confirmation dialogs and popovers the app's screens had open are dismissed
under it, so they are closed after unlock. Only controllers presented through UIKit
(`UIAlertController`, the share sheet, the UMP form) stay under the lock and are still there after
unlock. The lock window doesn't inherit the environment around `RootView`: inject what the lock
screen needs inside the `lockScreen` closure (see
[ios.md](ios.md#content-gate-app-lock)).

On Android, every window of the app besides the activity's own (Compose dialogs and bottom sheets,
View dialogs, `PopupWindow`s) is hidden from the moment the app goes to the background: on return the
system shows those windows before the gate can decide, so they would flash their old content above or
before the lock. A return the gate lets through (within its grace period) shows them again at once,
state kept; after a relock the composition's ones are gone and any other shows again after unlock.
Two cases are not covered yet and are tracked as a follow-up: a window created after the app went to
the background (for example a dialog a ViewModel event opens while the app is in the background), and
a hidden window something shows again while the app is in the background. Either can still flash on
return. On API 26–28 the hiding is best effort (it reads the window list by reflection; if that fails,
nothing is hidden).
Never put protected content in toasts or the system share sheet: they are not the app's windows.

## 5. Build file and manifest

```kotlin
// apps/globex/build.gradle.kts
plugins {
    id("whitelabel.android.application")
}

android {
    namespace = "com.whitelabel.apps.globex"
}

dependencies {
    implementation(project(":core:shell"))
    implementation(project(":feature:authentication"))   // one line per shared feature used
    implementation(project(":feature:settings"))
    implementation(project(":apps:globex:notes"))        // app-specific feature modules
}
```

```xml
<!-- src/main/AndroidManifest.xml: everything else comes from :core:shell. -->
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:name=".GlobexApp" />
</manifest>
```

Add the module, and any app-specific feature modules, to `settings.gradle.kts`:

```kotlin
include(":apps:globex")
include(":apps:globex:notes")
```

## 6. App-specific features

Put a feature that only this app needs in its own module under the app, e.g.
`apps/globex/notes/` (`:apps:globex:notes`). It may depend on any shared module, and never on
another app.

- **Public API:** the module exposes one DSL function (`fun AppDefinitionBuilder.notes()`), plus the
  route type if the definition must name it.
- **Everything else is `internal`:** screens, ViewModel and storage.
- **The pattern to copy:** see [adding-a-shared-feature.md](adding-a-shared-feature.md). An
  app-specific feature follows the same rules.

A feature like Globex's notes uses the shared JSON store from `:core:datastore`, the design-system
components and the shell's navigation. None of those modules know it exists.

## 7. Identity test

Put your values in `GlobexIdentityTest.kt` (step 1 copied it from `ShowcaseIdentityTest.kt` and renamed it). It asserts every `BuildConfig` field for
both build types, so a wrong URL or ID fails `scripts/check.sh` and CI.

## 8. End-to-end tests

Put them in `src/androidTest/kotlin/com/whitelabel/apps/<name>/e2e/`. The app plugin already runs
them in the real app, with a fresh Koin graph per test, against `:core:mockapi`'s in-memory backend,
so they need no server.
`apps/showcase/.../e2e/ShowcaseE2ETest.kt` is the example to copy.

- **Rules:** use `RuleChain.outerRule(FreshAppRule()).around(compose)`,
  with `createEmptyComposeRule()` and `ActivityScenario.launch(FoundationActivity::class.java)`.
  Each test then starts signed out, with fresh storage and a fresh backend.
- **Robots:** the shared screens already have robots in `com.whitelabel.core.testing.android.robots`.
  `SignInRobot(compose, appName = "<app.name>")` covers sign-in and registration,
  and `SettingsRobot` covers settings. Write a robot (`e2e/robots/`) only for the app's own screens.
- **Backend:** `private val backend: FakeBackend get() = GlobalContext.get().get()`, a getter, since
  each test gets a new one. Set it up,
  e.g. `backend.features["catalog"] = false`, before you launch; remote flags are read at start.
  Its seeded users are `alice@shared.test` and `bob@shared.test`, password `FakeData.PASSWORD`.
- **App-specific stores:** create a `JsonStore` in the application scope,
  `get<CoroutineScope>(ApplicationScope)` (from `:core:data`), never in a scope of its own. Otherwise its file stays open, and the second test fails with "multiple
  DataStores active for the same file".

- **The graph:** add a test that calls `GlobalContext.get().assertEveryViewModelResolves()` under a
  `FreshAppRule` (see showcase's `GraphTest`). Koin finds a missing binding only when a screen
  opens; this finds it without opening any.

Run them on a running emulator with `./gradlew :apps:<name>:connectedDebugAndroidTest`.

## 9. Build, verify, release

```bash
./gradlew :apps:globex:assembleDebug             # debug APK
./gradlew :apps:globex:testDebugUnitTest         # identity + feature tests
./gradlew :apps:globex:installDebug              # on a running emulator
scripts/verify-apps.sh --config-only             # IDs and schemes unique across apps
./gradlew assembleDebug assembleRelease && scripts/verify-apps.sh   # full APK checks
```

For a signed release, add `apps/globex/signing.properties` (gitignored); see
[release-signing.md](release-signing.md). Then run `./gradlew :apps:globex:bundleRelease` for the
Play Store AAB.

## What you must not touch

- Anything in `core/`, `feature/` or `build-logic/`. If the new app seems to need a change there,
  it's a change to the foundation and gets its own PR.
- Another app's folder.
- Branching on app identity in shared code (`if (applicationId == …)`). Pass options through the
  feature's DSL call instead.

## Checklist

1. Backend tenant exists (shared mode) or a dedicated backend URL is known.
2. `apps/<name>/` copied from showcase without `build/`, package names renamed.
3. `app.properties` filled in; `scripts/verify-apps.sh --config-only` passes.
4. Icons, splash and colors replaced in `src/main/res`.
5. `<Name>App` and `<Name>Definition` written; the features listed.
6. `build.gradle.kts` namespace and dependencies set; the manifest names the App class.
7. Modules added to `settings.gradle.kts`.
8. Identity test updated; `./gradlew :apps:<name>:testDebugUnitTest` passes.
9. An `e2e/` test signs in and reaches the app's start screen; `connectedDebugAndroidTest` passes.
10. `scripts/check.sh` passes.
11. Both builds assemble and `scripts/verify-apps.sh` passes.
