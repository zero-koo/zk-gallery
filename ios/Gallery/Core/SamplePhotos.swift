#if DEBUG
    import SwiftUI

    /// 유리가 비치는 것을 보려고 그린 풍경. 격자(zk-gallery#57)가 생기면 지운다.
    struct SamplePhotos: View {
        var body: some View {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 2), count: 3), spacing: 2) {
                ForEach(0..<60, id: \.self) { index in
                    SampleLandscape(index: index).aspectRatio(1, contentMode: .fit)
                }
            }
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: "Sample photos"))
        }
    }

    private struct SampleLandscape: View {
        let index: Int

        /// 하늘 위, 하늘 아래, 해, 땅. 아주 밝은 눈밭과 아주 어두운 밤을 넣어 메뉴의 글이 읽히는지 본다.
        private static let scenes: [[UInt32]] = [
            [0x2F7FD6, 0xBFE3FF, 0xFFF6D0, 0x2E7D4F], [0xFF7A45, 0xFFD08A, 0xFFF1C2, 0x5B2A4A],
            [0xFDFEFF, 0xEEF4FA, 0xFFFFFF, 0xFFFFFF], [0x02040A, 0x0B1430, 0xE8ECFF, 0x010204],
            [0xF7A8C4, 0xFFE3EC, 0xFFFFFF, 0xC2185B], [0x0E8C9B, 0xA6F0E4, 0xFFFBE0, 0xE9C46A],
            [0x5B4BB5, 0xE7A6D8, 0xFFE9B0, 0x1D1B4C], [0xF4B400, 0xFFE27A, 0xFFFFFF, 0xB3431E],
        ]

        var body: some View {
            Canvas { context, size in
                let scene = Self.scenes[(index * 5 + index / 3 * 2) % Self.scenes.count].map(Color.init(hex:))
                let bounds = CGRect(origin: .zero, size: size)
                let sky = Gradient(colors: [scene[0], scene[1]])
                context.fill(Path(bounds), with: .linearGradient(sky, startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)))

                let sun = size.width * (0.2 + 0.15 * CGFloat(index % 5))
                context.fill(Path(ellipseIn: CGRect(x: sun, y: size.height * 0.2, width: 24, height: 24)), with: .color(scene[2]))

                for ridge in 0..<3 {
                    var hills = Path()
                    hills.move(to: CGPoint(x: 0, y: size.height))
                    for x in stride(from: 0, through: size.width + 4, by: 4) {
                        let wave = sin(x / size.width * 5 + CGFloat(index * 2 + ridge * 3)) * 0.08
                        hills.addLine(to: CGPoint(x: x, y: size.height * (0.55 + 0.15 * CGFloat(ridge) + wave)))
                    }
                    hills.addLine(to: CGPoint(x: size.width + 4, y: size.height))
                    context.fill(hills, with: .color(scene[3].opacity(0.45 + 0.25 * Double(ridge))))
                }
            }
        }
    }

    extension Color {
        fileprivate init(hex: UInt32) {
            self.init(
                red: Double(hex >> 16 & 0xFF) / 255,
                green: Double(hex >> 8 & 0xFF) / 255,
                blue: Double(hex & 0xFF) / 255
            )
        }
    }
#endif
