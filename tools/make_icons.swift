// Builds the PumpKhoj Android icon set from one full-bleed square source image.
// usage: swift make_icons.swift <source image> <app/src/main/res dir> <docs dir>
import Foundation
import CoreGraphics
import ImageIO
import UniformTypeIdentifiers

let args = CommandLine.arguments
let srcURL = URL(fileURLWithPath: args[1])
let resDir = URL(fileURLWithPath: args[2])
let docsDir = URL(fileURLWithPath: args[3])

guard let isrc = CGImageSourceCreateWithURL(srcURL as CFURL, nil),
      let source = CGImageSourceCreateImageAtIndex(isrc, 0, nil) else { fatalError("cannot read source") }
let W = source.width, H = source.height
let cs = CGColorSpace(name: CGColorSpace.sRGB)!

func rgbaContext(_ w: Int, _ h: Int) -> CGContext {
    let c = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4, space: cs,
                      bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    c.interpolationQuality = .high
    c.setShouldAntialias(true)
    return c
}

// ---- read source pixels
let sctx = rgbaContext(W, H)
sctx.draw(source, in: CGRect(x: 0, y: 0, width: W, height: H))
let sp = sctx.data!.bindMemory(to: UInt8.self, capacity: W * H * 4)
@inline(__always) func px(_ x: Int, _ y: Int) -> (Double, Double, Double) {
    // CG bitmap row 0 is the TOP row of the image when drawn this way
    let i = (y * W + x) * 4
    return (Double(sp[i]), Double(sp[i + 1]), Double(sp[i + 2]))
}
func sample(_ fx: Double, _ fy: Double) -> (Double, Double, Double) {
    let cx = Int(fx * Double(W - 1)), cy = Int(fy * Double(H - 1)), r = 12
    var s = (0.0, 0.0, 0.0); var n = 0.0
    for y in max(0, cy - r)...min(H - 1, cy + r) { for x in max(0, cx - r)...min(W - 1, cx + r) {
        let p = px(x, y); s.0 += p.0; s.1 += p.1; s.2 += p.2; n += 1 } }
    return (s.0 / n, s.1 / n, s.2 / n)
}
func hex(_ c: (Double, Double, Double)) -> String { String(format: "#FF%02X%02X%02X", Int(c.0.rounded()), Int(c.1.rounded()), Int(c.2.rounded())) }
let tl = sample(0.02, 0.02), tr = sample(0.98, 0.02), bl = sample(0.02, 0.98), br = sample(0.98, 0.98), mid = sample(0.5, 0.12)
print("SAMPLES tl=\(hex(tl)) tr=\(hex(tr)) bl=\(hex(bl)) br=\(hex(br)) topMid=\(hex(mid))")

// ---- white symbol mask: whiteness = min channel (background's red channel is ~0)
var mask = [UInt8](repeating: 0, count: W * H)
var minX = W, minY = H, maxX = 0, maxY = 0
for y in 0..<H { for x in 0..<W {
    let p = px(x, y)
    let mn = min(p.0, p.1, p.2)
    let a = max(0, min(1, (mn - 90) / (235 - 90)))
    let v = UInt8((a * 255).rounded())
    mask[y * W + x] = v
    if v > 128 { minX = min(minX, x); maxX = max(maxX, x); minY = min(minY, y); maxY = max(maxY, y) }
} }
let bw = maxX - minX + 1, bh = maxY - minY + 1
print("SYMBOL bbox x=\(minX)...\(maxX) y=\(minY)...\(maxY) size=\(bw)x\(bh) of \(W)x\(H)  heightFrac=\(Double(bh) / Double(H))")

// symbol as white-with-alpha image, cropped (with 2px margin for antialiasing)
let m = 2
let cx0 = max(0, minX - m), cy0 = max(0, minY - m), cw = min(W, maxX + m + 1) - cx0, ch = min(H, maxY + m + 1) - cy0
let symCtx = rgbaContext(cw, ch)
let dp = symCtx.data!.bindMemory(to: UInt8.self, capacity: cw * ch * 4)
for y in 0..<ch { for x in 0..<cw {
    let a = mask[(y + cy0) * W + (x + cx0)]
    let i = (y * cw + x) * 4
    dp[i] = a; dp[i + 1] = a; dp[i + 2] = a; dp[i + 3] = a   // premultiplied white
} }
let symbol = symCtx.makeImage()!

func save(_ img: CGImage, _ url: URL) {
    try? FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
    let d = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(d, img, nil)
    CGImageDestinationFinalize(d)
}

/// Draws the symbol centred on a size×size canvas with its height = frac × size.
func symbolCanvas(_ size: Int, heightFrac: Double, tint: (CGFloat, CGFloat, CGFloat)? = nil) -> CGImage {
    let c = rgbaContext(size, size)
    let h = Double(size) * heightFrac
    let w = h * Double(cw) / Double(ch)
    let rect = CGRect(x: (Double(size) - w) / 2, y: (Double(size) - h) / 2, width: w, height: h)
    c.draw(symbol, in: rect)
    return c.makeImage()!
}

/// Source image scaled to size, clipped to a rounded square (radiusFrac) or a circle.
func fromSource(_ size: Int, circle: Bool, radiusFrac: Double = 0.0, inset: Double = 0.0) -> CGImage {
    let c = rgbaContext(size, size)
    let s = Double(size), i = s * inset
    let r = CGRect(x: i, y: i, width: s - 2 * i, height: s - 2 * i)
    let path = circle ? CGPath(ellipseIn: r, transform: nil)
        : CGPath(roundedRect: r, cornerWidth: r.width * radiusFrac, cornerHeight: r.width * radiusFrac, transform: nil)
    c.addPath(path); c.clip()
    c.draw(source, in: r)
    return c.makeImage()!
}

let densities: [(String, Double)] = [("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)]

// 1) Adaptive foreground (108dp canvas). Pin height 58dp keeps head and tail inside the 66dp safe circle.
for (d, k) in densities {
    let size = Int((108 * k).rounded())
    save(symbolCanvas(size, heightFrac: 58.0 / 108.0), resDir.appendingPathComponent("mipmap-\(d)/ic_launcher_foreground.png"))
}
// 2) Legacy launcher icons (API 24–25): 48dp, rounded square and circle, 1dp inset like platform icons.
for (d, k) in densities {
    let size = Int((48 * k).rounded())
    save(fromSource(size, circle: false, radiusFrac: 0.22, inset: 1.0 / 48.0), resDir.appendingPathComponent("mipmap-\(d)/ic_launcher.png"))
    save(fromSource(size, circle: true, inset: 1.0 / 48.0), resDir.appendingPathComponent("mipmap-\(d)/ic_launcher_round.png"))
}
// 3) Notification small icon: white silhouette, 24dp with 1dp padding.
for (d, k) in densities {
    let size = Int((24 * k).rounded())
    save(symbolCanvas(size, heightFrac: 22.0 / 24.0), resDir.appendingPathComponent("drawable-\(d)/ic_stat_pumpkhoj.png"))
}
// 4) In-app logo (tinted in Compose): tight symbol, high resolution, density-independent.
save(symbolCanvas(512, heightFrac: 0.94), resDir.appendingPathComponent("drawable-nodpi/ic_logo.png"))
// 5) Google Play icon: 512×512 full-bleed square straight from the source artwork.
save(fromSource(512, circle: false), docsDir.appendingPathComponent("play_store_icon_512.png"))
// 6) Preview sheet for a visual check (adaptive layers composited with circle/squircle masks).
print("DONE")
