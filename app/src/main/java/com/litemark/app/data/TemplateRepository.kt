package com.litemark.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.litemark.app.model.WatermarkConfig
import com.litemark.app.model.WatermarkLayout
import com.litemark.app.model.WatermarkPresetColors
import com.litemark.app.model.WatermarkTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.liteMarkDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "litemark_preferences"
)

/**
 * 仅持久化水印文案模板与样式偏好，严格不存储任何用户照片或 URI。
 */
class TemplateRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.liteMarkDataStore)

    companion object {
        private val KEY_CUSTOM_TEMPLATES = stringPreferencesKey("custom_templates_json")
        private val KEY_LAST_TEXT = stringPreferencesKey("last_text")
        private val KEY_LAST_LAYOUT = stringPreferencesKey("last_layout")
        private val KEY_LAST_FONT_SIZE = floatPreferencesKey("last_font_size")
        private val KEY_LAST_OPACITY = floatPreferencesKey("last_opacity")
        private val KEY_LAST_ROTATION = floatPreferencesKey("last_rotation")
        private val KEY_LAST_SPACING = floatPreferencesKey("last_spacing")
        private val KEY_LAST_COLOR = intPreferencesKey("last_color")
        private val KEY_LAST_INCLUDE_DATE = booleanPreferencesKey("last_include_date")
        private val KEY_LAST_OUTLINE = booleanPreferencesKey("last_outline")

        val builtInTemplates: List<WatermarkTemplate> = listOf(
            WatermarkTemplate(
                id = "builtin_rent",
                title = "租房签约",
                text = "仅供租房签约实名使用\n再次复印或他用无效",
                layout = WatermarkLayout.TILED_DIAGONAL,
                colorArgb = WatermarkPresetColors.AlertRed.argb
            ),
            WatermarkTemplate(
                id = "builtin_job",
                title = "入职办理",
                text = "仅供公司入职登记使用\n再次复印或他用无效",
                layout = WatermarkLayout.TILED_DIAGONAL,
                colorArgb = WatermarkPresetColors.Celadon.argb
            ),
            WatermarkTemplate(
                id = "builtin_bank",
                title = "银行开户",
                text = "仅供银行开户核验使用\n再次复印或他用无效",
                layout = WatermarkLayout.CENTER_STAMP,
                colorArgb = WatermarkPresetColors.AlertRed.argb
            ),
            WatermarkTemplate(
                id = "builtin_gov",
                title = "政务办事",
                text = "仅供政务窗口业务办理\n仅限本次使用，他用无效",
                layout = WatermarkLayout.TILED_DIAGONAL,
                colorArgb = WatermarkPresetColors.DeepSlate.argb
            ),
            WatermarkTemplate(
                id = "builtin_express",
                title = "快递实名",
                text = "仅供快递寄递实名核验\n留存或他用无效",
                layout = WatermarkLayout.ANTI_CROP_GRID,
                colorArgb = WatermarkPresetColors.Amber.argb
            ),
            WatermarkTemplate(
                id = "builtin_sim",
                title = "手机开卡",
                text = "仅供运营商开卡实名用\n再次复印或他用无效",
                layout = WatermarkLayout.TILED_DIAGONAL,
                colorArgb = WatermarkPresetColors.Celadon.argb
            ),
            WatermarkTemplate(
                id = "builtin_resume",
                title = "求职简历",
                text = "仅供招聘审核使用\n严禁转发与他用",
                layout = WatermarkLayout.ANTI_CROP_GRID,
                colorArgb = WatermarkPresetColors.CoolGray.argb
            ),
            WatermarkTemplate(
                id = "builtin_house",
                title = "房产交易",
                text = "仅供本次房产交易核验\n再次复印或他用无效",
                layout = WatermarkLayout.TILED_DIAGONAL,
                colorArgb = WatermarkPresetColors.AlertRed.argb
            ),
            WatermarkTemplate(
                id = "builtin_social",
                title = "社保医保",
                text = "仅供社保医保业务办理\n再次复印或他用无效",
                layout = WatermarkLayout.CENTER_STAMP,
                colorArgb = WatermarkPresetColors.Celadon.argb
            ),
            WatermarkTemplate(
                id = "builtin_hotel",
                title = "酒店入住",
                text = "仅供本次酒店入住登记\n复印或他用无效",
                layout = WatermarkLayout.ANTI_CROP_GRID,
                colorArgb = WatermarkPresetColors.DeepSlate.argb
            ),
            WatermarkTemplate(
                id = "builtin_license",
                title = "营业执照",
                text = "仅供合作方资质核验用\n仅限本次使用，他用无效",
                layout = WatermarkLayout.TILED_DIAGONAL,
                colorArgb = WatermarkPresetColors.AlertRed.argb
            ),
            WatermarkTemplate(
                id = "builtin_general",
                title = "通用防盗",
                text = "仅供本次实名认证使用\n严禁截屏翻拍他用",
                layout = WatermarkLayout.TILED_DIAGONAL,
                colorArgb = WatermarkPresetColors.InkBlack.argb
            )
        )
    }

    val customTemplatesFlow: Flow<List<WatermarkTemplate>> = dataStore.data.map { prefs ->
        decodeTemplates(prefs[KEY_CUSTOM_TEMPLATES].orEmpty())
    }

    val allTemplatesFlow: Flow<List<WatermarkTemplate>> = customTemplatesFlow.map { custom ->
        custom + builtInTemplates
    }

    suspend fun loadLastConfig(): WatermarkConfig {
        val prefs = dataStore.data.first()
        val layoutName = prefs[KEY_LAST_LAYOUT]
        val layout = WatermarkLayout.entries.firstOrNull { it.name == layoutName }
            ?: WatermarkLayout.TILED_DIAGONAL
        return WatermarkConfig(
            text = prefs[KEY_LAST_TEXT] ?: "仅供租房签约实名使用\n再次复印或他用无效",
            layout = layout,
            fontSizeSp = prefs[KEY_LAST_FONT_SIZE] ?: 38f,
            opacity = prefs[KEY_LAST_OPACITY] ?: 0.42f,
            rotationDegrees = prefs[KEY_LAST_ROTATION] ?: -28f,
            spacingFactor = prefs[KEY_LAST_SPACING] ?: 1.4f,
            colorArgb = prefs[KEY_LAST_COLOR] ?: WatermarkPresetColors.AlertRed.argb,
            includeDate = prefs[KEY_LAST_INCLUDE_DATE] ?: true,
            enableContrastOutline = prefs[KEY_LAST_OUTLINE] ?: true
        )
    }

    suspend fun saveLastConfig(config: WatermarkConfig) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_TEXT] = config.text
            prefs[KEY_LAST_LAYOUT] = config.layout.name
            prefs[KEY_LAST_FONT_SIZE] = config.fontSizeSp
            prefs[KEY_LAST_OPACITY] = config.opacity
            prefs[KEY_LAST_ROTATION] = config.rotationDegrees
            prefs[KEY_LAST_SPACING] = config.spacingFactor
            prefs[KEY_LAST_COLOR] = config.colorArgb
            prefs[KEY_LAST_INCLUDE_DATE] = config.includeDate
            prefs[KEY_LAST_OUTLINE] = config.enableContrastOutline
        }
    }

    suspend fun addCustomTemplate(template: WatermarkTemplate) {
        val sanitized = template.copy(isCustom = true)
        dataStore.edit { prefs ->
            val current = decodeTemplates(prefs[KEY_CUSTOM_TEMPLATES].orEmpty()).toMutableList()
            current.add(0, sanitized)
            prefs[KEY_CUSTOM_TEMPLATES] = encodeTemplates(current)
        }
    }

    suspend fun deleteCustomTemplate(id: String) {
        dataStore.edit { prefs ->
            val updated = decodeTemplates(prefs[KEY_CUSTOM_TEMPLATES].orEmpty())
                .filterNot { it.id == id }
            prefs[KEY_CUSTOM_TEMPLATES] = encodeTemplates(updated)
        }
    }

    internal fun encodeTemplates(templates: List<WatermarkTemplate>): String {
        val array = JSONArray()
        templates.forEach { tpl ->
            val obj = JSONObject().apply {
                put("id", tpl.id)
                put("title", tpl.title)
                put("text", tpl.text)
                put("layout", tpl.layout.name)
                put("colorArgb", tpl.colorArgb)
            }
            array.put(obj)
        }
        return array.toString()
    }

    internal fun decodeTemplates(raw: String): List<WatermarkTemplate> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val title = obj.optString("title")
                    val text = obj.optString("text")
                    if (id.isBlank() || title.isBlank() || text.isBlank()) continue
                    val layoutName = obj.optString("layout")
                    val layout = WatermarkLayout.entries.firstOrNull { it.name == layoutName }
                        ?: WatermarkLayout.TILED_DIAGONAL
                    val colorArgb = obj.optInt("colorArgb", WatermarkPresetColors.AlertRed.argb)
                    add(
                        WatermarkTemplate(
                            id = id,
                            title = title,
                            text = text,
                            layout = layout,
                            colorArgb = colorArgb,
                            isCustom = true
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
