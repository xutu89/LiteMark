import Foundation

/// 仅持久化水印文案模板与样式偏好，严格不存储任何用户照片、路径或书签。
public final class TemplateRepository {
    private let defaults: UserDefaults
    private let customKey = "litemark_custom_templates_v1"
    private let configKey = "litemark_last_config_v1"

    public static let builtInTemplates: [WatermarkTemplate] = [
        WatermarkTemplate(id: "builtin_rent", title: "租房签约", text: "仅供租房签约实名使用\n再次复印或他用无效", layout: .tiledDiagonal, colorArgb: WatermarkColorOption.alertRed.argb),
        WatermarkTemplate(id: "builtin_job", title: "入职办理", text: "仅供公司入职登记使用\n再次复印或他用无效", layout: .tiledDiagonal, colorArgb: WatermarkColorOption.celadon.argb),
        WatermarkTemplate(id: "builtin_bank", title: "银行开户", text: "仅供银行开户核验使用\n再次复印或他用无效", layout: .centerStamp, colorArgb: WatermarkColorOption.alertRed.argb),
        WatermarkTemplate(id: "builtin_gov", title: "政务办事", text: "仅供政务窗口业务办理\n仅限本次使用，他用无效", layout: .tiledDiagonal, colorArgb: WatermarkColorOption.deepSlate.argb),
        WatermarkTemplate(id: "builtin_express", title: "快递实名", text: "仅供快递寄递实名核验\n留存或他用无效", layout: .antiCropGrid, colorArgb: WatermarkColorOption.amber.argb),
        WatermarkTemplate(id: "builtin_sim", title: "手机开卡", text: "仅供运营商开卡实名用\n再次复印或他用无效", layout: .tiledDiagonal, colorArgb: WatermarkColorOption.celadon.argb),
        WatermarkTemplate(id: "builtin_resume", title: "求职简历", text: "仅供招聘审核使用\n严禁转发与他用", layout: .antiCropGrid, colorArgb: WatermarkColorOption.coolGray.argb),
        WatermarkTemplate(id: "builtin_house", title: "房产交易", text: "仅供本次房产交易核验\n再次复印或他用无效", layout: .tiledDiagonal, colorArgb: WatermarkColorOption.alertRed.argb),
        WatermarkTemplate(id: "builtin_social", title: "社保医保", text: "仅供社保医保业务办理\n再次复印或他用无效", layout: .centerStamp, colorArgb: WatermarkColorOption.celadon.argb),
        WatermarkTemplate(id: "builtin_hotel", title: "酒店入住", text: "仅供本次酒店入住登记\n复印或他用无效", layout: .antiCropGrid, colorArgb: WatermarkColorOption.deepSlate.argb),
        WatermarkTemplate(id: "builtin_license", title: "营业执照", text: "仅供合作方资质核验用\n仅限本次使用，他用无效", layout: .tiledDiagonal, colorArgb: WatermarkColorOption.alertRed.argb),
        WatermarkTemplate(id: "builtin_general", title: "通用防盗", text: "仅供本次实名认证使用\n严禁截屏翻拍他用", layout: .tiledDiagonal, colorArgb: WatermarkColorOption.inkBlack.argb)
    ]

    public init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    public func loadCustomTemplates() -> [WatermarkTemplate] {
        guard let data = defaults.data(forKey: customKey),
              let decoded = try? JSONDecoder().decode([WatermarkTemplate].self, from: data) else {
            return []
        }
        return decoded
    }

    public func loadAllTemplates() -> [WatermarkTemplate] {
        loadCustomTemplates() + Self.builtInTemplates
    }

    public func addCustomTemplate(_ template: WatermarkTemplate) {
        var list = loadCustomTemplates()
        let sanitized = WatermarkTemplate(
            id: template.id,
            title: template.title,
            text: template.text,
            layout: template.layout,
            colorArgb: template.colorArgb,
            isCustom: true
        )
        list.insert(sanitized, at: 0)
        if let data = try? JSONEncoder().encode(list) {
            defaults.set(data, forKey: customKey)
        }
    }

    public func deleteCustomTemplate(id: String) {
        let updated = loadCustomTemplates().filter { $0.id != id }
        if let data = try? JSONEncoder().encode(updated) {
            defaults.set(data, forKey: customKey)
        }
    }

    public func loadLastConfig() -> WatermarkConfig {
        guard let data = defaults.data(forKey: configKey),
              let decoded = try? JSONDecoder().decode(WatermarkConfig.self, from: data) else {
            return WatermarkConfig()
        }
        return decoded
    }

    public func saveLastConfig(_ config: WatermarkConfig) {
        if let data = try? JSONEncoder().encode(config) {
            defaults.set(data, forKey: configKey)
        }
    }
}
