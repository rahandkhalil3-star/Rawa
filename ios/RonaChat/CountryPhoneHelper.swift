import Foundation
import UIKit

struct CountryDialOption: Identifiable, Hashable {
    let isoCode: String
    let nameKu: String
    let dialCode: String
    let flag: String

    var id: String { "\(isoCode)_\(dialCode)" }
}

enum CountryPhoneHelper {
    static let allCountries: [CountryDialOption] = [
        CountryDialOption(isoCode: "IQ", nameKu: "عێراق / کوردستان", dialCode: "+964", flag: "🇮🇶"),
        CountryDialOption(isoCode: "TR", nameKu: "تورکیا", dialCode: "+90", flag: "🇹🇷"),
        CountryDialOption(isoCode: "AE", nameKu: "ئیمارات", dialCode: "+971", flag: "🇦🇪"),
        CountryDialOption(isoCode: "DE", nameKu: "ئەڵمانیا", dialCode: "+49", flag: "🇩🇪"),
        CountryDialOption(isoCode: "GB", nameKu: "بەریتانیا", dialCode: "+44", flag: "🇬🇧"),
        CountryDialOption(isoCode: "US", nameKu: "ئەمریکا / کەنەدا", dialCode: "+1", flag: "🇺🇸"),
        CountryDialOption(isoCode: "SE", nameKu: "سوید", dialCode: "+46", flag: "🇸🇪"),
        CountryDialOption(isoCode: "NL", nameKu: "هۆڵەندا", dialCode: "+31", flag: "🇳🇱"),
        CountryDialOption(isoCode: "SA", nameKu: "سعودیە", dialCode: "+966", flag: "🇸🇦"),
        CountryDialOption(isoCode: "JO", nameKu: "ئوردن", dialCode: "+962", flag: "🇯🇴"),
        CountryDialOption(isoCode: "IR", nameKu: "ئێران", dialCode: "+98", flag: "🇮🇷"),
        CountryDialOption(isoCode: "SY", nameKu: "سوریا", dialCode: "+963", flag: "🇸🇾"),
        CountryDialOption(isoCode: "FR", nameKu: "فەڕەنسا", dialCode: "+33", flag: "🇫🇷"),
        CountryDialOption(isoCode: "NO", nameKu: "نەرویج", dialCode: "+47", flag: "🇳🇴"),
        CountryDialOption(isoCode: "FI", nameKu: "فینلاند", dialCode: "+358", flag: "🇫🇮"),
        CountryDialOption(isoCode: "DK", nameKu: "دانیمارک", dialCode: "+45", flag: "🇩🇰"),
        CountryDialOption(isoCode: "AU", nameKu: "ئوسترالیا", dialCode: "+61", flag: "🇦🇺"),
        CountryDialOption(isoCode: "CH", nameKu: "سویسرا", dialCode: "+41", flag: "🇨🇭"),
        CountryDialOption(isoCode: "AT", nameKu: "نەمسا", dialCode: "+43", flag: "🇦🇹"),
        CountryDialOption(isoCode: "BE", nameKu: "بەلجیکا", dialCode: "+32", flag: "🇧🇪"),
        CountryDialOption(isoCode: "IT", nameKu: "ئیتاڵیا", dialCode: "+39", flag: "🇮🇹"),
        CountryDialOption(isoCode: "ES", nameKu: "ئیسپانیا", dialCode: "+34", flag: "🇪🇸"),
        CountryDialOption(isoCode: "EG", nameKu: "میسر", dialCode: "+20", flag: "🇪🇬"),
        CountryDialOption(isoCode: "KW", nameKu: "کوێت", dialCode: "+965", flag: "🇰🇼"),
        CountryDialOption(isoCode: "QA", nameKu: "قەتەر", dialCode: "+974", flag: "🇶🇦"),
        CountryDialOption(isoCode: "BH", nameKu: "بەحرەین", dialCode: "+973", flag: "🇧🇭"),
        CountryDialOption(isoCode: "OM", nameKu: "عومان", dialCode: "+968", flag: "🇴🇲"),
        CountryDialOption(isoCode: "LB", nameKu: "لوبنان", dialCode: "+961", flag: "🇱🇧"),
        CountryDialOption(isoCode: "RU", nameKu: "ڕووسیا", dialCode: "+7", flag: "🇷🇺"),
        CountryDialOption(isoCode: "IN", nameKu: "هیندستان", dialCode: "+91", flag: "🇮🇳"),
        CountryDialOption(isoCode: "PK", nameKu: "پاکستان", dialCode: "+92", flag: "🇵🇰"),
        CountryDialOption(isoCode: "CN", nameKu: "چین", dialCode: "+86", flag: "🇨🇳"),
        CountryDialOption(isoCode: "JP", nameKu: "ژاپۆن", dialCode: "+81", flag: "🇯🇵"),
        CountryDialOption(isoCode: "KR", nameKu: "کۆریای باشوور", dialCode: "+82", flag: "🇰🇷"),
        CountryDialOption(isoCode: "MY", nameKu: "مالیزیا", dialCode: "+60", flag: "🇲🇾"),
        CountryDialOption(isoCode: "ID", nameKu: "ئەندەنووسیا", dialCode: "+62", flag: "🇮🇩"),
        CountryDialOption(isoCode: "BR", nameKu: "بەڕازیل", dialCode: "+55", flag: "🇧🇷"),
        CountryDialOption(isoCode: "MX", nameKu: "مەکسیک", dialCode: "+52", flag: "🇲🇽"),
        CountryDialOption(isoCode: "GR", nameKu: "یۆنان", dialCode: "+30", flag: "🇬🇷"),
        CountryDialOption(isoCode: "PL", nameKu: "پۆڵەندا", dialCode: "+48", flag: "🇵🇱"),
        CountryDialOption(isoCode: "UA", nameKu: "ئۆکرانیا", dialCode: "+380", flag: "🇺🇦"),
        CountryDialOption(isoCode: "CUSTOM", nameKu: "هەر وڵاتێکی تر (+کۆد)", dialCode: "+", flag: "🌍")
    ]

    static func normalizeToE164(countryDialCode: String, rawNumber: String) -> (e164: String, phoneKey: String)? {
        let trimmed = rawNumber.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }

        let e164: String
        if trimmed.hasPrefix("+") || trimmed.hasPrefix("00") {
            let without00 = trimmed.hasPrefix("00") ? String(trimmed.dropFirst(2)) : trimmed
            let digits = without00.filter(\.isNumber)
            guard (6...18).contains(digits.count) else { return nil }
            e164 = "+\(digits)"
        } else {
            let codeDigits = countryDialCode.filter(\.isNumber)
            var localDigits = trimmed.filter(\.isNumber)
            if !codeDigits.isEmpty {
                while localDigits.hasPrefix("0") {
                    localDigits.removeFirst()
                }
            }
            let fullDigits = codeDigits + localDigits
            guard (6...18).contains(fullDigits.count) else { return nil }
            e164 = "+\(fullDigits)"
        }

        return (e164, String(e164.dropFirst()))
    }

    static func generateSixDigitCode() -> String {
        String(Int.random(in: 100000...999999))
    }

    @MainActor
    static func openWhatsApp(e164Phone: String?, message: String) {
        let encoded = message.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        let digits = e164Phone?.filter(\.isNumber)
        let urlString: String
        if let digits, digits.count >= 6 {
            urlString = "https://wa.me/\(digits)?text=\(encoded)"
        } else {
            urlString = "https://wa.me/?text=\(encoded)"
        }
        if let url = URL(string: urlString) {
            UIApplication.shared.open(url)
        }
    }
}
