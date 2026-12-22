import AppKit
import SwiftUI

@main
struct LiteMarkMacApp: App {
    @StateObject private var state = AppState()

    init() {
        NSApplication.shared.setActivationPolicy(.regular)
        DispatchQueue.main.async {
            NSApplication.shared.activate(ignoringOtherApps: true)
        }
    }

    var body: some Scene {
        WindowGroup("轻水印 · LiteMark") {
            ContentView(state: state)
                .frame(minWidth: 960, minHeight: 640)
        }
        .defaultSize(width: 1180, height: 760)
        .commands {
            CommandGroup(replacing: .newItem) {
                Button("打开图片…") { state.openFilePanel() }
                    .keyboardShortcut("o", modifiers: .command)
                Button("粘贴剪贴板图片") { state.pasteFromClipboard() }
                    .keyboardShortcut("v", modifiers: .command)
                Button("加载演示证件照") { state.loadDemoCard() }
                    .keyboardShortcut("d", modifiers: [.command, .shift])
                Divider()
                Button("导出纯净图片…") { state.exportToFile() }
                    .keyboardShortcut("s", modifiers: .command)
                    .disabled(!state.hasImage)
                Button("复制无 EXIF 成图") { state.copyExportToClipboard() }
                    .keyboardShortcut("c", modifiers: [.command, .shift])
                    .disabled(!state.hasImage)
            }
            CommandGroup(replacing: .undoRedo) {
                Button("撤销脱敏笔触") { state.undo() }
                    .keyboardShortcut("z", modifiers: .command)
                    .disabled(!state.canUndo)
                Button("重做脱敏笔触") { state.redo() }
                    .keyboardShortcut("z", modifiers: [.command, .shift])
                    .disabled(!state.canRedo)
                Divider()
                Button("清空画布") { state.clearCanvas() }
                    .keyboardShortcut("k", modifiers: .command)
                    .disabled(!state.hasImage)
                Button("返回首页") { state.navigateHome() }
                    .keyboardShortcut("[", modifiers: .command)
                    .disabled(!state.isInEditor)
            }
        }
    }
}
