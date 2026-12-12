// Builds the 8 Google Play phone screenshots (1080×1920, opaque 24-bit PNG) from raw device captures.
// usage: swift tools/make_store_screenshots.swift <raw captures dir> <font .ttf> <output dir>
// Raw captures: 720×1600 PNGs named as in `slides` below (see docs/PLAY_SCREENSHOTS.md for how to take them).
import Foundation
import CoreGraphics
import CoreText
import ImageIO
import UniformTypeIdentifiers

struct Slide { let file: String; let out: String; let headline: String; let sub: String; let dark: Bool }

// Headline: text in [brackets] is the keyword phrase, drawn in the highlight colour; \n forces a line break.
let slides: [Slide] = [
    Slide(file: "s1_map", out: "01_cng_petrol_pump_near_me", headline: "[CNG & Petrol Pump]\nNear Me", sub: "20,000+ stations across India · works offline", dark: false),
    Slide(file: "s2_cng_list", out: "02_nearest_cng_station", headline: "Find the Nearest\n[CNG Station]", sub: "Sorted by distance · one tap to navigate", dark: false),
    Slide(file: "s3_sheet", out: "03_queue_wait_time_notes", headline: "Know the [Queue]\nBefore You Go", sub: "Private notes on wait time, morning to night", dark: false),
    Slide(file: "s4_search", out: "04_offline_fuel_station_search", headline: "[Search Fuel Stations]\nOffline", sub: "Petrol, diesel, CNG & EV · no internet needed", dark: false),
    Slide(file: "s5_logs", out: "05_fuel_log_mileage_tracker", headline: "[Fuel Log & Mileage]\nTracker", sub: "Monthly spend, km/kg and cost per km", dark: false),
    Slide(file: "s6_cng_calc", out: "06_cng_vs_petrol_calculator", headline: "[CNG vs Petrol]\nSavings Calculator", sub: "Monthly savings and CNG kit payback", dark: false),
    Slide(file: "s7_renewals", out: "07_puc_insurance_reminder", headline: "[PUC & Insurance]\nReminders", sub: "Never miss a renewal, hydrotest or service", dark: false),
    Slide(file: "s8_dark_map", out: "08_free_no_ads_no_login", headline: "[No Ads. No Login.]\n100% Free", sub: "8 free themes & dark mode · fully private", dark: true),
]

let args = CommandLine.arguments
let rawDir = URL(fileURLWithPath: args[1]), fontURL = URL(fileURLWithPath: args[2]), outDir = URL(fileURLWithPath: args[3])
try? FileManager.default.createDirectory(at: outDir, withIntermediateDirectories: true)

let W = 1080, H = 1920
let cs = CGColorSpace(name: CGColorSpace.sRGB)!
func rgb(_ hex: UInt32, _ a: CGFloat = 1) -> CGColor {
    CGColor(srgbRed: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255, blue: CGFloat(hex & 0xFF) / 255, alpha: a)
}

// Plus Jakarta Sans (variable) at a given weight.
let baseDesc = (CTFontManagerCreateFontDescriptorsFromURL(fontURL as CFURL) as! [CTFontDescriptor])[0]
func font(_ size: CGFloat, weight: Int) -> CTFont {
    let wght = 0x77676874 // 'wght'
    let d = CTFontDescriptorCreateCopyWithAttributes(baseDesc, [kCTFontVariationAttribute: [wght: weight]] as CFDictionary)
    return CTFontCreateWithFontDescriptor(d, size, nil)
}

func load(_ url: URL) -> CGImage {
    let src = CGImageSourceCreateWithURL(url as CFURL, nil)!
    return CGImageSourceCreateImageAtIndex(src, 0, nil)!
}

/// Centred, wrapped text in `rect` (CG coordinates, origin bottom-left). Returns the used height.
@discardableResult
func drawText(_ ctx: CGContext, _ text: String, font f: CTFont, color: CGColor, highlight: CGColor? = nil, in rect: CGRect, lineHeight: CGFloat) -> CGFloat {
    // Strip [ ] markers and remember the highlighted range.
    var plain = "", hlRange: NSRange? = nil
    var start = 0
    for ch in text {
        if ch == "[" { start = (plain as NSString).length; continue }
        if ch == "]" { hlRange = NSRange(location: start, length: (plain as NSString).length - start); continue }
        plain.append(ch)
    }
    var align = CTTextAlignment.center
    var lh = lineHeight
    let para: CTParagraphStyle = withUnsafePointer(to: &align) { ap in
        withUnsafePointer(to: &lh) { lp in
            let settings = [
                CTParagraphStyleSetting(spec: .alignment, valueSize: MemoryLayout<CTTextAlignment>.size, value: ap),
                CTParagraphStyleSetting(spec: .minimumLineHeight, valueSize: MemoryLayout<CGFloat>.size, value: lp),
                CTParagraphStyleSetting(spec: .maximumLineHeight, valueSize: MemoryLayout<CGFloat>.size, value: lp),
            ]
            return CTParagraphStyleCreate(settings, settings.count)
        }
    }
    let s = NSMutableAttributedString(string: plain, attributes: [
        NSAttributedString.Key(kCTFontAttributeName as String): f,
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): color,
        NSAttributedString.Key(kCTParagraphStyleAttributeName as String): para,
    ])
    if let r = hlRange, let h = highlight { s.addAttribute(NSAttributedString.Key(kCTForegroundColorAttributeName as String), value: h, range: r) }
    let fs = CTFramesetterCreateWithAttributedString(s)
    let fit = CTFramesetterSuggestFrameSizeWithConstraints(fs, CFRange(location: 0, length: 0), nil, CGSize(width: rect.width, height: .greatestFiniteMagnitude), nil)
    // Anchor the block to the top of rect.
    let box = CGRect(x: rect.minX, y: rect.maxY - ceil(fit.height), width: rect.width, height: ceil(fit.height))
    let frame = CTFramesetterCreateFrame(fs, CFRange(location: 0, length: 0), CGPath(rect: box, transform: nil), nil)
    CTFrameDraw(frame, ctx)
    return ceil(fit.height)
}

for (n, sl) in slides.enumerated() {
    let ctx = CGContext(data: nil, width: W, height: H, bitsPerComponent: 8, bytesPerRow: W * 4, space: cs,
                        bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    ctx.interpolationQuality = .high
    ctx.setShouldAntialias(true); ctx.setShouldSmoothFonts(true)

    // ---- background: brand gradient (light slides) or deep night gradient (dark slide)
    let colors = sl.dark ? [rgb(0x0B1220), rgb(0x0F3D48)] : [rgb(0x02C884), rgb(0x01A4FE)]
    let g = CGGradient(colorsSpace: cs, colors: colors as CFArray, locations: [0, 1])!
    // alternate the diagonal so neighbouring screenshots don't look identical in the carousel
    let flip = n % 2 == 1
    ctx.drawLinearGradient(g, start: CGPoint(x: flip ? CGFloat(W) : 0, y: CGFloat(H)), end: CGPoint(x: flip ? 0 : CGFloat(W), y: 0), options: [])
    // soft decorative rings
    ctx.setStrokeColor(rgb(0xFFFFFF, sl.dark ? 0.06 : 0.12)); ctx.setLineWidth(3)
    ctx.strokeEllipse(in: CGRect(x: flip ? -260 : 640, y: 1240, width: 700, height: 700))
    ctx.strokeEllipse(in: CGRect(x: flip ? 700 : -220, y: 300, width: 560, height: 560))

    // ---- headline + subline
    let highlight = sl.dark ? rgb(0x34E0A1) : rgb(0xFFE15A)
    let top: CGFloat = 92
    let hH = drawText(ctx, sl.headline, font: font(78, weight: 800), color: rgb(0xFFFFFF), highlight: highlight,
                      in: CGRect(x: 60, y: 0, width: CGFloat(W) - 120, height: CGFloat(H) - top), lineHeight: 92)
    drawText(ctx, sl.sub, font: font(38, weight: 500), color: rgb(0xFFFFFF, 0.9),
             in: CGRect(x: 80, y: 0, width: CGFloat(W) - 160, height: CGFloat(H) - top - hH - 22), lineHeight: 48)

    // ---- phone: screenshot cropped above the system nav bar, in a dark rounded frame
    let shot = load(rawDir.appendingPathComponent(sl.file + ".png"))
    let cropH = Int(Double(shot.height) * 0.95) // drop the 3-button nav bar strip
    let screen = shot.cropping(to: CGRect(x: 0, y: 0, width: shot.width, height: cropH))!
    let scrW: CGFloat = 652, scrH = scrW * CGFloat(cropH) / CGFloat(shot.width)
    let bez: CGFloat = 18
    let phoneTop: CGFloat = 448
    let frameRect = CGRect(x: (CGFloat(W) - scrW) / 2 - bez, y: CGFloat(H) - phoneTop - scrH - 2 * bez, width: scrW + 2 * bez, height: scrH + 2 * bez)
    let scrRect = frameRect.insetBy(dx: bez, dy: bez)

    ctx.saveGState()
    ctx.setShadow(offset: CGSize(width: 0, height: -24), blur: 60, color: rgb(0x000000, 0.35))
    ctx.addPath(CGPath(roundedRect: frameRect, cornerWidth: 78, cornerHeight: 78, transform: nil))
    ctx.setFillColor(rgb(0x0A0F14)); ctx.fillPath()
    ctx.restoreGState()
    // thin highlight edge on the frame
    ctx.addPath(CGPath(roundedRect: frameRect.insetBy(dx: 1.5, dy: 1.5), cornerWidth: 77, cornerHeight: 77, transform: nil))
    ctx.setStrokeColor(rgb(0xFFFFFF, 0.18)); ctx.setLineWidth(3); ctx.strokePath()

    ctx.saveGState()
    ctx.addPath(CGPath(roundedRect: scrRect, cornerWidth: 60, cornerHeight: 60, transform: nil)); ctx.clip()
    ctx.draw(screen, in: scrRect)
    ctx.restoreGState()
    // punch-hole camera
    ctx.setFillColor(rgb(0x05080B))
    ctx.fillEllipse(in: CGRect(x: scrRect.midX - 13, y: scrRect.maxY - 22 - 26, width: 26, height: 26))

    let url = outDir.appendingPathComponent(String(format: "%@.png", sl.out))
    let d = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(d, ctx.makeImage()!, nil)
    CGImageDestinationFinalize(d)
    print(url.path)
}
