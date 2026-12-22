package com.litemark.app.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.litemark.app.model.ExifFieldInfo
import com.litemark.app.model.ExifScanReport

object DemoCardGenerator {

    /**
     * 纯本地 Canvas 生成一张逼真且美观的「样例证件（演示专用）」Bitmap，方便零门槛体验全流程。
     */
    fun generateDemoIdCard(): Bitmap {
        val width = 1200
        val height = 760
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 柔和底纹背景
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#E6F4F1"),
                    Color.parseColor("#F8FAFC"),
                    Color.parseColor("#EEF2FF")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val cardRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(cardRect, 42f, 42f, bgPaint)

        // 防伪斜向细纹理
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D0F766E")
            strokeWidth = 2f
        }
        var sx = -height
        while (sx < width + height) {
            canvas.drawLine(sx.toFloat(), 0f, (sx + height).toFloat(), height.toFloat(), stripePaint)
            sx += 44
        }

        // 外框
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(RectF(6f, 6f, width - 6f, height - 6f), 40f, 40f, borderPaint)

        // 顶部演示标识条
        val badgeRect = RectF(72f, 54f, 360f, 108f)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCFBF1")
        }
        canvas.drawRoundRect(badgeRect, 14f, 14f, badgePaint)

        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("DEMO · 演示专用证件", 94f, 90f, badgeTextPaint)

        // 字段标签与示例值
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 31f
        }

        canvas.drawText("姓名", 76f, 198f, labelPaint)
        canvas.drawText("林示例", 178f, 198f, valuePaint)

        canvas.drawText("性别", 76f, 274f, labelPaint)
        canvas.drawText("女", 178f, 274f, bodyPaint)
        canvas.drawText("民族", 300f, 274f, labelPaint)
        canvas.drawText("汉", 402f, 274f, bodyPaint)

        canvas.drawText("出生", 76f, 350f, labelPaint)
        canvas.drawText("1996 年 08 月 18 日", 178f, 350f, bodyPaint)

        canvas.drawText("住址", 76f, 434f, labelPaint)
        canvas.drawText("某省某市示例区清风路 88 号", 178f, 434f, bodyPaint)
        canvas.drawText("虚构花园 3 栋 602 室", 178f, 484f, bodyPaint)

        // 底部身份证号区域（高亮底条方便用户测试打码）
        val idBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#120F766E")
        }
        canvas.drawRoundRect(RectF(68f, 594f, 1132f, 678f), 16f, 16f, idBgPaint)

        canvas.drawText("证件号码", 88f, 646f, labelPaint)
        val idNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 40f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("110101199608180000", 252f, 648f, idNumPaint)

        // 右侧头像框轮廓
        val avatarBox = RectF(828f, 132f, 1110f, 512f)
        val avatarBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
        }
        canvas.drawRoundRect(avatarBox, 20f, 20f, avatarBg)

        val personPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
        }
        // 头部
        canvas.drawCircle(969f, 266f, 62f, personPaint)
        // 肩部
        canvas.save()
        canvas.clipRect(avatarBox)
        canvas.drawCircle(969f, 498f, 134f, personPaint)
        canvas.restore()

        val avatarHint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("示例头像区域", 969f, 488f, avatarHint)

        // 虚构声明角标
        val disclaimerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 22f
        }
        canvas.drawText("本图由代码纯本地生成，仅用于轻水印功能体验，非真实证件", 76f, 724f, disclaimerPaint)

        return bitmap
    }

    fun generateDemoExifReport(): ExifScanReport {
        return ExifScanReport(
            fields = listOf(
                ExifFieldInfo("GPSLatitude", "GPS 拍摄定位", "31.2304, 121.4737（模拟）", true),
                ExifFieldInfo("Make", "设备品牌", "DemoPhone（模拟）", true),
                ExifFieldInfo("Model", "设备型号", "Pixel 9 Pro（模拟）", true),
                ExifFieldInfo("DateTimeOriginal", "拍摄时间", "2026:12:24 13:50:00（模拟）", true),
                ExifFieldInfo("Software", "处理软件", "System Camera 9.4（模拟）", true)
            ),
            orientationDegrees = 0,
            hasGps = true,
            isDemoSimulated = true
        )
    }
}
