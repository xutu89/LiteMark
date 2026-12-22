package com.litemark.app.domain

import android.graphics.Bitmap
import com.litemark.app.model.NormalizedPoint
import com.litemark.app.model.RedactionMode
import com.litemark.app.model.RedactionStroke
import com.litemark.app.model.WatermarkConfig
import com.litemark.app.model.WatermarkLayout
import com.litemark.app.model.WatermarkPresetColors
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RenderPreviewArtifactsTest {

    @Test
    fun generateSampleRenders_forVisualInspection() {
        val demoCard = DemoCardGenerator.generateDemoIdCard()
        val strokes = listOf(
            // 马赛克遮挡示例身份证号中间位
            RedactionStroke(
                points = listOf(
                    NormalizedPoint(0.35f, 0.84f),
                    NormalizedPoint(0.62f, 0.84f)
                ),
                mode = RedactionMode.MOSAIC,
                brushSizeRatio = 0.085f
            ),
            // 柔焦模糊遮挡头像区域中心
            RedactionStroke(
                points = listOf(
                    NormalizedPoint(0.81f, 0.35f),
                    NormalizedPoint(0.81f, 0.45f)
                ),
                mode = RedactionMode.BLUR,
                brushSizeRatio = 0.14f
            )
        )

        val outDir = File("build/samples").apply { mkdirs() }
        val docsSamplesDir = File("../docs/samples").apply { mkdirs() }

        val configs = listOf(
            "sample_tiled_diagonal.png" to WatermarkConfig(
                text = "仅供租房签约实名使用\n再次复印或他用无效",
                layout = WatermarkLayout.TILED_DIAGONAL,
                colorArgb = WatermarkPresetColors.AlertRed.argb,
                opacity = 0.45f,
                fontSizeSp = 36f,
                rotationDegrees = -28f,
                spacingFactor = 1.35f,
                includeDate = true,
                enableContrastOutline = true
            ),
            "sample_center_stamp.png" to WatermarkConfig(
                text = "仅供银行开户核验使用\n再次复印或他用无效",
                layout = WatermarkLayout.CENTER_STAMP,
                colorArgb = WatermarkPresetColors.Celadon.argb,
                opacity = 0.65f,
                fontSizeSp = 38f,
                rotationDegrees = -18f,
                includeDate = true,
                enableContrastOutline = true
            ),
            "sample_anti_crop_grid.png" to WatermarkConfig(
                text = "仅供入职登记使用\n他用无效",
                layout = WatermarkLayout.ANTI_CROP_GRID,
                colorArgb = WatermarkPresetColors.DeepSlate.argb,
                opacity = 0.55f,
                fontSizeSp = 34f,
                rotationDegrees = -24f,
                includeDate = true,
                enableContrastOutline = true
            )
        )

        configs.forEach { (fileName, config) ->
            val rendered = RedactionRenderer.composeFinalBitmap(
                source = demoCard,
                strokes = strokes,
                watermarkConfig = config,
                currentDateText = "2026-12-24"
            )
            listOf(outDir, docsSamplesDir).forEach { dir ->
                val target = File(dir, fileName)
                FileOutputStream(target).use { out ->
                    assertTrue(rendered.compress(Bitmap.CompressFormat.PNG, 100, out))
                }
                assertTrue(target.exists() && target.length() > 10_000L)
            }
            rendered.recycle()
        }
    }
}
