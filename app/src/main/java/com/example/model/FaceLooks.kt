package com.example.model

import androidx.annotation.StringRes
import com.example.R

/**
 * What a person's face can look like. The [code]s are what is saved: they are short because the
 * server rules allow 80 characters for the whole look, see [AvatarStyle.encode]. Never change a code.
 */
enum class EyeShape(val code: String, @StringRes val labelRes: Int) {
    ROUND("R", R.string.eyes_round),
    BIG("B", R.string.eyes_big),
    ALMOND("A", R.string.eyes_almond),
    CAT("C", R.string.eyes_cat),
    SLEEPY("S", R.string.eyes_sleepy),
    SMILING("M", R.string.eyes_smiling),
    SPARKLING("P", R.string.eyes_sparkling),
    TALL("T", R.string.eyes_tall),
    DROOPY("D", R.string.eyes_droopy),
    DOT("O", R.string.eyes_dot),
    HEART("H", R.string.eyes_heart);

    companion object {
        fun fromCode(code: String?, fallback: EyeShape): EyeShape = entries.firstOrNull { it.code == code } ?: fallback
    }
}

enum class EyeColor(val code: String, @StringRes val labelRes: Int, val hex: Int) {
    BROWN("BR", R.string.eye_color_brown, 0xFF85503A.toInt()),
    BLACK("BK", R.string.eye_color_black, 0xFF453A40.toInt()),
    HAZEL("HZ", R.string.eye_color_hazel, 0xFFB98236.toInt()),
    GREEN("GR", R.string.eye_color_green, 0xFF4F9E62.toInt()),
    OLIVE("OL", R.string.eye_color_olive, 0xFF838A4C.toInt()),
    BLUE("BL", R.string.eye_color_blue, 0xFF4A94D8.toInt()),
    GRAY("GY", R.string.eye_color_gray, 0xFF8C9BAB.toInt()),
    AMBER("AM", R.string.eye_color_amber, 0xFFE0922B.toInt()),
    TEAL("TL", R.string.eye_color_teal, 0xFF2FA9A4.toInt()),
    VIOLET("VI", R.string.eye_color_violet, 0xFF8A62D0.toInt()),
    ROSE("RS", R.string.eye_color_rose, 0xFFD95C86.toInt());

    companion object {
        fun fromCode(code: String?, fallback: EyeColor): EyeColor = entries.firstOrNull { it.code == code } ?: fallback
    }
}

enum class Glasses(val code: String, @StringRes val labelRes: Int) {
    NONE("N", R.string.glasses_none),
    ROUND("R", R.string.glasses_round),
    SQUARE("S", R.string.glasses_square),
    CAT("C", R.string.glasses_cat),
    SUN("U", R.string.glasses_sun),
    HEART("H", R.string.glasses_heart),
    AVIATOR("A", R.string.glasses_aviator),
    NARROW("W", R.string.glasses_narrow),
    STAR("T", R.string.glasses_star);

    companion object {
        fun fromCode(code: String?, fallback: Glasses): Glasses = entries.firstOrNull { it.code == code } ?: fallback
    }
}

enum class FrameColor(val code: String, @StringRes val labelRes: Int, val hex: Int) {
    BLACK("BK", R.string.frame_black, 0xFF2B2830.toInt()),
    BROWN("BR", R.string.frame_brown, 0xFF7A4A2E.toInt()),
    GOLD("GO", R.string.frame_gold, 0xFFC9962E.toInt()),
    RED("RD", R.string.frame_red, 0xFFCF3B4A.toInt()),
    BLUE("BL", R.string.frame_blue, 0xFF3565B0.toInt()),
    WHITE("WH", R.string.frame_white, 0xFFF7F3EE.toInt()),
    SILVER("SI", R.string.frame_silver, 0xFF9AA0AC.toInt()),
    PINK("PK", R.string.frame_pink, 0xFFEE7BA4.toInt()),
    PURPLE("PU", R.string.frame_purple, 0xFF8157C4.toInt()),
    GREEN("GR", R.string.frame_green, 0xFF3C8F5E.toInt()),
    TEAL("TL", R.string.frame_teal, 0xFF2BA6A6.toInt()),
    ORANGE("OR", R.string.frame_orange, 0xFFEC8436.toInt());

    companion object {
        fun fromCode(code: String?, fallback: FrameColor): FrameColor = entries.firstOrNull { it.code == code } ?: fallback
    }
}

/** Only drawn on the man. */
enum class Beard(val code: String, @StringRes val labelRes: Int) {
    NONE("N", R.string.beard_none),
    STUBBLE("S", R.string.beard_stubble),
    MUSTACHE("M", R.string.beard_mustache),
    GOATEE("G", R.string.beard_goatee),
    FULL("F", R.string.beard_full),
    HANDLEBAR("H", R.string.beard_handlebar),
    CIRCLE("C", R.string.beard_circle),
    LONG("L", R.string.beard_long);

    companion object {
        fun fromCode(code: String?, fallback: Beard): Beard = entries.firstOrNull { it.code == code } ?: fallback
    }
}
