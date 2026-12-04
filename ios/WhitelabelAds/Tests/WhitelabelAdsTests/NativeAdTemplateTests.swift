import GoogleMobileAds
import Shared
import UIKit
import XCTest
@testable import WhitelabelAds

/** A handle that isn't a Google ad (or no longer holds one). */
private final class NoAd: NSObject, NativeAdHandle {
    func destroy() {}
}

final class NativeAdTemplateTests: XCTestCase {

    func testPolicyMinimums() {
        XCTAssertGreaterThanOrEqual(NativeAdTemplate.mediaSize, 120)
        XCTAssertGreaterThanOrEqual(NativeAdTemplate.badgeMinSize, 15)
        XCTAssertGreaterThanOrEqual(NativeAdTemplate.height, NativeAdTemplate.mediaSize + NativeAdTemplate.adChoicesInset)
    }

    // The same literals are pinned by Android's NativeAdTemplateTest.
    func testHeightAtFontScaleOneIsTheDesigned184() {
        XCTAssertEqual(NativeAdTemplate.height, 184)
        XCTAssertEqual(NativeAdTemplate.height(fontScale: 1), 184)
    }

    func testSmallerFontScalesKeepTheDesignedHeight() {
        XCTAssertEqual(NativeAdTemplate.height(fontScale: 0.85), 184)
    }

    func testLargerFontScalesGrowTheHeightByTheSpecsFormula() {
        XCTAssertEqual(NativeAdTemplate.height(fontScale: 1.15), 198)
        XCTAssertEqual(NativeAdTemplate.height(fontScale: 1.3), 212)
        XCTAssertEqual(NativeAdTemplate.height(fontScale: 1.5), 230)
        XCTAssertEqual(NativeAdTemplate.height(fontScale: 1.8), 263)
        XCTAssertEqual(NativeAdTemplate.height(fontScale: 2), 284)
    }

    func testAnAdWithoutAHeadlineOrMediaIsNotShown() {
        XCTAssertTrue(NativeAdTemplate.isRenderable(headline: "Quillby", hasMedia: true))
        XCTAssertFalse(NativeAdTemplate.isRenderable(headline: nil, hasMedia: true))
        XCTAssertFalse(NativeAdTemplate.isRenderable(headline: "", hasMedia: true))
        XCTAssertFalse(NativeAdTemplate.isRenderable(headline: "Quillby", hasMedia: false))
    }

    /** A handle with no ad draws nothing, so the kit's item takes no space (no empty card-height gap). */
    @MainActor func testTheHostDrawsNothingForAHandleWithoutAnAd() {
        let host = GoogleNativeAdHost(policy: AdRequestPolicy(nonPersonalized: false))
        XCTAssertNil(host.item(ad: NoAd()))
    }

    /**
     * The SDK takes clicks with a tap recognizer on the `NativeAdView` itself (and turns user
     * interaction off on the text and image assets), so any touch the card receives can open the ad.
     * Only touches on a registered asset view may reach it: blank space inside the card (beside a
     * short headline, between the text and the CTA, the padding) hit-tests to nothing. Points from
     * QA's report on the Upkeep card (card size 370×184).
     */
    @MainActor func testOnlyTheRegisteredAssetViewsTakeATouch() {
        let card = TemplateCard()
        card.layoutIfNeeded()
        let view = card.view
        let header = card.advertiser.superview!, column = card.headline.superview!, bottom = card.cta.superview!
        XCTAssertLessThan(column.frame.maxY, bottom.frame.minY, "the layout leaves a gap between the text and the CTA")
        XCTAssertLessThan(card.headline.convert(card.headline.bounds, to: view).maxX, column.frame.maxX - 8, "a short headline leaves room beside it")

        let blank: [(String, CGPoint)] = [
            ("beside the headline", CGPoint(x: column.frame.maxX - 4, y: card.headline.convert(card.headline.bounds, to: view).midY)),
            ("between the text and the CTA", CGPoint(x: column.frame.minX + 98, y: (column.frame.maxY + bottom.frame.minY) / 2)),
            ("the bottom-left padding", CGPoint(x: 8, y: view.bounds.maxY - 8)),
            ("right of the CTA", CGPoint(x: view.bounds.maxX - 24, y: bottom.frame.midY)),
            ("right of the header", CGPoint(x: header.frame.maxX + 20, y: header.frame.midY)),
            ("the chip", card.chip.convert(CGPoint(x: card.chip.bounds.midX, y: card.chip.bounds.midY), to: view)),
        ]
        for (name, point) in blank {
            XCTAssertNil(view.hitTest(point, with: nil), "\(name) at \(point) takes the touch")
        }

        let assets: [(String, UIView)] = [
            ("headline", card.headline), ("body", card.body), ("advertiser", card.advertiser),
            ("icon", card.icon), ("CTA", card.cta), ("media", card.media),
        ]
        for (name, asset) in assets {
            let point = asset.convert(CGPoint(x: asset.bounds.midX, y: asset.bounds.midY), to: view)
            XCTAssertNotNil(view.hitTest(point, with: nil), "the \(name) at \(point) doesn't take the touch")
        }
        // The media's own controls (video) still get the touch themselves.
        XCTAssertTrue(view.hitTest(card.media.convert(CGPoint(x: 60, y: 60), to: view), with: nil) === card.media)
        // Registration is untouched: the SDK still has every asset view.
        XCTAssertTrue(view.headlineView === card.headline && view.bodyView === card.body && view.advertiserView === card.advertiser)
        XCTAssertTrue(view.iconView === card.icon && view.callToActionView === card.cta && view.mediaView === card.media)
    }

    /** A view the SDK adds later with its own touches (AdChoices in the top-right corner) keeps them. */
    @MainActor func testAViewTheSdkAddsKeepsItsTouches() {
        let card = TemplateCard()
        let adChoices = UIView(frame: CGRect(x: 370 - 24, y: 0, width: 24, height: 24))
        card.view.addSubview(adChoices)
        card.layoutIfNeeded()
        XCTAssertTrue(card.view.hitTest(CGPoint(x: 370 - 12, y: 12), with: nil) === adChoices)
    }

    /** VoiceOver reads "Ad, <headline>" first, then the rest; missing assets are skipped. */
    @MainActor func testScreenReaderOrderStartsWithTheChipThenTheHeadline() {
        let chip = UILabel(), headline = UILabel(), advertiser = UILabel(), body = UILabel(), media = UIView(), cta = UILabel()
        let order = NativeAdTemplate.readingOrder(chip: chip, headline: headline, advertiser: advertiser, body: body, media: media, callToAction: cta)
        XCTAssertEqual(order.map(ObjectIdentifier.init), [chip, headline, advertiser, body, media, cta].map(ObjectIdentifier.init))
        let sparse = NativeAdTemplate.readingOrder(chip: chip, headline: headline, advertiser: nil, body: nil, media: media, callToAction: nil)
        XCTAssertEqual(sparse.map(ObjectIdentifier.init), [chip, headline, media].map(ObjectIdentifier.init))
    }

    /**
     * After the reading order, VoiceOver still reaches every other accessible view: the icon, and the
     * AdChoices view the SDK adds once the ad is set. Hidden and empty decorative views are left out.
     */
    @MainActor func testVoiceOverReachesEveryOtherViewAfterTheReadingOrder() {
        let root = UIView()
        let chipLabel = UILabel(), advertiser = UILabel(), headline = UILabel(), body = UILabel(), ctaText = UILabel()
        let media = UIView()
        let chip = UIView()
        chip.addSubview(chipLabel)
        let header = UIStackView(arrangedSubviews: [chip, advertiser])
        let column = UIStackView(arrangedSubviews: [headline, body])
        let icon = UIImageView()
        icon.isAccessibilityElement = true
        let cta = UIView()
        cta.addSubview(ctaText)
        let bottom = UIStackView(arrangedSubviews: [icon, cta])
        let gone = UILabel()
        gone.isHidden = true
        for view in [header, media, column, bottom, gone, UIView()] { root.addSubview(view) }
        let leading = NativeAdTemplate.readingOrder(chip: chipLabel, headline: headline, advertiser: advertiser, body: body, media: media, callToAction: ctaText)
        // The SDK adds AdChoices after the template is built; here a container holding an element.
        let adChoices = UIView()
        let adChoicesIcon = UIImageView()
        adChoicesIcon.isAccessibilityElement = true
        adChoices.addSubview(adChoicesIcon)
        root.addSubview(adChoices)
        let order = NativeAdTemplate.accessibilityOrder(in: root, leading: leading)
        XCTAssertEqual(
            order.map { ObjectIdentifier($0 as AnyObject) },
            [chipLabel, headline, advertiser, body, media, ctaText, icon, adChoices].map(ObjectIdentifier.init)
        )
    }

    /** The card computes its order when VoiceOver asks, so a view the SDK adds later is in it. */
    @MainActor func testTheCardsElementsIncludeAViewAddedLater() {
        let card = OrderedNativeAdView()
        let chipLabel = UILabel(), headline = UILabel()
        card.addSubview(headline)
        card.addSubview(chipLabel)
        card.leading = [chipLabel, headline]
        let adChoices = UIView()
        adChoices.isAccessibilityElement = true
        adChoices.accessibilityLabel = "AdChoices"
        card.addSubview(adChoices)
        let elements = (card.accessibilityElements ?? []).map { ObjectIdentifier($0 as AnyObject) }
        XCTAssertEqual(elements, [chipLabel, headline, adChoices].map(ObjectIdentifier.init))
    }

    /** The advertiser's icon is an image VoiceOver can reach, named by the advertiser (else the headline). */
    @MainActor func testTheIconIsAnAccessibleImage() {
        let icon = UIImageView()
        NativeAdTemplate.makeAccessible(icon: icon, advertiser: "Quillby Inc.", headline: "Write better")
        XCTAssertTrue(icon.isAccessibilityElement)
        XCTAssertEqual(icon.accessibilityLabel, "Quillby Inc.")
        XCTAssertTrue(icon.accessibilityTraits.contains(.image))
        let unnamed = UIImageView()
        NativeAdTemplate.makeAccessible(icon: unnamed, advertiser: "", headline: "Write better")
        XCTAssertEqual(unnamed.accessibilityLabel, "Write better")
    }
}

/**
 * The template's view tree as the builder makes it (same containers, same [NativeAdTemplate.layout]),
 * with plain stand-ins for the text and images: a loaded `NativeAd` can't be made in a unit test.
 */
@MainActor private final class TemplateCard {
    let view = OrderedNativeAdView(frame: CGRect(x: 0, y: 0, width: 370, height: 184))
    let chip = UIView()
    let advertiser = UILabel(), headline = UILabel(), body = UILabel()
    let media = MediaView()
    let icon = UIImageView()
    let cta = UIView()

    init() {
        let chipLabel = UILabel()
        chipLabel.text = "Ad"
        chipLabel.translatesAutoresizingMaskIntoConstraints = false
        chip.addSubview(chipLabel)
        NSLayoutConstraint.activate([
            chipLabel.leadingAnchor.constraint(equalTo: chip.leadingAnchor, constant: 6),
            chipLabel.trailingAnchor.constraint(equalTo: chip.trailingAnchor, constant: -6),
            chipLabel.topAnchor.constraint(equalTo: chip.topAnchor),
            chipLabel.bottomAnchor.constraint(equalTo: chip.bottomAnchor),
        ])
        advertiser.text = "Quillby"
        let header = UIStackView(arrangedSubviews: [chip, advertiser])
        header.spacing = 8
        header.alignment = .center
        headline.text = "Test mode: Flood–It!"
        headline.font = .systemFont(ofSize: 14)
        body.text = "Flood It!"
        body.font = .systemFont(ofSize: 12)
        let column = UIStackView(arrangedSubviews: [headline, body])
        column.axis = .vertical
        column.spacing = 4
        column.alignment = .leading
        icon.translatesAutoresizingMaskIntoConstraints = false
        icon.widthAnchor.constraint(equalToConstant: 40).isActive = true
        icon.heightAnchor.constraint(equalToConstant: 40).isActive = true
        let ctaText = UILabel()
        ctaText.text = "INSTALL"
        ctaText.translatesAutoresizingMaskIntoConstraints = false
        cta.addSubview(ctaText)
        NSLayoutConstraint.activate([
            ctaText.leadingAnchor.constraint(equalTo: cta.leadingAnchor, constant: 16),
            ctaText.trailingAnchor.constraint(equalTo: cta.trailingAnchor, constant: -16),
            ctaText.centerYAnchor.constraint(equalTo: cta.centerYAnchor),
            cta.heightAnchor.constraint(equalToConstant: 40),
        ])
        cta.isUserInteractionEnabled = false
        let bottom = UIStackView(arrangedSubviews: [icon, cta])
        bottom.spacing = 8
        bottom.alignment = .center
        NativeAdTemplate.layout(card: view, header: header, chip: chip, media: media, column: column, bottom: bottom)
        view.advertiserView = advertiser
        view.headlineView = headline
        view.bodyView = body
        view.iconView = icon
        view.callToActionView = cta
        view.mediaView = media
    }

    func layoutIfNeeded() {
        view.setNeedsLayout()
        view.layoutIfNeeded()
    }
}
