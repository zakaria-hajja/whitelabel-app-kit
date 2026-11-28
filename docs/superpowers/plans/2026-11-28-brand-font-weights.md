# Brand fonts with more than one weight — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

Card: https://trello.com/c/JDaN7pn6 (Upkeep board). Branch: `feat/brand-font-weights`.

**Goal:** An app can bundle several static weights of each brand font. The typography then draws
each weight with its real face. An app that bundles one face per font (Munch, Tend) keeps working
without changes.

**Architecture:** On Android, `brandFontFamily` probes `brand_<font>_100` to `_900` and returns a
multi-face `FontFamily`. Compose's own font matcher picks the face (CSS rules) and fakes bold only
when it has to. On iOS, a new optional Info.plist dictionary maps weights to PostScript names.
`BrandFonts` picks the nearest face with a pure function that follows the same CSS rule, and it
applies `.weight()` only when no face matches exactly. When no weighted face exists, both
platforms run exactly today's code path.

**Tech Stack:** Kotlin and Compose `FontFamily`/`Font` (`core/designsystem`, JUnit5 + AssertK JVM
tests); SwiftUI `Font` and UIKit `UIFont` (`ios/WhitelabelKit`, XCTest run via `scripts/check-ios.sh`).

**Spec:** this document (the design section below). The card asks for a short design, not a separate spec.

## Design

### Naming (Android `res/font/`)

| File | Registered as |
|---|---|
| `brand_display.ttf` / `brand_body.ttf` (today) | weight 400, **only if** no `brand_<font>_400` exists |
| `brand_<font>_<w>.ttf\|.otf`, `w` ∈ 100, 200 … 900 | weight `w` |

`<font>` is `display` or `body`. Names other than the exact `_<w>` names are ignored, for example
Tend's `brand_display_italic`, which Tend loads itself.

### Naming (iOS Info.plist)

| Key | Meaning |
|---|---|
| `WLBrandDisplayFont` / `WLBrandBodyFont` (today) | PostScript name of the weight-400 face, unless the dictionary below has `"400"` |
| `WLBrandDisplayFontWeights` / `WLBrandBodyFontWeights` (new, optional) | Dictionary: `"400"`…`"900"` (string keys) → PostScript name, e.g. `"600" → InstrumentSans-SemiBold` |

Every file is still listed in `UIAppFonts`. A name that is not installed (`UIFont(name:size:) == nil`)
counts as absent.

### Fallback (both platforms: CSS font-weight matching)

For a requested weight `r` and the set of available weights:
- An exact match wins.
- `r` = 400: try 500, then lighter faces (descending), then heavier faces (ascending).
- `r` = 500: try 400, then lighter faces (descending), then heavier faces (ascending).
- `r` < 400: try lighter faces (descending), then heavier faces (ascending).
- `r` > 500: try heavier faces (ascending), then lighter faces (descending).

Android gets this from Compose's `FontMatcher`, so the kit does not reimplement it. Compose fakes bold
only when `r` ≥ 600 and the matched face is below 600. iOS implements the rule as
`BrandFontWeights.nearest`. When the matched face is not exactly `r`, iOS applies `.weight(r)`, as it
does today. When no face is available at all, both platforms use the system font, as today.

### Decisions

- **No kit matcher on Android.** Compose already does CSS matching and synthesis, and a second
  implementation would drift.
- **Full resource names as string literals.** `isShrinkResources = true` is set in
  `AndroidApplicationConventionPlugin.kt:83`. The safe-mode shrinker keeps a resource looked up by
  `getIdentifier` only when its exact name appears as a string constant, and a template such as
  `"${name}_$w"` is not reliably detected. So the 18 names are written out as literals.
- **Variable fonts unchanged.** Munch's body font and all of Tend's fonts are variable (they have an
  `fvar` table). With one file, the family stays `FontFamily(Font(id))`, which is byte-for-byte
  today's family. Registering one variable file for many weights is a separate follow-up card.
- **iOS exact match drops `.weight()`.** SwiftUI's handling of `.weight` on a custom font is
  undocumented, so the face is chosen by name and nothing is synthesized on top of it.
- **Source compatibility on iOS.** Tend uses `BrandFonts()`, `displayName`, `bodyName` and
  `UIFont(name:)` directly (`TendType.swift`, `PinPadView.swift`). These stay. New stored
  properties get default values in `init(displayName:bodyName:)`.
- No ADR: the kit keeps no `.claude/dev-team/decisions/`. These decisions live in this plan and in
  `docs/branding.md`.

## Global Constraints

- No app change is required. With only `brand_display` / `brand_body`, and only `WLBrandDisplayFont` /
  `WLBrandBodyFont`, every `Typography` role must equal today's value.
- No app identity in shared modules. Weights and PostScript names come only from the app's
  resources and Info.plist.
- Only weights 100–900 in steps of 100. There are no italic faces (out of scope).
- Commits follow Conventional Commits and end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
  Stage explicit paths only. Never use `--no-verify`.
- Every Gradle, xcodebuild and push command runs through `~/.claude/dev-team/bin/heavy`.

## Review Focus

1. **A release build strips the weight files:** a release build with resource shrinking on must still
   contain `brand_body_600`. Pinned by the literal-name test in Task 1. The release-APK check for this
   is in the Upkeep follow-up below.
2. **Both `brand_body` and `brand_body_400` exist:** `_400` wins and the base file is not registered
   at all. Covered in Task 1.
3. **Weight files with no base file** (for example only `brand_display_700`): a request at 400 uses
   the 700 face, with no system-font fallback and no faked bold. Covered in Task 1 (family contents)
   and Task 2 (`nearest(400, [700]) == 700`).
4. **A plist name for a weight that isn't installed** (a typo in a PostScript name): that weight is
   skipped, and the next-nearest installed face is used, not the system font. Covered in Task 3.
5. **Tend's `brand_display_italic`** must never be picked up as a weight. Covered in Task 1.

---

### Task 1: Android — multi-weight `FontFamily`

**Files:**
- Modify: `core/designsystem/src/main/kotlin/com/whitelabel/core/designsystem/theme/BrandTypography.kt:55-60`
- Test: `core/designsystem/src/test/kotlin/com/whitelabel/core/designsystem/theme/BrandFontFamilyTest.kt` (new)
- Docs: `docs/branding.md` § "Fonts (optional)" (lines 211–218)

**Interfaces:**
- Produces: `internal fun brandFontFamilyOf(font: BrandFont, resolve: (String) -> Int): FontFamily`.
  `resolve` returns a resource id, or 0 when the resource is absent (the `getIdentifier` contract).
- Produces: `internal fun brandFontResourceNames(font: BrandFont): List<String>`. It returns the base
  name followed by the nine weighted names in ascending order, all written as literals.
- `Context.brandFontFamily(name: String)` becomes `Context.brandFontFamily(font: BrandFont)`. It
  calls `brandFontFamilyOf(font) { resources.getIdentifier(it, "font", packageName) }`.
  `brandTypography` passes `BrandFont.Display` and `BrandFont.Body`. The existing `BrandFont` enum
  from `StylePack.kt` is reused.

- [ ] **Step 1: Write the failing tests** in `BrandFontFamilyTest` (JUnit5, AssertK). Use a fake
  `resolve` built from a `Map<String, Int>`.
  - `` `no files gives the system font` ``: `brandFontFamilyOf(Body) { 0 }` isEqualTo `FontFamily.Default`.
  - `` `a single base file is today's family` ``: with `{brand_body=7}`, the result isEqualTo `FontFamily(Font(7))`.
  - `` `weight files register at their weight, ascending` ``: with `{brand_body_700=3, brand_body_400=1, brand_body_600=2}`,
    the result isEqualTo `FontFamily(Font(1, FontWeight.W400), Font(2, FontWeight.W600), Font(3, FontWeight.W700))`.
  - `` `the base file is the 400 face next to other weights` ``: with `{brand_body=7, brand_body_600=2}`,
    the result isEqualTo `FontFamily(Font(7, W400), Font(2, W600))`.
  - `` `an explicit 400 file wins over the base file` ``: with `{brand_body=7, brand_body_400=1, brand_body_700=3}`,
    the result isEqualTo `FontFamily(Font(1, W400), Font(3, W700))`.
  - `` `weight files with no base file` ``: with `{brand_display_700=5}`, the Display family isEqualTo `FontFamily(Font(5, W700))`.
  - `` `display and body never mix` ``: with `{brand_display_700=5}`, the Body family isEqualTo `FontFamily.Default`.
  - `` `other suffixes are ignored` ``: with `{brand_display=4, brand_display_italic=9}`, the result isEqualTo `FontFamily(Font(4))`.
  - `` `resource names are the literal base plus 100 to 900` ``: `brandFontResourceNames(Body)` isEqualTo
    `listOf("brand_body", "brand_body_100", …, "brand_body_900")`, and the same for Display.

- [ ] **Step 2: Run them and see them fail**
  Run: `~/.claude/dev-team/bin/heavy ./gradlew :core:designsystem:testDebugUnitTest --tests '*BrandFontFamilyTest*'`
  Expected: compilation fails (`brandFontFamilyOf` and `brandFontResourceNames` are not defined).

- [ ] **Step 3: Implement** `brandFontResourceNames` as two literal lists, one per `BrandFont`
  (`when`). Implement `brandFontFamilyOf`:
  - Collect `(FontWeight(w), id)` for each weighted name whose id is not 0.
  - Add the base file as `W400` when its id is not 0 and no `_400` was found.
  - When the result is empty, return `FontFamily.Default`.
  - When only the base file was found, return `FontFamily(Font(id))`, so the family equals today's.
  - Otherwise return `FontFamily(faces sorted by weight, mapped to Font(id, weight))`.
  Keep `@SuppressLint("DiscouragedApi")` on the `Context` wrapper. Update the KDoc on
  `brandTypography` to describe the weight files.

- [ ] **Step 4: Run all designsystem unit tests**
  Run: `~/.claude/dev-team/bin/heavy ./gradlew :core:designsystem:testDebugUnitTest`
  Expected: PASS. `BrandTypographyTest` and `ChromeTextTest` must be unchanged and green.

- [ ] **Step 5: Docs.** Rewrite `docs/branding.md` § Fonts so it covers:
  - the naming table from the Design section
  - "bundle static instances; name a static file by its real weight"
  - the fallback rule in one sentence ("the nearest bundled weight, CSS rules; bold is faked only
    when no face of 600 or more exists")
  - "a single variable file still works as one face at 400"
  - the note that an app with one file per font needs no change

- [ ] **Step 6: Commit**
```bash
git add core/designsystem/src/main/kotlin/com/whitelabel/core/designsystem/theme/BrandTypography.kt \
  core/designsystem/src/test/kotlin/com/whitelabel/core/designsystem/theme/BrandFontFamilyTest.kt docs/branding.md
git commit -m "feat(designsystem): load brand fonts in several static weights"
```

### Task 2: iOS — weight matching (pure)

**Files:**
- Create: `ios/WhitelabelKit/Sources/WhitelabelKit/DesignSystem/BrandFontWeights.swift`
- Test: `ios/WhitelabelKit/Tests/WhitelabelKitTests/BrandFontWeightsTests.swift` (new)

**Interfaces:**
- Produces: `enum BrandFontWeights` (internal) with:
  - `static func value(_ weight: Font.Weight) -> Int`. It maps ultraLight→100, thin→200, light→300,
    regular→400, medium→500, semibold→600, bold→700, heavy→800, black→900, and any unknown weight→400.
  - `static func nearest(_ requested: Int, in available: Set<Int>) -> Int?`. It implements the
    Design § Fallback rule and returns nil for an empty set.
  - `static func parse(_ plist: Any?) -> [Int: String]`. It accepts `[String: String]`, keeps only
    the keys "100"…"900" in steps of 100, and returns `[:]` for anything else.

- [ ] **Step 1: Write the failing tests** (XCTest):
  - `testExactMatchWins`: `nearest(600, in: [400, 600, 700]) == 600`.
  - `testRegularPrefersMediumThenLighterThenHeavier`: `nearest(400, in: [500, 700]) == 500`;
    `nearest(400, in: [300, 700]) == 300`; `nearest(400, in: [700]) == 700`.
  - `testMediumPrefersRegular`: `nearest(500, in: [400, 600]) == 400`; `nearest(500, in: [600, 700]) == 600`.
  - `testBoldPrefersHeavierThenLighter`: `nearest(600, in: [400, 700]) == 700`; `nearest(700, in: [400, 600]) == 600`.
  - `testLightPrefersLighter`: `nearest(300, in: [200, 400]) == 200`.
  - `testNoFacesIsNil`: `nearest(400, in: []) == nil`.
  - `testWeightValues`: `value(.semibold) == 600`, `value(.bold) == 700`, `value(.regular) == 400`, `value(.medium) == 500`.
  - `testParseKeepsOnlyHundredSteps`: `parse(["400": "A", "650": "B", "x": "C", "1000": "D"]) == [400: "A"]`; `parse(nil) == [:]`; `parse("A") == [:]`.

- [ ] **Step 2: Run them and see them fail**
  Run: `~/.claude/dev-team/bin/heavy scripts/check-ios.sh`
  Expected: the build fails (`BrandFontWeights` is not defined).

- [ ] **Step 3: Implement `BrandFontWeights`** per its Interfaces block. `nearest` follows the four
  CSS cases from the Design section exactly.

- [ ] **Step 4: Run** `~/.claude/dev-team/bin/heavy scripts/check-ios.sh`. Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add ios/WhitelabelKit/Sources/WhitelabelKit/DesignSystem/BrandFontWeights.swift \
  ios/WhitelabelKit/Tests/WhitelabelKitTests/BrandFontWeightsTests.swift
git commit -m "feat(ios): match a requested font weight to the nearest brand face"
```

### Task 3: iOS — `BrandFonts` picks the face per weight

**Files:**
- Modify: `ios/WhitelabelKit/Sources/WhitelabelKit/DesignSystem/BrandFonts.swift`
- Modify: `ios/WhitelabelKit/Sources/WhitelabelKit/DesignSystem/Components/AppSectionHeader.swift:21-27`
- Test: `ios/WhitelabelKit/Tests/WhitelabelKitTests/BrandFontWeightsTests.swift`, `StylePackTests.swift`
- Docs: `docs/ios.md:85-87`

**Interfaces:**
- Consumes: `BrandFontWeights.nearest`, `.value` and `.parse` (Task 2).
- Produces, on `BrandFonts`:
  - `public let displayWeights: [Int: String]` and `public let bodyWeights: [Int: String]`.
  - `public init(displayName: String?, bodyName: String?, displayWeights: [Int: String] = [:], bodyWeights: [Int: String] = [:])`.
  - `init(bundle:)` also reads `WLBrandDisplayFontWeights` and `WLBrandBodyFontWeights` through `parse`.
  - `static func face(for weight: Int, base: String?, weights: [Int: String], installed: (String) -> Bool) -> (name: String, weight: Int)?` (internal, pure).
    The candidates are `weights` plus `base` at 400 when `weights[400] == nil`, keeping only names
    that are installed. The weight is chosen with `nearest`.
  - `func display(size: CGFloat, relativeTo: Font.TextStyle, weight: Font.Weight) -> Font` and the
    same for `body`, both internal. They behave as follows:
    - face found with the exact weight → `.custom(name, size:, relativeTo:)` with no `.weight`
    - face found at another weight → `.custom(name, …).weight(weight)`
    - no face → today's system expression with `.weight(weight)`
  - The two-argument `display(size:relativeTo:)` and `body(size:relativeTo:)` stay. They return the
    base face (or the nearest face to 400) without a weight, exactly as today when `weights` is empty.
  - `hasCustomDisplay` / `hasCustomBody`: true when any candidate face is installed.

- [ ] **Step 1: Write the failing tests:**
  - In `BrandFontWeightsTests`:
    - `testFaceUsesTheBaseAs400`: `face(for: 400, base: "Base", weights: [600: "Semi"], installed: { _ in true })` → `("Base", 400)`.
    - `testExplicit400WinsOverBase`: `weights: [400: "Reg"]`, base "Base" → `("Reg", 400)`.
    - `testFacePicksNearestHeavier`: `face(for: 700, base: "Base", weights: [600: "Semi"], …)` → `("Semi", 600)`.
    - `testUninstalledNameIsSkipped`: `weights: [600: "Typo", 700: "Bold"]`, installed only "Bold" and "Base",
      request 600 → `("Bold", 700)`.
    - `testNoInstalledFaceIsNil`: `installed: { _ in false }` → nil.
  - In `StylePackTests`:
    - `testOneFaceTypographyIsUnchanged`: with `BrandFonts(displayName: nil, bodyName: nil)`,
      `fonts.body(size: 12, relativeTo: .caption, weight: .semibold) == fonts.body(size: 12, relativeTo: .caption).weight(.semibold)`.
      Add the same assertion for display.
    - `testExactFaceIsUsedWithoutSyntheticWeight`: use installed system faces, after checking that
      `UIFont(name: "HelveticaNeue-Bold", size: 12) != nil`
      (`XCTSkipUnless` on that check). Build `BrandFonts(displayName: nil, bodyName: "HelveticaNeue", bodyWeights: [700: "HelveticaNeue-Bold"])`.
      Then `body(size: 16, relativeTo: .body, weight: .bold) == Font.custom("HelveticaNeue-Bold", size: 16, relativeTo: .body)`.
  - The existing `testCaptionSpec*` and `testMissingBrandFontFallsBackToSystem` stay unchanged and must pass.

- [ ] **Step 2: Run them and see them fail**
  Run: `~/.claude/dev-team/bin/heavy scripts/check-ios.sh`. Expected: the build fails (the new init and methods are missing).

- [ ] **Step 3: Implement `BrandFonts`** per its Interfaces block. The real `installed` closure is
  `{ UIFont(name: $0, size: 12) != nil }`.
  - Switch `Typography.init` to the three-argument calls. Pass every role's final weight: the pack
    tweak `??` the scale weight, as today's `.weight(...)` argument.
  - Switch `AppSectionHeader.captionFont` to `style.fonts.body/display(size:relativeTo:weight: spec.weight)`.
  - Update the `BrandFonts` doc comment.

- [ ] **Step 4: Run** `~/.claude/dev-team/bin/heavy scripts/check-ios.sh`. Expected: PASS, and the Release build passes.

- [ ] **Step 5: Docs.** In `docs/ios.md`:
  - extend the font bullet with the `WL…FontWeights` dictionary
  - add the "base name = 400 unless the dictionary has 400" rule
  - link to `docs/branding.md` § Fonts for the fallback rule

- [ ] **Step 6: Commit**
```bash
git add ios/WhitelabelKit/Sources/WhitelabelKit/DesignSystem/BrandFonts.swift \
  ios/WhitelabelKit/Sources/WhitelabelKit/DesignSystem/Components/AppSectionHeader.swift \
  ios/WhitelabelKit/Tests/WhitelabelKitTests/BrandFontWeightsTests.swift \
  ios/WhitelabelKit/Tests/WhitelabelKitTests/StylePackTests.swift docs/ios.md
git commit -m "feat(ios): draw each brand font weight with its own face"
```

### Task 4: Gates and PR

- [ ] `~/.claude/dev-team/bin/heavy scripts/check.sh`: prints `check: unit tests and lint passed`.
  Lint must report no new `DiscouragedApi` warning.
- [ ] `~/.claude/dev-team/bin/heavy scripts/check-ios.sh`: Swift tests and the Release build pass.
- [ ] `scripts/verify-apps.sh` passes. No app identity is added.
- [ ] `~/.claude/dev-team/bin/heavy git push -u origin feat/brand-font-weights`, then `gh pr create`
  from the template. The PR body names the backward-compatibility guarantee and the Upkeep follow-up.
  **The owner merges.**

## Upkeep follow-up (after the pointer bump)

The tokens (`upkeep/docs/design/tokens.json`) use **body** weights 400 (body, body-sm), 600 (caption)
and 700 (title, title-sm, label). They use **display** at 700 only. The kit's untweaked Material roles
(titleMedium/Small, labelMedium/Small, and iOS's Material label) ask for **500**, which would draw at
400 without a 500 face.

1. Android `app/src/main/res/font/`:
   - Body: Instrument Sans static instances at wdth 100: `brand_body_400`, `brand_body_500`,
     `brand_body_600` and `brand_body_700` (`.ttf`). Delete `brand_body.ttf`, or keep it as the 400
     face. One of the two, not both.
   - Display: rename `brand_display.ttf` to `brand_display_700.ttf`. Today the Bold file is registered
     as 400 and requested at Bold. By Compose's synthesis rule (asked ≥ 600, face < 600) it is likely
     being faux-bolded *on top of* a bold face. Check this on a device before and after.
2. iOS `Info.plist`:
   - Add `WLBrandBodyFontWeights` = {400: InstrumentSans-Regular, 500: …-Medium, 600: …-SemiBold, 700: …-Bold}.
     Check the PostScript names from the cut files.
   - Add `WLBrandDisplayFontWeights` = {700: Unbounded-Bold}.
   - Add every new file to `UIAppFonts`. Keep `WLBrandBodyFont` / `WLBrandDisplayFont`, because Upkeep's
     own code may read them.
3. Tests:
   - `BrandFontsWeightTest`: change it to one test per bundled file. Assert `usWeightClass` equals the
     file's suffix and that the file has no `fvar` table.
   - `BrandFontsTests`: check that every name in `WLBrand…FontWeights` loads and that its weight trait
     matches its key.
   - Update the two comments that say the kit loads one face per font.
4. Release check:
   - `apkanalyzer resources names` (or `aapt2 dump resources`) on the release APK lists every
     `font/brand_body_*` file (shrinker review focus 1).
   - Design QA re-checks titles, labels and buttons on both platforms.
