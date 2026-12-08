//
//  WotaGeiCam · iOS SwiftUI 玻璃 Dock 骨架
//
//  与三端共用令牌一致：520×88、圆角 32、三段等距、左镜头 / 中录制 / 右相册。
//  只描述结构、材质与动效，不改动既有录制业务。
//

import SwiftUI

struct GlassDock: View {
    // 共用令牌（与 xplat/kt/PlatformTokens.kt 同名字段）
    private let dockWidth: CGFloat = 420   // 原 520，宽 −19%
    private let dockHeight: CGFloat = 88
    private let corner: CGFloat = 32
    private let padding: CGFloat = 14      // 原 20
    private let planet: CGFloat = 56
    private let ring: CGFloat = 88
    private let ringStroke: CGFloat = 3
    private let ringGapDegrees: Double = 24

    @State private var recording = false
    @State private var segmentRemaining: Double = 1.0

    var body: some View {
        HStack(spacing: 0) {
            sideSlot(title: "广角", subtitle: "13mm")
            Spacer(minLength: 0)
            planetButton
            Spacer(minLength: 0)
            sideSlot(title: "相册", subtitle: nil)
        }
        .padding(padding)
        .frame(width: dockWidth, height: dockHeight)
        // 三端共用：玻璃 alpha 0.58；iOS 用系统材质，Reduce Transparency 自动回退
        .glassEffect(.regular, in: .rect(cornerRadius: corner))
        .overlay(
            RoundedRectangle(cornerRadius: corner)
                .stroke(Color.white.opacity(0.20), lineWidth: 1)
        )
        // 动效：Dock 0.42s / 阻尼 0.88
        .animation(.spring(response: 0.42, dampingFraction: 0.88), value: recording)
    }

    private func sideSlot(title: String, subtitle: String?) -> some View {
        VStack(spacing: 2) {
            Text(title)
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(Color(red: 0.96, green: 0.95, blue: 0.93))
            if let subtitle {
                Text(subtitle)
                    .font(.system(size: 8))
                    .foregroundStyle(Color(red: 0.71, green: 0.68, blue: 0.64))
            }
        }
        .frame(width: 64, height: 48)   // 原 72 宽
        .glassEffect(.thin, in: .rect(cornerRadius: 24))
    }

    private var planetButton: some View {
        ZStack {
            // 星环：缺口 24°，最多 2 层
            Circle()
                .trim(from: 0, to: 1 - ringGapDegrees / 360)
                .stroke(Color(red: 1.0, green: 0.42, blue: 0.24), lineWidth: ringStroke)
                .frame(width: ring, height: ring)
                .rotationEffect(.degrees(-90))
            Circle()
                .fill(Color(red: 1.0, green: 0.30, blue: 0.31))
                .frame(width: planet, height: planet)
        }
        .contentShape(Circle())
        .onTapGesture { recording.toggle() }
        // 按压 0.18s / 阻尼 0.90
        .animation(.spring(response: 0.18, dampingFraction: 0.90), value: recording)
    }
}

#Preview {
    GlassDock()
        .padding(40)
        .background(Color(red: 0.04, green: 0.04, blue: 0.035))
}
