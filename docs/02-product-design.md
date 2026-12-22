# 「轻水印 (LiteMark)」产品与架构设计文档

**版本**：v1.0  
**包名**：`com.litemark.app`  
**平台**：Android 8.0+ (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`)  
**技术栈**：Kotlin 2.0.21 + Jetpack Compose + Material 3 + DataStore + ExifInterface

---

## 一、 产品定位与隐私铁律

「轻水印」是一款**绝对离线、零广告、专为证件与敏感照片外发设计的一体化防盗水印与隐私脱敏工具**。

### 三条不可妥协的隐私铁律
1. **系统级零网络权限**：`AndroidManifest.xml` 严禁声明 `INTERNET` 与 `ACCESS_NETWORK_STATE`；不集成任何广告、统计、崩溃上报或网络 SDK。用户可通过系统应用信息或本 App 内置「隐私自检」实时核验。
2. **零额外敏感权限**：不声明 `CAMERA` 权限（调用系统相机 Intent + `FileProvider`）；API 29+ 通过 Scoped Storage (`MediaStore`) 零权限写入相册；仅在 API ≤ 28 时声明 `WRITE_EXTERNAL_STORAGE (maxSdkVersion="28")`。
3. **绝不留存证件原图**：DataStore 仅持久化用户自定义水印文案模板与样式参数，绝不保存照片或 URI；提供「一键清空画布并销毁临时缓存」按钮，且 `onDestroy` 自动清理 `cacheDir/camera` 与 `cacheDir/shared`。

---

## 二、 信息架构与核心流程

```text
首页工作台 (HomeScreen)
  ├── 顶部栏：「轻水印」品牌名 + 「纯离线 · 0 网络权限」绿色可点击徽章 ──> 隐私自检抽屉 (PrivacyAuditSheet)
  ├── Hero 隐私说明卡 + 双主按钮（从相册选图 / 现场拍摄证件）+ 快捷按钮（加载演示证件照体验）
  ├── 常用场景模板区（租房 / 入职 / 银行 / 政务 / 快递 / 手机卡等）──> 点击带入预设
  └── 底部 3 项信任背书（零网络权限 · 不存原图 · 自动清 EXIF）

沉浸式编辑台 (EditorScreen)
  ├── 顶部栏：返回 | EXIF 隐私状态徽章（发现 N 项琥珀高亮） | 撤销/重做 | 「导出」主按钮
  ├── 中央画布 (ImageEditorCanvas)
  │     ├── 底层：脱敏后 Bitmap（支持马赛克/模糊/纯黑实时合成）
  │     ├── 表层：实时 Canvas 调用 WatermarkRenderer（60fps 零延迟预览，与导出 100% 一致）
  │     └── 手势：「脱敏」页签单指涂抹；「水印/隐私」页签双指缩放 + 双击复原
  └── 底部 3 页签控制面板
        ├── [水印] 文案输入 + 今日日期开关 + 模板 Chips（含 + 自定义弹窗）+ 3 种排版 + 7 色色板 + 反色描边开关 + 字号/透明度/角度/间距滑块
        ├── [脱敏] 马赛克 / 模糊 / 纯黑遮挡 + 笔刷粗细滑块 + 撤销/重做/清空涂抹
        └── [隐私] EXIF 隐私项清单 + 自动剥离 EXIF 开关（默认开）+ JPEG/PNG 格式与画质 + 权限自检

导出完成弹窗 (ExportSuccessDialog)
  ├── 保存路径与文件大小
  ├── 「已自动剥离 X 项 EXIF 隐私信息」绿色勋章
  └── 立即分享 / 继续编辑 / 清空画布并销毁缓存
```

---

## 三、 核心算法与引擎设计

### 1. 防涂抹水印引擎 (`WatermarkRenderer`)
- 预览与导出共用同一绘制入口 `drawWatermarkOnCanvas(canvas, width, height, config, currentDateText)`，保证**所见即所得**。
- 所有尺寸按基准系数 `scale = min(width, height) / 1080f` 等比缩放，确保不同分辨率照片观感一致。
- **反色防融底描边 (`enableContrastOutline`)**：在主文案下方先绘制半透明反色描边（浅色字配深色描边，深色字配浅色描边），避免白纸黑字与纯黑背景导致水印隐身。
- **三种防盗排版**：
  - `TILED_DIAGONAL`（全图斜向错位平铺）：以对角线长度确定网格边界并做奇偶行错位（砖墙排布），确保任意局部裁切均留有水印痕迹。
  - `CENTER_STAMP`（居中印章）：居中绘制双线圆角边框与斜向大字印章，庄重醒目。
  - `ANTI_CROP_GRID`（五点防裁切矩阵）：在中心及四角关键区域分布水印，防止只裁边角或只取中心。

### 2. 局部脱敏引擎 (`RedactionRenderer`)
- **先脱敏再水印**：导出合成时先在底层 Bitmap 永久破坏涂抹区像素，再叠加水印层。
- **三种模式**（API 26–35 与 Robolectric 全兼容）：
  - `SOLID_BLACK`：圆头抗锯齿深墨黑画笔 (`#111827`)。
  - `MOSAIC`：降采样后最近邻放大生成真实马赛克底图，经 `BitmapShader` 仅在涂抹路径内绘制。
  - `BLUR`：降采样至 1/4 → 两遍可分离滑动窗口盒式模糊（O(W×H) 线性复杂度）→ 双线性放大，经 `BitmapShader` 仅在涂抹路径内绘制。
- 单点轻触也绘制等径圆点，避免点击无响应。

### 3. 坐标映射 (`CoordinateMapper`)
- 在 `ContentScale.Fit` 下计算图片于 Viewport 内的精确绘制矩形 `ImageViewportRect(left, top, width, height)`。
- 笔触以归一化坐标 `[0f, 1f]` 存储，确保旋转屏幕、缩放预览及导出高分辨率原图时位置绝对精准。
- 起点落在图片外留白区时直接过滤，拖动时对坐标钳制在 `[0f, 1f]`。

### 4. EXIF 隐私扫描与方向校正 (`ExifPrivacyManager`)
- 大图防 OOM：`calculateInSampleSize` 将解码长边控制在 `2400px` 以内。
- 导入时解析：GPS 经纬度、相机品牌、相机型号、拍摄时间、编辑软件、作者/版权、唯一图像 ID 及 `TAG_ORIENTATION` 旋转角（0/90/180/270）。
- **关键顺序**：在剥离 EXIF 之前先执行 `rotateBitmapIfNeeded`，将像素旋转扶正，避免竖拍证件照剥离方向标签后导出横倒。
- 重新编码为干净的 JPEG/PNG 流输出，二次扫描可确认敏感字段归零。

---

## 四、 视觉设计规范

- **设计语言**：Material 3，克制、素净、高信任感的“东方素纸 × 青瓷印章”调性。
- **色彩体系**：
  - 主色（青瓷绿）：`#0F766E` / 浅薄荷容器 `#CCFBF1`
  - 背景（素纸白）：`#F8FAFC` / 卡片纯白 `#FFFFFF` / 深色底 `#0B1220`
  - 隐私安全绿：`#059669`
  - 隐私风险琥珀：`#D97706`
  - 正文深墨：`#0F172A` / 辅助灰 `#475569`

---

## 五、 工程目录结构

```text
LiteMark/
├── docs/
│   ├── 01-market-research.md
│   ├── 02-product-design.md
│   ├── 03-test-report.md
│   └── samples/                    # Robolectric 实测渲染样张
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml     # 零网络权限声明
    │   ├── java/com/litemark/app/
    │   │   ├── MainActivity.kt
    │   │   ├── model/WatermarkModels.kt
    │   │   ├── domain/
    │   │   │   ├── CoordinateMapper.kt
    │   │   │   ├── WatermarkRenderer.kt
    │   │   │   ├── RedactionRenderer.kt
    │   │   │   ├── ExifPrivacyManager.kt
    │   │   │   ├── DemoCardGenerator.kt
    │   │   │   └── PrivacyAudit.kt
    │   │   ├── data/
    │   │   │   ├── TemplateRepository.kt
    │   │   │   └── ImageExporter.kt
    │   │   └── ui/
    │   │       ├── theme/Theme.kt
    │   │       ├── EditorViewModel.kt
    │   │       ├── HomeScreen.kt
    │   │       ├── EditorScreen.kt
    │   │       ├── PrivacyAuditSheet.kt
    │   │       └── TemplateDialogs.kt
    │   └── res/
    └── test/java/com/litemark/app/ # 单元测试与 Robolectric 测试
```
