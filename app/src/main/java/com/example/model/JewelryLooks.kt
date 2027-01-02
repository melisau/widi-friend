package com.example.model

import androidx.annotation.StringRes
import com.example.R

/** What sits in the hair. The one-letter [code]s here and below are what is saved, so never change one. */
enum class HairExtra(val code: Char, @StringRes val labelRes: Int) {
    NONE('N', R.string.extra_none),
    CLIP('C', R.string.extra_clip),
    BOW('B', R.string.extra_bow),
    BAND('H', R.string.extra_band),
    CROWN('K', R.string.extra_crown),
    FLOWERS('F', R.string.extra_flowers),
    CAT_EARS('E', R.string.extra_cat_ears);

    companion object {
        fun fromCode(code: Char?, fallback: HairExtra): HairExtra = entries.firstOrNull { it.code == code } ?: fallback
    }
}

enum class ExtraColor(val code: Char, @StringRes val labelRes: Int, val hex: Int) {
    PINK('P', R.string.cloth_pink, 0xFFFF7FA3.toInt()),
    RED('R', R.string.cloth_red, 0xFFD93F4D.toInt()),
    GOLD('G', R.string.jewel_gold, 0xFFF0B93A.toInt()),
    SILVER('S', R.string.jewel_silver, 0xFFC9CEDA.toInt()),
    BLUE('B', R.string.hair_color_blue, 0xFF4F8FE0.toInt()),
    PURPLE('V', R.string.cloth_purple, 0xFF9468D6.toInt()),
    GREEN('E', R.string.outfit_green, 0xFF4BA56F.toInt()),
    WHITE('W', R.string.cloth_white, 0xFFFBF6EF.toInt()),
    BLACK('K', R.string.cloth_black, 0xFF322F3A.toInt());

    companion object {
        fun fromCode(code: Char?, fallback: ExtraColor): ExtraColor = entries.firstOrNull { it.code == code } ?: fallback
    }
}

enum class Necklace(val code: Char, @StringRes val labelRes: Int) {
    NONE('N', R.string.extra_none),
    /** The one that every woman wore before it could be chosen. */
    FINE('F', R.string.necklace_fine),
    HEART('H', R.string.necklace_heart),
    PEARLS('P', R.string.necklace_pearls),
    CHOKER('C', R.string.necklace_choker),
    CHAIN('L', R.string.necklace_chain);

    companion object {
        fun fromCode(code: Char?, fallback: Necklace): Necklace = entries.firstOrNull { it.code == code } ?: fallback
    }
}

enum class Ring(val code: Char, @StringRes val labelRes: Int) {
    NONE('N', R.string.extra_none),
    BAND('B', R.string.ring_band),
    STONE('S', R.string.ring_stone),
    HEART('H', R.string.ring_heart);

    companion object {
        fun fromCode(code: Char?, fallback: Ring): Ring = entries.firstOrNull { it.code == code } ?: fallback
    }
}

enum class Bracelet(val code: Char, @StringRes val labelRes: Int) {
    NONE('N', R.string.extra_none),
    BANGLE('B', R.string.bracelet_bangle),
    DOUBLE('D', R.string.bracelet_double),
    BEADS('P', R.string.bracelet_beads),
    WATCH('W', R.string.bracelet_watch);

    companion object {
        fun fromCode(code: Char?, fallback: Bracelet): Bracelet = entries.firstOrNull { it.code == code } ?: fallback
    }
}

/** A bag over the shoulder. Nothing is saved for [NONE]. */
enum class Bag(val code: Char, @StringRes val labelRes: Int, val hex: Int) {
    NONE('N', R.string.extra_none, 0),
    BEIGE('B', R.string.cloth_beige, 0xFFDCC5A3.toInt()),
    BROWN('R', R.string.cloth_brown, 0xFF94633F.toInt()),
    BLACK('K', R.string.cloth_black, 0xFF3A3742.toInt()),
    RED('E', R.string.cloth_red, 0xFFC93F4C.toInt()),
    PINK('P', R.string.cloth_pink, 0xFFEB8FB0.toInt());

    companion object {
        fun fromCode(code: Char?): Bag = entries.firstOrNull { it.code == code } ?: NONE
    }
}

/** The metal of necklace, ring and bracelet. */
enum class JewelColor(val code: Char, @StringRes val labelRes: Int, val hex: Int) {
    GOLD('G', R.string.jewel_gold, 0xFFE0AE3E.toInt()),
    SILVER('S', R.string.jewel_silver, 0xFFB9C0CE.toInt()),
    ROSE('R', R.string.jewel_rose, 0xFFE2917E.toInt()),
    BLACK('K', R.string.cloth_black, 0xFF3A3742.toInt());

    companion object {
        fun fromCode(code: Char?, fallback: JewelColor): JewelColor = entries.firstOrNull { it.code == code } ?: fallback
    }
}
