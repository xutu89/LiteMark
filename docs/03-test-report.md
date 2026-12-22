# 「轻水印 (LiteMark)」测试与隐私权限审计报告

**测试日期**：2026-12-24  
**构建产物**：`app/build/outputs/apk/debug/app-debug.apk`（`16M`）  
**构建环境**：macOS (ARM64) · OpenJDK `17.0.21.1` · Gradle `8.11.1` · AGP `8.7.3` · Android SDK `35` (`build-tools 35.0.0`)

---

## 一、 构建与静态检查结果

执行命令：
```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug
```

| 检查项 | 结果 | 详情 |
| :--- | :--- | :--- |
| **Debug 编译与打包 (`assembleDebug`)** | ✅ PASS | `BUILD SUCCESSFUL in 50s`，输出 `app-debug.apk`（16M） |
| **单元测试与 Robolectric (`testDebugUnitTest`)** | ✅ PASS | **21/21 通过**（0 failures，0 skipped） |
| **Android Lint (`lintDebug`)** | ✅ PASS | **0 Error，0 Fatal**，20 Warning（主要为依赖版本/资源提示，无功能或安全错误） |

---

## 二、 自动化测试明细（JUnit XML 实测）

| 测试类 | 用例数 | 失败 | 跳过 | 耗时 | 覆盖重点 |
| :--- | ---: | ---: | ---: | ---: | :--- |
| `CoordinateMapperTest` | 7 | 0 | 0 | 0.002s | 横/竖/极端比例 `ContentScale.Fit` 矩形、留白外点击过滤、拖出边界钳制、归一化坐标映射 |
| `WatermarkRendererTest` | 4 | 0 | 0 | 0.207s | 3 种排版均真实产出可见像素（Robolectric Native Skia）、空文案安全、不同透明度像素差异、日期拼接 |
| `RedactionRendererTest` | 3 | 0 | 0 | 4.552s | 马赛克/柔焦模糊/纯黑遮挡均真实修改涂抹区且不影响远端角、单点圆点遮挡、空笔触副本 |
| `ExifPrivacyManagerTest` | 2 | 0 | 0 | 0.251s | 大图防 OOM 采样计算、写入 GPS/机型/时间/软件/90° 旋转角 → 扫出 ≥5 项 → 像素扶正旋转宽高互换 → 重编码后二次扫描敏感项为 **0** 且 `hasGps == false` |
| `PrivacyAuditTest` | 2 | 0 | 0 | 0.063s | 运行时 `PackageManager` 校验无 `INTERNET`/`ACCESS_NETWORK_STATE`/`CAMERA`；`clearTempCache` 精准销毁 `camera/` 与 `shared/` |
| `TemplateRepositoryTest` | 2 | 0 | 0 | 1.08s | 自定义模板增删持久化、上次水印配置完整读写往返（DataStore） |
| `RenderPreviewArtifactsTest` | 1 | 0 | 0 | 0.596s | 调用真实引擎生成 3 种排版完整渲染样张 PNG 至 `docs/samples/` |
| **合计** | **21** | **0** | **0** | — | **100% 通过** |

---

## 三、 APK 二进制级权限审计（`aapt2` 实测）

执行命令：
```bash
aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk
```

原始输出：
```text
package: com.litemark.app
uses-permission: name='android.permission.WRITE_EXTERNAL_STORAGE' maxSdkVersion='28'
permission: com.litemark.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
uses-permission: name='com.litemark.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
```

审计结论：
- ✅ **不含** `android.permission.INTERNET`（系统层物理断网，绝无后台上传可能）
- ✅ **不含** `android.permission.ACCESS_NETWORK_STATE`
- ✅ **不含** `android.permission.CAMERA`（通过系统相机 Intent + `FileProvider` 调用）
- ✅ **Android 10+ 零存储权限**（Scoped Storage `MediaStore` 写入 `Pictures/LiteMark/`；`WRITE_EXTERNAL_STORAGE` 仅限 API ≤ 28）

---

## 四、 视觉样张核验与缺陷修复记录

使用 Robolectric `@GraphicsMode(GraphicsMode.Mode.NATIVE)` 真实 Skia 渲染输出以下 3 张演示样张：
- `docs/samples/sample_tiled_diagonal.png`（全图斜向错位平铺 + 号码区马赛克 + 头像区柔焦模糊）
- `docs/samples/sample_center_stamp.png`（居中双线印章框）
- `docs/samples/sample_anti_crop_grid.png`（五点防裁切矩阵）

**首轮视觉 QA 发现并修复的 2 项真实问题**：
1. **马赛克漏细笔画问题**：初版 `createMosaicBitmap` 采用双线性降采样再最近邻放大，在细线条身份证号上会出现采样点漏掉笔画导致稀疏黑点/空白。已升级为**逐块整数均值（Box-Averaged）马赛克算法**（`blockDivisor = 56`, 最小块 `12px`），二次渲染复核后身份证号区域呈现均匀、清晰的真实马赛克方块。
2. **居中印章留白微调**：初版 `CENTER_STAMP` 双线外框偏紧凑，已将内边距由 `0.95/0.55` 调整至 `1.08/0.70`，文字与双线框呼吸感显著改善。

---

## 五、 安卓手机安装与体验方式

### 方式 1：数据线通过 `adb` 安装
```bash
/opt/homebrew/share/android-commandlinetools/platform-tools/adb install -r /Users/evan/Documents/xutu89/LiteMark/app/build/outputs/apk/debug/app-debug.apk
```

### 方式 2：直接发送到手机安装
将 `/Users/evan/Documents/xutu89/LiteMark/app/build/outputs/apk/debug/app-debug.apk` 通过文件传输发送到安卓手机，点击安装即可。首次启动推荐点击首页 **「加载演示证件照立即体验」** 快速走通水印、马赛克打码、EXIF 剥离与导出全流程，或点击右上角 **「纯离线 · 0 网络权限」** 查看实时权限自检面板。

---

## 六、 真机端到端实测结果（OnePlus 8T `KB2000`）

**测试设备**：OnePlus 8T (`KB2000`) · Android `14` (`API 34`) · `1080×2400` · `480 dpi`（无线 ADB `192.168.4.52:37183`）

| 实测项 | 结果 | 实测证据 |
| :--- | :--- | :--- |
| **真机安装与覆盖升级** | ✅ PASS | `Performing Streamed Install → Success` |
| **冷启动耗时** | ✅ PASS | 首次冷启动 `2421ms`；优化后复测冷启动 **`1407ms`** |
| **系统层零网络权限 (`dumpsys package`)** | ✅ PASS | 仅含 `com.litemark.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；`runtime permissions` 为空；**无 `INTERNET`、`ACCESS_NETWORK_STATE`、`CAMERA`** |
| **全流程 UI 交互走查** | ✅ PASS | 首页 → 隐私自检抽屉 → 演示证件照 → 平铺/居中印章切换 → 脱敏页签真实滑动打马赛克（撤销/重做即时联动）→ 隐私(5)页签 → 导出相册 → 一键清空缓存返回首页 |
| **真机 Scoped Storage 相册导出** | ✅ PASS | 成功写入 `/sdcard/Pictures/LiteMark/LiteMark_20261224_142747.jpg`（`1200×760`，`215698 bytes`），与编辑台预览 100% 一致 |
| **真机导出文件 EXIF 二进制核验** | ✅ PASS | `has_exif_header=False`、`has_gps_bytes=False` |
| **Logcat 稳定性检查** | ✅ PASS | `ZERO CRASHES OR ANRS` |

**真机截屏发现并已修复闭环的 3 项体验问题**：
1. **首页首屏排版与孤字折行**：原 10 个预设 Chip 导致第 4 行孤立且底部 3 张信任背书卡片略微超出首屏，演示按钮与 Hero 说明出现尾字孤行。已调整为对称 **3×3 预设网格**、精简文案并收紧垂直间距，复测 [01_home.png](device-tests/01_home.png) 首屏完整展示所有核心模块。
2. **隐私自检抽屉底部裁切**：补全 `navigationBarsPadding()` 与 `verticalScroll` 并收紧间距，复测 [02_privacy_audit.png](device-tests/02_privacy_audit.png) 底部「立即清空临时缓存目录」按钮完整露出。
3. **编辑台隐私页签格式行半裁**：底部面板高度由 `276dp` 调至 `312dp`，复测 [06_editor_privacy.png](device-tests/06_editor_privacy.png) 完整展示 5 项 EXIF 清单与 `JPEG / PNG` 格式切换行。

**留存真机证据文件**（`docs/device-tests/`）：
- `01_home.png`、`02_privacy_audit.png`、`03_editor_watermark.png`、`04_editor_stamp.png`、`05_editor_redact.png`、`06_editor_privacy.png`、`07_export_dialog.png`、`exported_from_device.jpg`

---

## 七、 正式签名包（Release APK + AAB）构建与真机回归

**构建命令**：`./gradlew --no-daemon testDebugUnitTest assembleRelease bundleRelease`（启用 `isMinifyEnabled = true`、`isShrinkResources = true` 与独立 PKCS12 正式签名）

| 产物 | 路径 | 体积 | 说明 |
| :--- | :--- | ---: | :--- |
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | `17 MB` | 调试包 |
| **Release APK** | **`release/LiteMark-v1.0.0-release.apk`** | **`1.4 MB`** | **正式签名包（瘦身 91.8%），可直接分发/国内市场上传** |
| **Release AAB** | **`release/LiteMark-v1.0.0-release.aab`** | **`3.3 MB`** | **Google Play 正式上架包** |

**`apksigner` 验签结果**：
- `Verifies`（APK Signature Scheme v2: `true`，`Number of signers: 1`）
- 证书 DN：`CN=LiteMark, OU=Mobile, O=LiteMark Indie, L=Shanghai, ST=Shanghai, C=CN`（RSA 2048-bit，有效期 10,000 天）
- 证书 SHA-256 指纹：`e8cf680e61e6cffabcc4009aa5f60a35e80f653b32af9fc325f3e21975ffacaa`

**`aapt2 dump permissions`（Release APK）**：
- 仅含 `WRITE_EXTERNAL_STORAGE (maxSdkVersion='28')` 与 `com.litemark.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
- **无 `INTERNET`、`ACCESS_NETWORK_STATE`、`CAMERA`**

**OnePlus 8T 正式包真机回归**：
- 卸载 Debug 后实装 `LiteMark-v1.0.0-release.apk` → `Success`
- 冷启动耗时：**`711 ms`**（较初版 Debug `2421 ms` 提速 **3.4 倍**）
- 演示证件照 → 脱敏页签滑动打马赛克 → 导出相册（`LiteMark_20261224_143725.jpg`, `213K`）全流程通畅
- Logcat 核验：**`ZERO CRASHES OR R8 ERRORS`**

**安全备份提示**：`signing/litemark-release.jks` 与 `keystore.properties` 已加入 `.gitignore`（绝不提交至 Git），后续版本升级必须使用同一套签名证书，请妥善离线备份。

---

## 八、 macOS 原生版（Apple Silicon `arm64`）构建、测试与审计

**开发环境**：macOS `27.3.1` (`arm64`) · Apple Swift `6.4.4` · SwiftUI + AppKit + CoreGraphics + CoreText + ImageIO（零 Electron / 零 WebView / 零第三方库）

| 产物 / 指标 | 结果 | 详情 |
| :--- | :--- | :--- |
| **原生应用包 (`轻水印.app`)** | ✅ PASS | `macOS/release/轻水印.app`，**`2.1 MB`**，`Mach-O 64-bit executable arm64` |
| **分发镜像 (`.dmg`)** | ✅ PASS | `macOS/release/LiteMark-v1.0.0-macOS-arm64.dmg`，**`1.2 MB`**（含 `Applications` 拖入安装快捷方式） |
| **原生核心测试 (`Tests/main.swift`)** | ✅ PASS | **27/27 通过**（0 failures）：覆盖坐标映射、3 排版渲染像素、逐块均值马赛克/柔焦模糊/纯黑遮挡、EXIF 写入 GPS/机型/时间/软件/90° 旋转 → 扫描 → 扶正 (`1200×760 → 760×1200`) → 剥离归零、模板持久化 |
| **签名校验 (`codesign --verify --deep --strict`)** | ✅ PASS | Ad-hoc 签名通过，零网络 Entitlement |
| **动态库审计 (`otool -L`)** | ✅ PASS | 仅链接苹果系统框架（`AppKit` / `SwiftUI` / `CoreGraphics` / `CoreText` / `ImageIO` / `Foundation` / `Combine` / `UniformTypeIdentifiers`），**无 `CFNetwork` / `Network` / `WebKit` / 第三方库** |
| **视觉样张核验** | ✅ PASS | 已核验 `docs/samples/mac_sample_tiled.png`、`docs/samples/mac_sample_stamp.png` 及 `AppIcon.icns`，与 Android 版保持像素级一致算法与视觉 |
| **本机启动实测** | ✅ PASS | `open macOS/release/轻水印.app` 成功拉起前台进程（PID `40498` 稳定运行，零崩溃） |

**macOS 专属桌面效率特性**：
- 支持 **拖拽图片入窗**、`⌘O` 打开本地图片、`⌘V` 直接粘贴剪贴板截图
- 支持 **`⇧⌘C` 一键复制无 EXIF 成图到剪贴板**（可直接粘贴发微信/飞书）与 `⌘S` 保存为 JPEG/PNG
- 支持 **`⌘Z` / `⇧⌘Z` 撤销/重做脱敏**、`⌘K` 一键清空画布
- 原生 SwiftUI 双栏工作室布局（左画布缩放+鼠标/触控板直涂脱敏，右 3 页签检查器）
