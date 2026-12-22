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

## 六、 当前边界与后续建议
- **真机实测**：本机当前无连接的物理安卓设备，UI 与渲染已在 Robolectric Native Skia + Compile/Lint 层完成全面验证，建议在真机上重点抽检相册选择器、系统相机回调与双指缩放手感。
- **Release 签名与 ProGuard**：当前产出为可直接安装的 Debug APK；上架 Google Play / 酷安前需配置正式 Keystore 签名并开启 `isMinifyEnabled = true`。
