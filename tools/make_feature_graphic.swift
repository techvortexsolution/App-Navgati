// Builds the Google Play feature graphic (1024×500, opaque 24-bit PNG) plus Figma helpers.
// usage: swift tools/make_feature_graphic.swift <font .ttf> <launcher icon png> <output dir>
// Rendered at 2× and downsampled for crisp edges. Everything is vector-drawn (no device frame,
// no real map tiles, no brand names), and every key element sits inside the safe zone below.
import Foundation
import CoreGraphics
import CoreText
import ImageIO
import UniformTypeIdentifiers

let args = CommandLine.arguments
let fontURL = URL(fileURLWithPath: args[1]), iconURL = URL(fileURLWithPath: args[2]), outDir = URL(fileURLWithPath: args[3])
try? FileManager.default.createDirectory(at: outDir, withIntermediateDirectories: true)

let W: CGFloat = 1024, H: CGFloat = 500, S: CGFloat = 2 // supersampling
/// Safe zone (Google shows cutoff zones but no pixel values; this is deliberately conservative).
let safe = CGRect(x: 112, y: 56, width: 800, height: 388)

let cs = CGColorSpace(name: CGColorSpace.sRGB)!
func rgb(_ hex: UInt32, _ a: CGFloat = 1) -> CGColor {
    CGColor(srgbRed: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255, blue: CGFloat(hex & 0xFF) / 255, alpha: a)
}
let baseDesc = (CTFontManagerCreateFontDescriptorsFromURL(fontURL as CFURL) as! [CTFontDescriptor])[0]
func font(_ size: CGFloat, _ weight: Int) -> CTFont {
    let d = CTFontDescriptorCreateCopyWithAttributes(baseDesc, [kCTFontVariationAttribute: [0x77676874: weight]] as CFDictionary)
    return CTFontCreateWithFontDescriptor(d, size, nil)
}
func loadImage(_ url: URL) -> CGImage { CGImageSourceCreateImageAtIndex(CGImageSourceCreateWithURL(url as CFURL, nil)!, 0, nil)! }

// ---------- drawing helpers (top-left coordinates via a flipped CTM)
final class Canvas {
    let c: CGContext
    init(opaque: Bool) {
        c = CGContext(data: nil, width: Int(W * S), height: Int(H * S), bitsPerComponent: 8, bytesPerRow: Int(W * S) * 4, space: cs,
                      bitmapInfo: (opaque ? CGImageAlphaInfo.noneSkipLast : CGImageAlphaInfo.premultipliedLast).rawValue)!
        c.interpolationQuality = .high; c.setShouldAntialias(true); c.setShouldSmoothFonts(true)
        c.translateBy(x: 0, y: H * S); c.scaleBy(x: S, y: -S)
        c.textMatrix = CGAffineTransform(scaleX: 1, y: -1)
    }
    func line(_ parts: [(String, CTFont, CGColor)], kern: CGFloat = 0) -> CTLine {
        let s = NSMutableAttributedString()
        for (t, f, col) in parts {
            s.append(NSAttributedString(string: t, attributes: [
                NSAttributedString.Key(kCTFontAttributeName as String): f,
                NSAttributedString.Key(kCTForegroundColorAttributeName as String): col,
                NSAttributedString.Key(kCTKernAttributeName as String): kern,
            ]))
        }
        return CTLineCreateWithAttributedString(s)
    }
    func width(_ l: CTLine) -> CGFloat { CGFloat(CTLineGetTypographicBounds(l, nil, nil, nil)) }
    /// Draws with the baseline at y.
    func text(_ l: CTLine, x: CGFloat, baseline y: CGFloat) { c.textPosition = CGPoint(x: x, y: y); CTLineDraw(l, c) }
    /// Vertically centres the line's cap height on cy.
    func text(_ l: CTLine, x: CGFloat, centerY cy: CGFloat, cap: CGFloat) { text(l, x: x, baseline: cy + cap / 2) }
    func rr(_ r: CGRect, _ rad: CGFloat) -> CGPath { CGPath(roundedRect: r, cornerWidth: rad, cornerHeight: rad, transform: nil) }
    func fill(_ p: CGPath, _ col: CGColor) { c.addPath(p); c.setFillColor(col); c.fillPath() }
    func shadow(_ blur: CGFloat, _ dy: CGFloat, _ a: CGFloat, _ col: UInt32 = 0x0B3B4A) {
        // shadow offsets live in device space (y up), so a downward shadow is negative
        c.setShadow(offset: CGSize(width: 0, height: -dy * S), blur: blur * S, color: rgb(col, a))
    }
    func image(_ img: CGImage, _ r: CGRect) {
        c.saveGState(); c.translateBy(x: r.minX, y: r.maxY); c.scaleBy(x: 1, y: -1)
        c.draw(img, in: CGRect(x: 0, y: 0, width: r.width, height: r.height)); c.restoreGState()
    }
    /// Downsample to 1024×500 and save.
    func save(_ name: String, opaque: Bool) {
        let big = c.makeImage()!
        let o = CGContext(data: nil, width: Int(W), height: Int(H), bitsPerComponent: 8, bytesPerRow: Int(W) * 4, space: cs,
                          bitmapInfo: (opaque ? CGImageAlphaInfo.noneSkipLast : CGImageAlphaInfo.premultipliedLast).rawValue)!
        o.interpolationQuality = .high
        o.draw(big, in: CGRect(x: 0, y: 0, width: W, height: H))
        let url = outDir.appendingPathComponent(name)
        let d = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil)!
        CGImageDestinationAddImage(d, o.makeImage()!, nil); CGImageDestinationFinalize(d)
        print(url.path)
    }
}

/// Simple fuel-pump glyph in a size×size box.
func pumpGlyph(_ v: Canvas, _ r: CGRect, _ col: CGColor, window: CGColor = rgb(0xFFFFFF, 0.9)) {
    let s = r.width
    let body = CGRect(x: r.minX + s * 0.18, y: r.minY + s * 0.12, width: s * 0.46, height: s * 0.76)
    v.fill(v.rr(body, s * 0.08), col)
    v.fill(v.rr(CGRect(x: body.minX + s * 0.08, y: body.minY + s * 0.1, width: body.width - s * 0.16, height: s * 0.2), s * 0.04), window)
    let hose = CGMutablePath()
    hose.move(to: CGPoint(x: body.maxX, y: body.minY + s * 0.22))
    hose.addLine(to: CGPoint(x: r.minX + s * 0.8, y: body.minY + s * 0.32))
    hose.addLine(to: CGPoint(x: r.minX + s * 0.8, y: body.minY + s * 0.62))
    hose.addQuadCurve(to: CGPoint(x: r.minX + s * 0.7, y: body.minY + s * 0.66), control: CGPoint(x: r.minX + s * 0.8, y: body.minY + s * 0.7))
    v.c.addPath(hose); v.c.setStrokeColor(col); v.c.setLineWidth(s * 0.08); v.c.setLineCap(.round); v.c.setLineJoin(.round); v.c.strokePath()
}

/// Teardrop map pin; (x, tipY) is the tip.
func pinPath(x: CGFloat, tipY: CGFloat, r: CGFloat) -> (CGPath, CGPoint) {
    let cy = tipY - r * 1.75
    let d = tipY - cy, ang = asin(r / d)
    let p = CGMutablePath()
    p.move(to: CGPoint(x: x, y: tipY))
    p.addLine(to: CGPoint(x: x + r * cos(ang), y: cy + r * sin(ang)))
    p.addArc(center: CGPoint(x: x, y: cy), radius: r, startAngle: ang, endAngle: .pi - ang, clockwise: true)
    p.closeSubpath()
    return (p, CGPoint(x: x, y: cy))
}

func smallPin(_ v: Canvas, x: CGFloat, tipY: CGFloat, r: CGFloat, color: UInt32, label: String) {
    let (p, c) = pinPath(x: x, tipY: tipY, r: r)
    v.c.saveGState(); v.shadow(6, 3, 0.25); v.fill(p, rgb(0xFFFFFF)); v.c.restoreGState()
    v.c.setFillColor(rgb(color)); v.c.fillEllipse(in: CGRect(x: c.x - r * 0.74, y: c.y - r * 0.74, width: r * 1.48, height: r * 1.48))
    let f = font(r * (label.count > 1 ? 0.62 : 0.8), 800)
    let l = v.line([(label, f, rgb(0xFFFFFF))])
    v.text(l, x: c.x - v.width(l) / 2, centerY: c.y, cap: r * (label.count > 1 ? 0.44 : 0.58))
}

// ---------- background
func background(_ v: Canvas) {
    let c = v.c
    let g = CGGradient(colorsSpace: cs, colors: [rgb(0x00B37E), rgb(0x0097B2), rgb(0x0A6FD6)] as CFArray, locations: [0, 0.5, 1])!
    c.drawLinearGradient(g, start: CGPoint(x: 0, y: 0), end: CGPoint(x: W, y: H), options: [])
    // soft light blooms for depth
    for (pt, rad, a) in [(CGPoint(x: 210, y: 70), 330.0, 0.22), (CGPoint(x: 980, y: 470), 300.0, 0.16)] as [(CGPoint, CGFloat, CGFloat)] {
        let rg = CGGradient(colorsSpace: cs, colors: [rgb(0xFFFFFF, a), rgb(0xFFFFFF, 0)] as CFArray, locations: [0, 1])!
        c.drawRadialGradient(rg, startCenter: pt, startRadius: 0, endCenter: pt, endRadius: rad, options: [])
    }
    // faint contour rings at the left edge (background element, edge only)
    c.setStrokeColor(rgb(0xFFFFFF, 0.07)); c.setLineWidth(1.5)
    for i in 0..<5 { let r = 120 + CGFloat(i) * 46; c.strokeEllipse(in: CGRect(x: -60 - r, y: 430 - r, width: r * 2, height: r * 2)) }
}

// ---------- stylised map panel
let panel = CGRect(x: 540, y: 36, width: 560, height: 428) // bleeds off the right edge on purpose
func mapPanel(_ v: Canvas) {
    let c = v.c
    let shape = v.rr(panel, 34)
    c.saveGState(); v.shadow(40, 18, 0.35, 0x06283D); v.fill(shape, rgb(0xEAF4EF)); c.restoreGState()
    c.saveGState(); c.addPath(shape); c.clip()
    // base = road colour; city blocks are drawn on top so the gaps read as streets
    v.fill(CGPath(rect: panel, transform: nil), rgb(0xFFFFFF))
    var seed: UInt64 = 0x9E3779B97F4A7C15
    func rnd() -> CGFloat { seed = seed &* 6364136223846793005 &+ 1442695040888963407; return CGFloat((seed >> 33) % 10_000) / 10_000 }
    c.saveGState()
    c.translateBy(x: panel.midX, y: panel.midY); c.rotate(by: -0.21)
    var x: CGFloat = -420
    while x < 420 {
        let bw = 46 + rnd() * 40, gapX: CGFloat = rnd() < 0.18 ? 15 : 7
        var y: CGFloat = -360
        while y < 360 {
            let bh = 34 + rnd() * 34, gapY: CGFloat = rnd() < 0.15 ? 15 : 7
            let park = rnd() < 0.09
            v.fill(v.rr(CGRect(x: x, y: y, width: bw, height: bh), 6), park ? rgb(0xCDEBD8) : rgb(0xE6F0EB))
            if !park && rnd() < 0.5 { // a few building footprints for texture
                v.fill(v.rr(CGRect(x: x + 6, y: y + 6, width: bw * (0.35 + rnd() * 0.3), height: bh * 0.45), 3), rgb(0xDCE8E2))
            }
            y += bh + gapY
        }
        x += bw + gapX
    }
    c.restoreGState()
    // river with a soft bank
    let river = CGMutablePath()
    river.move(to: CGPoint(x: 735, y: 10)); river.addCurve(to: CGPoint(x: 770, y: 500), control1: CGPoint(x: 668, y: 170), control2: CGPoint(x: 835, y: 320))
    c.setLineCap(.round)
    c.addPath(river); c.setStrokeColor(rgb(0xD5EAF8)); c.setLineWidth(42); c.strokePath()
    c.addPath(river); c.setStrokeColor(rgb(0xAFD6F3)); c.setLineWidth(30); c.strokePath()
    // arterial roads: casing then fill
    func road(_ from: CGPoint, _ to: CGPoint, _ ctrl: CGPoint, w: CGFloat, fillCol: UInt32 = 0xFFFFFF, casing: UInt32 = 0xD6E2DC) {
        let p = CGMutablePath(); p.move(to: from); p.addQuadCurve(to: to, control: ctrl)
        c.addPath(p); c.setStrokeColor(rgb(casing)); c.setLineWidth(w + 4); c.strokePath()
        c.addPath(p); c.setStrokeColor(rgb(fillCol)); c.setLineWidth(w); c.strokePath()
    }
    road(CGPoint(x: 650, y: 0), CGPoint(x: 930, y: 500), CGPoint(x: 800, y: 230), w: 10)
    road(CGPoint(x: 520, y: 380), CGPoint(x: 1100, y: 330), CGPoint(x: 820, y: 420), w: 9)
    road(CGPoint(x: 520, y: 236), CGPoint(x: 1100, y: 186), CGPoint(x: 820, y: 262), w: 13, fillCol: 0xFDE3A0, casing: 0xEACB7E)
    // scattered station pins (decoration)
    smallPin(v, x: 1010, tipY: 300, r: 13, color: 0x10B981, label: "C")
    smallPin(v, x: 958, tipY: 410, r: 13, color: 0xF59E0B, label: "P")
    smallPin(v, x: 1040, tipY: 150, r: 13, color: 0x3B82F6, label: "EV")
    smallPin(v, x: 700, tipY: 120, r: 12, color: 0xF59E0B, label: "P")
    c.restoreGState()
    // panel rim
    c.addPath(v.rr(panel.insetBy(dx: 1, dy: 1), 33)); c.setStrokeColor(rgb(0xFFFFFF, 0.6)); c.setLineWidth(2); c.strokePath()
}

// ---------- full graphic
let icon = loadImage(iconURL)
let v = Canvas(opaque: true)
background(v)
mapPanel(v)

// route from "you" to the hero pin
let you = CGPoint(x: 640, y: 150), pinX: CGFloat = 852, pinTip: CGFloat = 228
let route = CGMutablePath()
route.move(to: you); route.addCurve(to: CGPoint(x: pinX, y: pinTip - 4), control1: CGPoint(x: 720, y: 90), control2: CGPoint(x: 800, y: 250))
v.c.addPath(route); v.c.setStrokeColor(rgb(0xFFFFFF)); v.c.setLineWidth(11); v.c.setLineCap(.round); v.c.strokePath()
v.c.addPath(route); v.c.setStrokeColor(rgb(0x2563EB)); v.c.setLineWidth(6); v.c.setLineDash(phase: 0, lengths: [1, 12]); v.c.strokePath()
v.c.setLineDash(phase: 0, lengths: [])
// you-are-here dot
v.c.setFillColor(rgb(0x2563EB, 0.18)); v.c.fillEllipse(in: CGRect(x: you.x - 26, y: you.y - 26, width: 52, height: 52))
v.c.saveGState(); v.shadow(6, 2, 0.3); v.c.setFillColor(rgb(0xFFFFFF)); v.c.fillEllipse(in: CGRect(x: you.x - 12, y: you.y - 12, width: 24, height: 24)); v.c.restoreGState()
v.c.setFillColor(rgb(0x2563EB)); v.c.fillEllipse(in: CGRect(x: you.x - 8, y: you.y - 8, width: 16, height: 16))

// hero pin (brand gradient, white ring, pump glyph) with a ground shadow
let ground = CGRect(x: pinX - 26, y: pinTip - 7, width: 52, height: 14)
let gg = CGGradient(colorsSpace: cs, colors: [rgb(0x06283D, 0.35), rgb(0x06283D, 0)] as CFArray, locations: [0, 1])!
v.c.saveGState(); v.c.translateBy(x: ground.midX, y: ground.midY); v.c.scaleBy(x: 1, y: 0.3)
v.c.drawRadialGradient(gg, startCenter: .zero, startRadius: 0, endCenter: .zero, endRadius: 30, options: []); v.c.restoreGState()
let (hp, hc) = pinPath(x: pinX, tipY: pinTip, r: 42)
v.c.saveGState(); v.shadow(22, 12, 0.35); v.fill(hp, rgb(0xFFFFFF)); v.c.restoreGState()
let (inner, _) = pinPath(x: pinX, tipY: pinTip - 9, r: 35)
v.c.saveGState(); v.c.addPath(inner); v.c.clip()
let pg = CGGradient(colorsSpace: cs, colors: [rgb(0x02C884), rgb(0x01A4FE)] as CFArray, locations: [0, 1])!
v.c.drawLinearGradient(pg, start: CGPoint(x: pinX - 35, y: hc.y - 40), end: CGPoint(x: pinX + 35, y: pinTip), options: [])
v.c.restoreGState()
pumpGlyph(v, CGRect(x: hc.x - 23, y: hc.y - 25, width: 46, height: 46), rgb(0xFFFFFF), window: rgb(0x00A9C9))

// queue status chip (private notes feature)
do {
    let l = v.line([("Short queue · 5 min", font(14.5, 700), rgb(0x0F172A))])
    let w = v.width(l) + 46, r = CGRect(x: 906 - w, y: 252, width: w, height: 34)
    v.c.saveGState(); v.shadow(16, 6, 0.22); v.fill(v.rr(r, 17), rgb(0xFFFFFF)); v.c.restoreGState()
    v.c.setFillColor(rgb(0x10B981)); v.c.fillEllipse(in: CGRect(x: r.minX + 15, y: r.midY - 5.5, width: 11, height: 11))
    v.text(l, x: r.minX + 34, centerY: r.midY, cap: 10.5)
}

// floating station card
do {
    let card = CGRect(x: 512, y: 300, width: 278, height: 118)
    v.c.saveGState(); v.shadow(34, 16, 0.32, 0x06283D); v.fill(v.rr(card, 22), rgb(0xFFFFFF)); v.c.restoreGState()
    let tile = CGRect(x: card.minX + 16, y: card.minY + 16, width: 46, height: 46)
    v.fill(v.rr(tile, 14), rgb(0xDDF6EC))
    pumpGlyph(v, tile.insetBy(dx: 10, dy: 10), rgb(0x0E9F6E), window: rgb(0xDDF6EC))
    v.text(v.line([("City CNG Station", font(17.5, 800), rgb(0x0F172A))]), x: tile.maxX + 13, baseline: card.minY + 36)
    v.text(v.line([("1.2 km away", font(13.5, 600), rgb(0x64748B))]), x: tile.maxX + 13, baseline: card.minY + 56)
    // fuel pills
    var px = card.minX + 16
    for (t, bg, fg) in [("CNG", 0xDDF6EC, 0x0E9F6E), ("Petrol", 0xFEF1D6, 0xC2780A)] as [(String, UInt32, UInt32)] {
        let l = v.line([(t, font(12.5, 700), rgb(fg))])
        let r = CGRect(x: px, y: card.minY + 78, width: v.width(l) + 30, height: 26)
        v.fill(v.rr(r, 13), rgb(bg))
        v.c.setFillColor(rgb(fg)); v.c.fillEllipse(in: CGRect(x: r.minX + 10, y: r.midY - 3.5, width: 7, height: 7))
        v.text(l, x: r.minX + 21, centerY: r.midY, cap: 9)
        px = r.maxX + 8
    }
    // Go button
    let go = CGRect(x: card.maxX - 82, y: card.minY + 72, width: 66, height: 34)
    v.fill(v.rr(go, 12), rgb(0x0E9F6E))
    let arrow = CGMutablePath()
    let ax = go.minX + 17, ay = go.midY
    arrow.move(to: CGPoint(x: ax, y: ay - 7)); arrow.addLine(to: CGPoint(x: ax + 6, y: ay + 7)); arrow.addLine(to: CGPoint(x: ax, y: ay + 4)); arrow.addLine(to: CGPoint(x: ax - 6, y: ay + 7)); arrow.closeSubpath()
    v.fill(arrow, rgb(0xFFFFFF))
    v.text(v.line([("Go", font(15, 800), rgb(0xFFFFFF))]), x: go.minX + 30, centerY: go.midY, cap: 11)
}

// ---------- left copy block (inside the safe zone)
let lx = safe.minX + 6
// brand lockup: small app icon + name
v.c.saveGState(); v.shadow(10, 4, 0.25)
v.c.addPath(v.rr(CGRect(x: lx, y: 84, width: 44, height: 44), 12)); v.c.clip()
v.image(icon, CGRect(x: lx - 2, y: 82, width: 48, height: 48)); v.c.restoreGState()
v.text(v.line([("PumpKhoj", font(24, 800), rgb(0xFFFFFF))], kern: 0.2), x: lx + 56, centerY: 106, cap: 17)
// headline
let hf = font(50, 800)
v.c.saveGState(); v.shadow(14, 4, 0.18, 0x003B33)
v.text(v.line([("CNG", hf, rgb(0xFFE15A)), (" & Petrol", hf, rgb(0xFFFFFF))], kern: -0.6), x: lx - 2, baseline: 205)
v.text(v.line([("Pumps Near You", hf, rgb(0xFFFFFF))], kern: -0.6), x: lx - 2, baseline: 262)
v.c.restoreGState()
v.text(v.line([("20,000+ stations across India, even offline", font(18.5, 600), rgb(0xFFFFFF, 0.92))]), x: lx, baseline: 304)
// benefit ticks
var tx = lx
for t in ["No ads", "No login", "Fuel log"] {
    let l = v.line([(t, font(15.5, 700), rgb(0xFFFFFF))])
    let r = CGRect(x: tx, y: 336, width: v.width(l) + 46, height: 36)
    v.fill(v.rr(r, 18), rgb(0xFFFFFF, 0.16))
    v.c.addPath(v.rr(r.insetBy(dx: 0.75, dy: 0.75), 17.25)); v.c.setStrokeColor(rgb(0xFFFFFF, 0.35)); v.c.setLineWidth(1.5); v.c.strokePath()
    // check mark
    let cc = CGPoint(x: r.minX + 18, y: r.midY)
    v.c.setFillColor(rgb(0xFFE15A)); v.c.fillEllipse(in: CGRect(x: cc.x - 8, y: cc.y - 8, width: 16, height: 16))
    let ck = CGMutablePath(); ck.move(to: CGPoint(x: cc.x - 3.8, y: cc.y)); ck.addLine(to: CGPoint(x: cc.x - 1, y: cc.y + 3)); ck.addLine(to: CGPoint(x: cc.x + 4, y: cc.y - 3))
    v.c.addPath(ck); v.c.setStrokeColor(rgb(0x0B5E4A)); v.c.setLineWidth(2.2); v.c.setLineCap(.round); v.c.setLineJoin(.round); v.c.strokePath()
    v.text(l, x: r.minX + 32, centerY: r.midY, cap: 11)
    tx = r.maxX + 10
}
v.save("feature_graphic_1024x500.png", opaque: true)

// ---------- background only (restyle copy in Figma)
let b = Canvas(opaque: true); background(b); mapPanel(b); b.save("feature_graphic_background.png", opaque: true)

// ---------- safe-zone overlay guide (Figma only, never upload)
let o = Canvas(opaque: false)
o.c.setFillColor(rgb(0xFF2D55, 0.3)); o.c.fill(CGRect(x: 0, y: 0, width: W, height: H))
o.c.clear(safe)
o.c.setStrokeColor(rgb(0xFF2D55, 0.95)); o.c.setLineWidth(2); o.c.setLineDash(phase: 0, lengths: [10, 8]); o.c.stroke(safe)
o.c.setStrokeColor(rgb(0xFFFFFF, 0.95)); o.c.setLineDash(phase: 0, lengths: [6, 6])
o.c.strokeEllipse(in: CGRect(x: W / 2 - 48, y: H / 2 - 48, width: 96, height: 96))
o.text(o.line([("SAFE ZONE 800×388 · logo, name, slogan inside · circle = video play button", font(14, 700), rgb(0xFFFFFF))]), x: safe.minX + 8, baseline: safe.maxY + 30)
o.save("feature_graphic_safe_zone_overlay.png", opaque: false)
