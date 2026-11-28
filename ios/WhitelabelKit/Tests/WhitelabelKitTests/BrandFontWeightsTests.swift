import XCTest
import SwiftUI
@testable import WhitelabelKit

/** The CSS font-weight matching rule, as Compose applies it on Android (docs/branding.md § Fonts). */
final class BrandFontWeightsTests: XCTestCase {

    func testExactMatchWins() {
        XCTAssertEqual(BrandFontWeights.nearest(600, in: [400, 600, 700]), 600)
    }

    func testRegularPrefersMediumThenLighterThenHeavier() {
        XCTAssertEqual(BrandFontWeights.nearest(400, in: [500, 700]), 500)
        XCTAssertEqual(BrandFontWeights.nearest(400, in: [300, 700]), 300)
        XCTAssertEqual(BrandFontWeights.nearest(400, in: [700]), 700)
    }

    func testMediumPrefersRegular() {
        XCTAssertEqual(BrandFontWeights.nearest(500, in: [400, 600]), 400)
        XCTAssertEqual(BrandFontWeights.nearest(500, in: [600, 700]), 600)
    }

    func testBoldPrefersHeavierThenLighter() {
        XCTAssertEqual(BrandFontWeights.nearest(600, in: [400, 700]), 700)
        XCTAssertEqual(BrandFontWeights.nearest(700, in: [400, 600]), 600)
    }

    func testLightPrefersLighter() {
        XCTAssertEqual(BrandFontWeights.nearest(300, in: [200, 400]), 200)
    }

    func testNoFacesIsNil() {
        XCTAssertNil(BrandFontWeights.nearest(400, in: []))
    }

    func testWeightValues() {
        XCTAssertEqual(BrandFontWeights.value(.semibold), 600)
        XCTAssertEqual(BrandFontWeights.value(.bold), 700)
        XCTAssertEqual(BrandFontWeights.value(.regular), 400)
        XCTAssertEqual(BrandFontWeights.value(.medium), 500)
    }

    func testParseKeepsOnlyHundredSteps() {
        XCTAssertEqual(BrandFontWeights.parse(["400": "A", "650": "B", "x": "C", "1000": "D"]), [400: "A"])
        XCTAssertEqual(BrandFontWeights.parse(nil), [:])
        XCTAssertEqual(BrandFontWeights.parse("A"), [:])
    }
}
