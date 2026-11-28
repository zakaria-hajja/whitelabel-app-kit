import XCTest
import SwiftUI
import UIKit
@testable import WhitelabelKit

/** The Swift packs carry the Kotlin packs' values (core/designsystem StylePack, MotionSpec, Spacing): Kotlin wins. */
final class StylePackTests: XCTestCase {

    /** Kotlin: StylePackTest `both packs size the action dock the same by default`. */
    func testSizingHasDockDefaults() {
        for pack in [StylePack.material, .gallery] {
            XCTAssertEqual(pack.sizing.dockFadeHeight, 24, pack.name)
            XCTAssertEqual(pack.sizing.dockMaxFraction, 0.4, pack.name)
        }
    }

    func testGalleryMatchesKotlin() {
        let gallery = StylePack.gallery
        XCTAssertEqual(gallery.name, "Gallery")
        XCTAssertEqual(gallery.corners, Corners(small: 4, medium: 8, large: 14))
        XCTAssertEqual(gallery.surfaces, .hairline)
        XCTAssertEqual(gallery.sizing, Sizing(controlHeight: 52, listRowMinHeight: 72, screenGutter: 20))
        XCTAssertTrue(gallery.type.titlesUseBodyFont)
        XCTAssertEqual(gallery.motion.screenEnter, .tween(milliseconds: 420, CubicBezier(0.2, 0, 0, 1)))
        XCTAssertEqual(gallery.motion.screenExit, .tween(milliseconds: 320, CubicBezier(0.3, 0, 0.8, 0.15)))
        XCTAssertEqual(gallery.motion.sharedElement, .tween(milliseconds: 420, CubicBezier(0.2, 0, 0, 1)))
        XCTAssertEqual(gallery.motion.screenReturn, .tween(milliseconds: 420, CubicBezier(0.2, 0, 0, 1)))
        XCTAssertEqual(gallery.motion.sharedElementReturn, .tween(milliseconds: 420, CubicBezier(0.2, 0, 0, 1)))
        XCTAssertEqual(gallery.motion.tabSwitch, .tween(milliseconds: 150, CubicBezier(0.2, 0, 0, 1)))
        XCTAssertEqual(gallery.motion.tabSwitchScale, 1)
        XCTAssertEqual(gallery.motion.press, .tween(milliseconds: 120, CubicBezier(0.32, 0.72, 0, 1)))
        XCTAssertEqual(gallery.motion.pressScale, 0.97)
        XCTAssertEqual(gallery.motion.emphasis, .spring(dampingRatio: 0.55, stiffness: 380))
        XCTAssertEqual(gallery.motion.snackbar, .tween(milliseconds: 200, CubicBezier(0.2, 0, 0, 1)))
        XCTAssertEqual(gallery.haptics, [.confirm: .tick, .success: .confirm, .toggle: .toggle])
        XCTAssertEqual(gallery.topBar, .flat)
        XCTAssertEqual(gallery.sectionHeader, .caption)
        XCTAssertEqual(gallery.valueRows, .stacked)
    }

    func testMaterialMatchesKotlin() {
        let material = StylePack.material
        XCTAssertEqual(material.name, "Material")
        XCTAssertEqual(material.corners, Corners(small: 8, medium: 12, large: 16)) // the foundation's brand_corner_* defaults
        XCTAssertEqual(material.surfaces, .shadow)
        XCTAssertEqual(material.sizing, Sizing(controlHeight: 48, listRowMinHeight: 56, screenGutter: 16))
        XCTAssertEqual(material.topBar, .raised)
        XCTAssertEqual(material.sectionHeader, .accent)
        XCTAssertEqual(material.valueRows, .inline)
        XCTAssertFalse(material.type.titlesUseBodyFont)
        XCTAssertEqual(material.motion.screenEnter, .tween(milliseconds: 700, CubicBezier(0.4, 0, 0.2, 1)))
        XCTAssertEqual(material.motion.screenReturn, .tween(milliseconds: 700, CubicBezier(0.4, 0, 0.2, 1)))
        XCTAssertEqual(material.motion.sharedElementReturn, .tween(milliseconds: 300, CubicBezier(0.4, 0, 0.2, 1)))
        XCTAssertEqual(material.motion.emphasis, .spring(dampingRatio: 1, stiffness: 400))
        XCTAssertEqual(material.motion.press, .spring(dampingRatio: 1, stiffness: 400))
        XCTAssertEqual(material.motion.pressScale, 0.98)
        XCTAssertTrue(material.haptics.isEmpty)
    }

    func testSpacingMatchesKotlin() {
        XCTAssertEqual([Spacing.xs, Spacing.sm, Spacing.md, Spacing.lg, Spacing.xl], [4, 8, 16, 24, 32])
    }

    func testReducedMotionUsesThePacksReducedValues() {
        let fade = MotionCurve.tween(milliseconds: 150, CubicBezier(0, 0, 1, 1))
        let reduced = StylePack.gallery.reduced().motion
        XCTAssertEqual([reduced.screenEnter, reduced.screenExit, reduced.sharedElement, reduced.tabSwitch, reduced.emphasis, reduced.snackbar, reduced.screenReturn, reduced.sharedElementReturn], Array(repeating: fade, count: 8))
        XCTAssertEqual(reduced.tabSwitchScale, 1)
        XCTAssertEqual(reduced.press, .tween(milliseconds: 0, CubicBezier(0, 0, 1, 1)))
        XCTAssertEqual(reduced.pressScale, 1)
    }

    func testASpringKeepsItsStiffnessAsSwiftUIResponse() {
        // SwiftUI's response is the period of the undamped spring: 2π / √stiffness, at unit mass.
        XCTAssertEqual(MotionCurve.spring(dampingRatio: 0.55, stiffness: 380).springResponse, 2 * .pi / sqrt(380), accuracy: 0.0001)
    }

    func testMissingBrandFontFallsBackToSystem() {
        let fonts = BrandFonts(displayName: "No Such Font", bodyName: "No Such Font Either")
        XCTAssertFalse(fonts.hasCustomDisplay)
        XCTAssertFalse(fonts.hasCustomBody)
    }

    /** Material keeps the system list header and navigation bar; only flat (Gallery) restyles them. */
    func testOnlyGalleryRestylesHeadersAndBars() {
        XCTAssertFalse(AppSectionHeader.restyles(.material))
        XCTAssertTrue(AppSectionHeader.restyles(.gallery))
        XCTAssertFalse(FlatPageChrome.applies(to: .material))
        XCTAssertTrue(FlatPageChrome.applies(to: .gallery))
    }

    /** No pack sets the caption's text, so Munch and every existing app keep theirs (Kotlin: ChromeTextTest). */
    func testNoPackSetsCaptionText() {
        XCTAssertNil(StylePack.material.sectionCaptionText)
        XCTAssertNil(StylePack.gallery.sectionCaptionText)
    }

    func testUnsetCaptionKeepsTheLabelRoleAndItsTracking() {
        let style = AppStyle(pack: .gallery, fonts: BrandFonts(displayName: nil, bodyName: nil))
        XCTAssertEqual(AppSectionHeader.captionFont(style), style.typography.label)
        XCTAssertEqual(AppSectionHeader.captionTracking(style.pack), 0.12 * 11, accuracy: 0.0001)
    }

    func testCaptionSpecSetsTheFontAndTracking() {
        var pack = StylePack.gallery
        pack.sectionCaptionText = TextSpec(size: 12, weight: .semibold, tracking: 0.6)
        let fonts = BrandFonts(displayName: nil, bodyName: nil)
        let style = AppStyle(pack: pack, fonts: fonts)
        XCTAssertEqual(AppSectionHeader.captionFont(style), fonts.body(size: 12, relativeTo: .caption).weight(.semibold))
        XCTAssertNotEqual(AppSectionHeader.captionFont(style), style.typography.label)
        XCTAssertEqual(AppSectionHeader.captionTracking(pack), 0.6, accuracy: 0.0001)
    }

    func testCaptionSpecCanAskForTheDisplayFont() {
        var pack = StylePack.gallery
        pack.sectionCaptionText = TextSpec(size: 12, weight: .semibold, font: .display)
        let fonts = BrandFonts(displayName: nil, bodyName: nil)
        XCTAssertEqual(AppSectionHeader.captionFont(AppStyle(pack: pack, fonts: fonts)), fonts.display(size: 12, relativeTo: .caption).weight(.semibold))
    }

    /** An app with no brand fonts keeps today's fonts: the system font with the role's weight. */
    func testOneFaceTypographyIsUnchanged() {
        let fonts = BrandFonts(displayName: nil, bodyName: nil)
        XCTAssertEqual(fonts.body(size: 12, relativeTo: .caption, weight: .semibold), fonts.body(size: 12, relativeTo: .caption).weight(.semibold))
        XCTAssertEqual(fonts.display(size: 12, relativeTo: .caption, weight: .semibold), fonts.display(size: 12, relativeTo: .caption).weight(.semibold))
    }

    /** An app with one installed face per font (Munch, Tend) keeps today's expression at every weight, 400 included. */
    func testOneCustomFaceKeepsTodaysExpression() throws {
        try XCTSkipUnless(UIFont(name: "HelveticaNeue", size: 12) != nil)
        let fonts = BrandFonts(displayName: "HelveticaNeue", bodyName: "HelveticaNeue")
        for weight in [Font.Weight.regular, .medium, .semibold, .bold] {
            XCTAssertEqual(fonts.body(size: 16, relativeTo: .body, weight: weight), Font.custom("HelveticaNeue", size: 16, relativeTo: .body).weight(weight))
            XCTAssertEqual(fonts.display(size: 16, relativeTo: .body, weight: weight), Font.custom("HelveticaNeue", size: 16, relativeTo: .body).weight(weight))
        }
    }

    func testExactFaceIsUsedWithoutSyntheticWeight() throws {
        try XCTSkipUnless(UIFont(name: "HelveticaNeue-Bold", size: 12) != nil)
        let fonts = BrandFonts(displayName: nil, bodyName: "HelveticaNeue", bodyWeights: [700: "HelveticaNeue-Bold"])
        XCTAssertEqual(fonts.body(size: 16, relativeTo: .body, weight: .bold), Font.custom("HelveticaNeue-Bold", size: 16, relativeTo: .body))
        XCTAssertEqual(fonts.body(size: 16, relativeTo: .body, weight: .semibold), Font.custom("HelveticaNeue-Bold", size: 16, relativeTo: .body).weight(.semibold))
    }
}

