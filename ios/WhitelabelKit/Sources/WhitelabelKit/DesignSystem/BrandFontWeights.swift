import SwiftUI

/**
 * Font-weight matching for the brand fonts' faces: the CSS rule that Compose's font matcher applies
 * on Android, so both platforms pick the same face for a weight (docs/branding.md § Fonts).
 */
enum BrandFontWeights {

    /** The CSS weight (100…900) of a SwiftUI weight; an unknown weight counts as regular. */
    static func value(_ weight: Font.Weight) -> Int {
        switch weight {
        case .ultraLight: return 100
        case .thin: return 200
        case .light: return 300
        case .regular: return 400
        case .medium: return 500
        case .semibold: return 600
        case .bold: return 700
        case .heavy: return 800
        case .black: return 900
        default: return 400
        }
    }

    /**
     * The available weight nearest to [requested], by CSS rules: an exact match wins; for 400 try
     * 500, for 500 try 400; then below 500 lighter faces first (descending) and heavier ones after
     * (ascending), above 500 heavier first and lighter after. Nil when nothing is available.
     */
    static func nearest(_ requested: Int, in available: Set<Int>) -> Int? {
        if available.contains(requested) { return requested }
        if requested == 400, available.contains(500) { return 500 }
        if requested == 500, available.contains(400) { return 400 }
        let lighter = available.filter { $0 < requested }.max()
        let heavier = available.filter { $0 > requested }.min()
        return requested <= 500 ? (lighter ?? heavier) : (heavier ?? lighter)
    }

    /** An Info.plist weights dictionary (`"400"`…`"900"` → PostScript name); anything else is ignored. */
    static func parse(_ plist: Any?) -> [Int: String] {
        guard let dictionary = plist as? [String: String] else { return [:] }
        var weights: [Int: String] = [:]
        for (key, name) in dictionary {
            guard let weight = Int(key), (1...9).contains(weight / 100), weight % 100 == 0, String(weight) == key else { continue }
            weights[weight] = name
        }
        return weights
    }
}
