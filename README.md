<div align="center">

# 🛡️ 轻水印 · LiteMark

**发身份证、营业执照、敏感照片前，别再把原图上传给在线水印网站了。**

**100% 纯离线 · 零网络权限 · 零广告 · 1.4 MB 极轻体积**  
原生双端（**Android Jetpack Compose** + **macOS SwiftUI Apple Silicon**）证件防盗水印、局部打码脱敏与 EXIF 隐私清洗工具。

<sub>*100% offline ID card watermark, mosaic redaction, and EXIF metadata stripper for **Android** & **macOS (`arm64`)**. Verifiably zero `INTERNET` permission, zero ads, 1.4 MB native apps.*</sub>

<p>
  <a href="https://github.com/xutu89/LiteMark/releases/latest"><img src="https://img.shields.io/badge/Android-1.4%20MB%20APK-0F766E?style=flat-square&logo=android&logoColor=white" alt="Android APK"></a>
  <a href="https://github.com/xutu89/LiteMark/releases/latest"><img src="https://img.shields.io/badge/macOS-1.4%20MB%20DMG%20(arm64)-0F766E?style=flat-square&logo=apple&logoColor=white" alt="macOS DMG"></a>
  <img src="https://img.shields.io/badge/Network%20Permission-ZERO-059669?style=flat-square" alt="Zero Network">
  <img src="https://img.shields.io/badge/Ads%20%26%20Tracking-NONE-059669?style=flat-square" alt="No Ads">
  <img src="https://img.shields.io/badge/Android%20Tests-21%2F21%20PASS-2563EB?style=flat-square" alt="Android Tests">
  <img src="https://img.shields.io/badge/macOS%20Tests-27%2F27%20PASS-2563EB?style=flat-square" alt="macOS Tests">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-slate?style=flat-square" alt="MIT License"></a>
</p>

<p>
  <a href="https://github.com/xutu89/LiteMark/releases/latest"><strong>⬇️ 下载 v1.0.0 正式版</strong></a> ·
  <a href="#-效果与真机截图">界面预览</a> ·
  <a href="#-硬核隐私自证系统层可验证">零网络权限自证</a> ·
  <a href="#-english-summary">English</a>
</p>

</div>

---

## ✨ 为什么做「轻水印」？

租房签约、入职办理、银行开户、政务办事、快递实名时，我们总需要把身份证或执照照片发给别人。但市面上常见方案几乎都在踩雷：

- **在线水印网站 / 小程序**：要给证件防盗，结果先把原图上传给了未知服务器……
- **免费修图 / 水印 App**：动辄 150 MB+，开屏摇一摇广告不断，还要强迫登录、开会员。
- **角落随便打几个字**：对方一裁剪或涂抹就能还原原图；更糟的是**原图 EXIF 里还藏着你家的 GPS 拍摄定位、手机型号和拍摄时间**。

**「轻水印 (LiteMark)」只解决这一件事，并把它做到极致：**

| 对比维度 | 通用修图 App | 在线/小程序水印 | 普通免费水印 App | **轻水印 LiteMark** |
| :--- | :---: | :---: | :---: | :---: |
| **网络权限** | 必须联网 | 必须上传云端 | 含 `INTERNET` 与广告 SDK | **✅ 0 网络权限（物理断网）** |
| **广告 / 登录** | 重广告 + 登录 | 弹窗 + 引导关注 | 摇一摇广告 / VIP 套娃 | **✅ 0 广告 · 0 登录 · 0 追踪** |
| **安装包体积** | 150–400 MB | — | 30–120 MB | **✅ 仅 1.4 MB（Android / macOS）** |
| **防裁切水印算法** | 手动复制旋转 | 简单平铺 | 模板粗糙 | **✅ 3 种防裁切排版 + 防融底反色描边** |
| **局部打码脱敏** | 入口深 | 无 | 大多无 | **✅ 一体式马赛克 / 柔焦模糊 / 纯黑遮挡** |
| **EXIF 隐私清洗** | 无可视化报告 | 无 | 无 | **✅ 导入即扫 GPS/机型/时间，导出彻底剥离** |
| **原图留存** | 本地草稿箱 | 服务器缓存风险 | 未知 | **✅ 绝不存原图，退出即清缓存** |

---

## 📸 效果与真机截图

### 防盗水印 + 逐块均值马赛克 + 柔焦模糊成图效果

> 双端采用同源渲染算法，预览与导出成图 100% 所见即所得。下图演示证件照由代码纯本地生成，非真实证件。

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/samples/sample_tiled_diagonal.png" alt="全图斜向错位平铺 + 马赛克 + 模糊" width="100%">
      <br><sub><b>全图斜向错位平铺</b> + 号码区逐块均值马赛克 + 头像柔焦模糊</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/samples/sample_center_stamp.png" alt="居中双线防盗印章" width="100%">
      <br><sub><b>居中双线印章框</b>（任意分辨率等比缩放 + 反色描边）</sub>
    </td>
  </tr>
</table>

### Android 真机实测（OnePlus 8T · Android 14 · 711ms 冷启动）

<table>
  <tr>
    <td align="center" width="20%"><img src="docs/device-tests/01_home.png" alt="首页" width="100%"><br><sub>清爽首页 · 3×3 场景预设</sub></td>
    <td align="center" width="20%"><img src="docs/device-tests/02_privacy_audit.png" alt="实时权限自检" width="100%"><br><sub>实时读取系统权限自检</sub></td>
    <td align="center" width="20%"><img src="docs/device-tests/03_editor_watermark.png" alt="水印编辑" width="100%"><br><sub>60fps 实时水印预览</sub></td>
    <td align="center" width="20%"><img src="docs/device-tests/05_editor_redact.png" alt="马赛克脱敏" width="100%"><br><sub>手指直涂马赛克/模糊</sub></td>
    <td align="center" width="20%"><img src="docs/device-tests/07_export_dialog.png" alt="导出剥离报告" width="100%"><br><sub>自动剥离 EXIF 报告</sub></td>
  </tr>
</table>

---

## 🔥 核心功能

- **🛡️ 3 种防裁切防盗水印排版**：
  - `全图斜向错位平铺`：砖墙式对角线覆盖，任意裁切都无法绕开水印；
  - `居中双线防盗印章`：庄重双线圆角印章框，适合银行开户、合同复印件；
  - `五点防裁切矩阵`：中心 + 四角关键点锚定，防局部裁边盗用。
- **🎨 防融底反色描边 + 高频中文预设**：内置租房、入职、银行、政务、快递、开卡、求职、房产、社保、酒店、营业执照、通用 12 套预设，支持自定义模板保存、自动附带今日日期、7 色色板、字号/透明度/角度/间距实时调节。
- **🖌️ 一体式局部脱敏（先摧毁底层像素，再盖水印）**：
  - **逐块均值（Box-Averaged）马赛克**：解决普通双线性降采样漏掉身份证号细笔画的问题，遮挡均匀彻底；
  - **两遍滑动窗口柔焦模糊** & **纯黑遮挡画笔**；
  - 支持单点轻触遮挡、完整撤销/重做栈（`Undo / Redo`）与一键清空。
- **🧹 EXIF 隐私扫描、方向扶正与彻底剥离**：
  - 导入即扫 GPS 经纬度、设备品牌、型号、拍摄时间、软件、作者、唯一 ID；
  - **先按 EXIF 旋转角扶正像素**，避免竖拍证件照剥离方向标签后导出横倒；
  - 重编码输出纯净 JPEG / PNG，实测导出文件 `has_exif_header=False`、`has_gps_bytes=False`。
- **⚡ macOS 原生桌面效率加持（纯 SwiftUI，无 Electron）**：
  - 直接**拖拽图片入窗**、**`⌘O`** 打开、**`⌘V`** 粘贴剪贴板截图；
  - **`⇧⌘C`** 一键复制**无 EXIF 成图**到剪贴板，直接 `⌘V` 发微信/飞书/邮件；
  - **`⌘S`** 导出纯净文件、**`⌘Z` / `⇧⌘Z`** 撤销重做、**`⌘[`** 返回首页、**`⌘K`** 清空画布。
- **🧪 零门槛内置演示证件照**：首次打开不想找图？点击「演示证件照」即可体验完整打码 + 水印 + EXIF 剥离流程（纯代码生成，不含任何真实信息）。

---

## 🔒 硬核隐私自证（系统层可验证）

不靠口头承诺，直接看二进制审计输出：

### Android（`aapt2 dump permissions LiteMark-v1.0.0-release.apk`）

```text
package: com.litemark.app
uses-permission: name='android.permission.WRITE_EXTERNAL_STORAGE' maxSdkVersion='28'
permission: com.litemark.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
uses-permission: name='com.litemark.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
```

- ✅ **零 `INTERNET` 权限**：Android 系统层物理断网，绝无任何后台上传可能
- ✅ **零 `CAMERA` 权限**：通过系统相机 Intent + `FileProvider` 安全拍摄
- ✅ **Android 10+ 零存储权限**：使用 Scoped Storage (`MediaStore`) 直接写入相册 `Pictures/LiteMark/`

### macOS（`otool -L 轻水印.app/Contents/MacOS/LiteMark`）

仅链接苹果系统原生 UI 与图形框架（`AppKit`、`SwiftUI`、`CoreGraphics`、`CoreText`、`ImageIO`、`Foundation`、`Combine`、`UniformTypeIdentifiers`），**零 `CFNetwork`、零 `Network.framework`、零 `WebKit`、零第三方库**，原生 `Mach-O 64-bit executable arm64`。

---

## ⬇️ 下载安装

前往 **[GitHub Releases v1.0.0](https://github.com/xutu89/LiteMark/releases/latest)** 直接下载：

| 平台 | 文件 | 体积 | 说明 |
| :--- | :--- | ---: | :--- |
| **Android 8.0+** | `LiteMark-v1.0.0-release.apk` | **1.4 MB** | R8 混淆压缩正式签名包，下载直接安装 |
| **Google Play** | `LiteMark-v1.0.0-release.aab` | **3.3 MB** | Play Console 上架 Bundle |
| **macOS 14+ (Apple Silicon)** | `LiteMark-v1.0.0-macOS-arm64.dmg` | **1.4 MB** | 拖入 `Applications` 即可使用（首次打开如遇未公证提示，右键 → 打开即可） |

---

## 🛠️ 从源码构建与测试

### Android（Kotlin 2.0 + Jetpack Compose + Material 3）

```bash
# 运行全部 21 项单元测试与 Robolectric Native Skia 渲染测试 + Lint + Debug 构建
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug

# 构建正式 Release 包（需本地配置 keystore.properties，详见 app/build.gradle.kts）
./gradlew --no-daemon assembleRelease bundleRelease
```

### macOS（Swift 6 + SwiftUI + CoreGraphics + ImageIO）

```bash
# 一键运行 27 项原生核心测试 + 生成 .icns 图标 + 编译 arm64 正式 .app + 制作 .dmg
./macOS/scripts/build_release.sh
```

---

## 📚 工程文档

- [市场调研报告 (`docs/01-market-research.md`)](docs/01-market-research.md)
- [产品与架构设计 (`docs/02-product-design.md`)](docs/02-product-design.md)
- [双端测试、真机实测与权限审计报告 (`docs/03-test-report.md`)](docs/03-test-report.md)

---

## 🌍 English Summary

**LiteMark (轻水印)** is a tiny (**1.4 MB**), ad-free, **100% offline** native **Android (Kotlin + Jetpack Compose)** and **macOS (SwiftUI, Apple Silicon `arm64`)** utility for protecting ID cards and sensitive photos before sharing:

- **Verifiably Zero Network Permissions** — No `INTERNET` / `ACCESS_NETWORK_STATE` / `CAMERA` on Android (`aapt2` verified), no networking frameworks on macOS (`otool -L` verified).
- **Anti-Crop Watermark Engine** — Diagonal staggered tile, double-border center stamp, and 5-point anti-crop grid with contrast outline.
- **On-Device Redaction** — Box-averaged mosaic (doesn't skip thin digits), two-pass sliding-window blur, and solid blackout with full undo/redo.
- **EXIF Privacy Stripping** — Detects GPS, device make/model, timestamps, and software; auto-rotates pixels upright before re-encoding a completely clean JPEG/PNG.
- **Never Stores Originals** — Only saves watermark text templates locally.

---

## ❓ FAQ

- **Does LiteMark require internet permission? / 需要联网权限吗？**
  No. The Android APK declares zero `INTERNET` / `ACCESS_NETWORK_STATE` / `CAMERA` permissions (`aapt2` verified), and the macOS binary links zero networking frameworks (`otool -L` verified).
- **Will it strip GPS location and camera metadata? / 会彻底清除 GPS 和拍摄信息吗？**
  Yes. It scans GPS, make/model, timestamps, and software on import, auto-rotates pixels according to EXIF orientation first, and re-encodes a clean JPEG/PNG with `has_exif_header=False` and `has_gps_bytes=False`.
- **Does it keep copies of my ID card photos? / 会保留原图吗？**
  No. Originals are never stored; only your custom watermark text templates are saved locally.
- **Can I redact sensitive numbers before watermarking? / 支持先打码再加水印吗？**
  Yes. It applies box-averaged mosaic, two-pass sliding-window blur, or solid blackout directly to pixels before overlaying anti-crop watermarks, with full undo/redo support.

---

<div align="center">

**如果「轻水印」帮你在发证件前多了一份安心，请点一个免费的 ⭐ Star 支持一下！**  
觉得还有想要的功能（例如自定义印章 Logo、批量套打、Intel Mac 包），欢迎提 [Issue](https://github.com/xutu89/LiteMark/issues)。

</div>
