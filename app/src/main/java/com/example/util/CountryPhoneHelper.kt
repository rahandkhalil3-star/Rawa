package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.util.Locale
import kotlin.random.Random

data class CountryDialOption(
    val isoCode: String,
    val nameKu: String,
    val dialCode: String,
    val flag: String
)

object CountryPhoneHelper {

    val popularAndAllCountries: List<CountryDialOption> by lazy {
        val featured = listOf(
            CountryDialOption("IQ", "عێراق / کوردستان", "+964", "🇮🇶"),
            CountryDialOption("TR", "تورکیا", "+90", "🇹🇷"),
            CountryDialOption("AE", "ئیمارات", "+971", "🇦🇪"),
            CountryDialOption("DE", "ئەڵمانیا", "+49", "🇩🇪"),
            CountryDialOption("GB", "بەریتانیا", "+44", "🇬🇧"),
            CountryDialOption("US", "ئەمریکا / کەنەدا", "+1", "🇺🇸"),
            CountryDialOption("SE", "سوید", "+46", "🇸🇪"),
            CountryDialOption("NL", "هۆڵەندا", "+31", "🇳🇱"),
            CountryDialOption("SA", "سعودیە", "+966", "🇸🇦"),
            CountryDialOption("JO", "ئوردن", "+962", "🇯🇴"),
            CountryDialOption("IR", "ئێران", "+98", "🇮🇷"),
            CountryDialOption("SY", "سوریا", "+963", "🇸🇾"),
            CountryDialOption("FR", "فەڕەنسا", "+33", "🇫🇷"),
            CountryDialOption("NO", "نەرویج", "+47", "🇳🇴"),
            CountryDialOption("FI", "فینلاند", "+358", "🇫🇮"),
            CountryDialOption("DK", "دانیمارک", "+45", "🇩🇰"),
            CountryDialOption("AU", "ئوسترالیا", "+61", "🇦🇺"),
            CountryDialOption("CH", "سویسرا", "+41", "🇨🇭"),
            CountryDialOption("AT", "نەمسا", "+43", "🇦🇹"),
            CountryDialOption("BE", "بەلجیکا", "+32", "🇧🇪"),
            CountryDialOption("IT", "ئیتاڵیا", "+39", "🇮🇹"),
            CountryDialOption("ES", "ئیسپانیا", "+34", "🇪🇸"),
            CountryDialOption("EG", "میسر", "+20", "🇪🇬"),
            CountryDialOption("KW", "کوێت", "+965", "🇰🇼"),
            CountryDialOption("QA", "قەتەر", "+974", "🇶🇦"),
            CountryDialOption("BH", "بەحرەین", "+973", "🇧🇭"),
            CountryDialOption("OM", "عومان", "+968", "🇴🇲"),
            CountryDialOption("LB", "لوبنان", "+961", "🇱🇧"),
            CountryDialOption("RU", "ڕووسیا", "+7", "🇷🇺"),
            CountryDialOption("IN", "هیندستان", "+91", "🇮🇳"),
            CountryDialOption("PK", "پاکستان", "+92", "🇵🇰"),
            CountryDialOption("CN", "چین", "+86", "🇨🇳"),
            CountryDialOption("JP", "ژاپۆن", "+81", "🇯🇵"),
            CountryDialOption("KR", "کۆریای باشوور", "+82", "🇰🇷"),
            CountryDialOption("MY", "مالیزیا", "+60", "🇲🇾"),
            CountryDialOption("ID", "ئەندەنووسیا", "+62", "🇮🇩"),
            CountryDialOption("BR", "بەڕازیل", "+55", "🇧🇷"),
            CountryDialOption("MX", "مەکسیک", "+52", "🇲🇽"),
            CountryDialOption("ZA", "ئەفریقای باشوور", "+27", "🇿🇦"),
            CountryDialOption("NG", "نایجیریا", "+234", "🇳🇬"),
            CountryDialOption("GR", "یۆنان", "+30", "🇬🇷"),
            CountryDialOption("PL", "پۆڵەندا", "+48", "🇵🇱"),
            CountryDialOption("UA", "ئۆکرانیا", "+380", "🇺🇦"),
            CountryDialOption("RO", "ڕۆمانیا", "+40", "🇷🇴"),
            CountryDialOption("AZ", "ئازەربایجان", "+994", "🇦🇿"),
            CountryDialOption("AM", "ئەرمەنستان", "+374", "🇦🇲"),
            CountryDialOption("GE", "جۆرجیا", "+995", "🇬🇪"),
            CountryDialOption("CUSTOM", "هەر وڵاتێکی تر (+کۆد)", "+", "🌍")
        )

        val featuredIsos = featured.map { it.isoCode }.toSet()
        val extra = EXTRA_COUNTRY_CODES
            .filter { it.isoCode !in featuredIsos }
            .sortedBy { it.nameKu }

        featured.dropLast(1) + extra + featured.last()
    }

    fun normalizeToE164(countryDialCode: String, rawNumber: String): Pair<String, String>? {
        val trimmed = rawNumber.trim()
        if (trimmed.isEmpty()) return null

        val normalizedE164 = if (trimmed.startsWith("+") || trimmed.startsWith("00")) {
            val digits = trimmed.removePrefix("00").filter { it.isDigit() }
            if (digits.length !in 6..18) return null
            "+$digits"
        } else {
            val codeDigits = countryDialCode.filter { it.isDigit() }
            var localDigits = trimmed.filter { it.isDigit() }
            // Strip trunk prefix '0' for local numbers when combined with country dial code
            if (codeDigits.isNotEmpty() && localDigits.startsWith("0")) {
                localDigits = localDigits.dropWhile { it == '0' }
            }
            val fullDigits = codeDigits + localDigits
            if (fullDigits.length !in 6..18) return null
            "+$fullDigits"
        }

        val phoneKey = normalizedE164.drop(1)
        return normalizedE164 to phoneKey
    }

    fun generateSixDigitCode(): String =
        Random.nextInt(100000, 999999).toString()

    fun openWhatsAppWithCode(
        context: Context,
        e164Phone: String?,
        message: String
    ): Boolean {
        val encodedText = URLEncoder.encode(message, "UTF-8")
        val digits = e164Phone?.filter { it.isDigit() }?.takeIf { it.length >= 6 }
        val waUrl = if (digits != null) {
            "https://wa.me/$digits?text=$encodedText"
        } else {
            "https://wa.me/?text=$encodedText"
        }

        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private val EXTRA_COUNTRY_CODES: List<CountryDialOption> by lazy {
        val dialMap = mapOf(
            "AF" to "+93", "AL" to "+355", "DZ" to "+213", "AD" to "+376", "AO" to "+244",
            "AR" to "+54", "BD" to "+880", "BY" to "+375", "BO" to "+591", "BA" to "+387",
            "BG" to "+359", "KH" to "+855", "CM" to "+237", "CA" to "+1", "CL" to "+56",
            "CO" to "+57", "CR" to "+506", "HR" to "+385", "CU" to "+53", "CY" to "+357",
            "CZ" to "+420", "DO" to "+1", "EC" to "+593", "EE" to "+372", "ET" to "+251",
            "GH" to "+233", "GT" to "+502", "HK" to "+852", "HU" to "+36", "IS" to "+354",
            "IE" to "+353", "IL" to "+972", "JM" to "+1", "KZ" to "+7", "KE" to "+254",
            "KG" to "+996", "LV" to "+371", "LY" to "+218", "LT" to "+370", "LU" to "+352",
            "MK" to "+389", "MV" to "+960", "MT" to "+356", "MD" to "+373", "MN" to "+976",
            "ME" to "+382", "MA" to "+212", "MM" to "+95", "NP" to "+977", "NZ" to "+64",
            "OM" to "+968", "PA" to "+507", "PY" to "+595", "PE" to "+51", "PH" to "+63",
            "PT" to "+351", "PR" to "+1", "SG" to "+65", "SK" to "+421", "SI" to "+386",
            "SO" to "+252", "LK" to "+94", "SD" to "+249", "TW" to "+886", "TJ" to "+992",
            "TZ" to "+255", "TH" to "+66", "TN" to "+216", "TM" to "+993", "UG" to "+256",
            "UY" to "+598", "UZ" to "+998", "VE" to "+58", "VN" to "+84", "YE" to "+967",
            "ZM" to "+260", "ZW" to "+263"
        )
        dialMap.map { (iso, dial) ->
            val localeName = Locale("", iso).getDisplayCountry(Locale.ENGLISH).ifBlank { iso }
            CountryDialOption(iso, localeName, dial, isoToFlag(iso))
        }
    }

    private fun isoToFlag(iso: String): String {
        if (iso.length != 2) return "🌍"
        val first = Character.codePointAt(iso.uppercase(), 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(iso.uppercase(), 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}
