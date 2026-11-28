import SwiftUI
import UIKit

/**
 * The app's two fonts (Android's `brand_display` and `brand_body`), by PostScript name, from the
 * app's bundled font files (`UIAppFonts`). A font that isn't installed falls back to the system
 * font, so a pack never shows a missing glyph. Sizes follow Dynamic Type.
 *
 * A font may also come in several static weights ([displayWeights], [bodyWeights]: CSS weight →
 * PostScript name). The base name counts as the 400 face unless the weights have 400. A role is
 * drawn with the nearest installed face (`BrandFontWeights.nearest`, the rule Android uses), with
 * no synthetic weight when the face matches exactly. With no weighted face installed, the fonts
 * are drawn exactly as before: the base face (or the system font) with the role's weight.
 */
public struct BrandFonts {
    public let displayName: String?
    public let bodyName: String?
    public let displayWeights: [Int: String]
    public let bodyWeights: [Int: String]

    public init(displayName: String?, bodyName: String?, displayWeights: [Int: String] = [:], bodyWeights: [Int: String] = [:]) {
        self.displayName = displayName
        self.bodyName = bodyName
        self.displayWeights = displayWeights
        self.bodyWeights = bodyWeights
    }

    /**
     * From the app's Info.plist: `WLBrandDisplayFont` and `WLBrandBodyFont`, and the optional
     * `WLBrandDisplayFontWeights` and `WLBrandBodyFontWeights` dictionaries (`"600"` → PostScript name).
     */
    public init(bundle: Bundle = .main) {
        self.init(
            displayName: bundle.object(forInfoDictionaryKey: "WLBrandDisplayFont") as? String,
            bodyName: bundle.object(forInfoDictionaryKey: "WLBrandBodyFont") as? String,
            displayWeights: BrandFontWeights.parse(bundle.object(forInfoDictionaryKey: "WLBrandDisplayFontWeights")),
            bodyWeights: BrandFontWeights.parse(bundle.object(forInfoDictionaryKey: "WLBrandBodyFontWeights"))
        )
    }

    public var hasCustomDisplay: Bool { Self.face(for: 400, base: displayName, weights: displayWeights, installed: Self.isInstalled) != nil }
    public var hasCustomBody: Bool { Self.face(for: 400, base: bodyName, weights: bodyWeights, installed: Self.isInstalled) != nil }

    static func isInstalled(_ name: String) -> Bool { UIFont(name: name, size: 12) != nil }

    /**
     * The installed face nearest to [weight]: the candidates are [weights] plus [base] at 400 when
     * [weights] has no 400, keeping only installed names. Nil when none is installed.
     */
    static func face(for weight: Int, base: String?, weights: [Int: String], installed: (String) -> Bool) -> (name: String, weight: Int)? {
        var candidates = weights
        if candidates[400] == nil, let base { candidates[400] = base }
        let available = candidates.filter { installed($0.value) }
        guard let match = BrandFontWeights.nearest(weight, in: Set(available.keys)), let name = available[match] else { return nil }
        return (name, match)
    }

    /** The display font's face nearest to 400, without a weight, as before weights existed. */
    func display(size: CGFloat, relativeTo style: Font.TextStyle) -> Font {
        font(base: displayName, weights: displayWeights, size: size, relativeTo: style, weight: nil) ?? .system(style, design: .default)
    }

    /** The body font's face nearest to 400, without a weight, as before weights existed. */
    func body(size: CGFloat, relativeTo style: Font.TextStyle) -> Font {
        font(base: bodyName, weights: bodyWeights, size: size, relativeTo: style, weight: nil) ?? .system(style)
    }

    /** The display font at [weight]: the matching face, or the nearest one (or the system font) with the weight applied. */
    func display(size: CGFloat, relativeTo style: Font.TextStyle, weight: Font.Weight) -> Font {
        font(base: displayName, weights: displayWeights, size: size, relativeTo: style, weight: weight) ?? Font.system(style, design: .default).weight(weight)
    }

    /** The body font at [weight]: the matching face, or the nearest one (or the system font) with the weight applied. */
    func body(size: CGFloat, relativeTo style: Font.TextStyle, weight: Font.Weight) -> Font {
        font(base: bodyName, weights: bodyWeights, size: size, relativeTo: style, weight: weight) ?? Font.system(style).weight(weight)
    }

    /** Nil when no face is installed. A nil [weight] asks for the 400 face and applies no weight. */
    private func font(base: String?, weights: [Int: String], size: CGFloat, relativeTo style: Font.TextStyle, weight: Font.Weight?) -> Font? {
        let requested = weight.map(BrandFontWeights.value) ?? 400
        guard let face = Self.face(for: requested, base: base, weights: weights, installed: Self.isInstalled) else { return nil }
        let font = Font.custom(face.name, size: size, relativeTo: style)
        guard let weight else { return font }
        // One face per font (no weighted face installed): today's expression, the face with the role's weight.
        let hasWeightedFace = weights.values.contains(where: Self.isInstalled)
        return hasWeightedFace && face.weight == requested ? font : font.weight(weight)
    }
}

/** One type role's size (scaled with Dynamic Type) and weight. */
public struct TypeRole: Equatable {
    public var size: CGFloat
    public var weight: Font.Weight
}

/**
 * The sizes and weights of a pack's type roles. Gallery follows Munch's `docs/design/tokens.json`
 * (the Kotlin pack defines no sizes); Material keeps iOS's own scale with Material 3's regular
 * display weights.
 */
public struct TypeScale: Equatable {
    public var display, headline, title, body, label: TypeRole

    public static func `for`(_ pack: StylePack) -> TypeScale {
        pack.name == StylePack.gallery.name
            ? TypeScale(
                display: TypeRole(size: 52, weight: .regular),
                headline: TypeRole(size: 26, weight: .regular),
                title: TypeRole(size: 18, weight: .semibold),
                body: TypeRole(size: 16, weight: .regular),
                label: TypeRole(size: 14, weight: .semibold)
            )
            : TypeScale(
                display: TypeRole(size: 34, weight: .regular),
                headline: TypeRole(size: 28, weight: .regular),
                title: TypeRole(size: 20, weight: .semibold),
                body: TypeRole(size: 17, weight: .regular),
                label: TypeRole(size: 15, weight: .medium)
            )
    }
}

/** The type roles screens use, built from a pack's scale, its tweaks and the brand fonts. */
public struct Typography {
    public let display, headline, title, body, label: Font

    public init(pack: StylePack, fonts: BrandFonts) {
        let scale = TypeScale.for(pack)
        let titleFont: (CGFloat, Font.TextStyle, Font.Weight) -> Font = pack.type.titlesUseBodyFont ? fonts.body : fonts.display
        display = fonts.display(size: scale.display.size, relativeTo: .largeTitle, weight: pack.type.displayWeight ?? scale.display.weight)
        headline = fonts.display(size: scale.headline.size, relativeTo: .title, weight: pack.type.headlineWeight ?? scale.headline.weight)
        title = titleFont(scale.title.size, .title3, scale.title.weight)
        body = fonts.body(size: scale.body.size, relativeTo: .body, weight: scale.body.weight)
        label = fonts.body(size: scale.label.size, relativeTo: .subheadline, weight: scale.label.weight)
    }
}
