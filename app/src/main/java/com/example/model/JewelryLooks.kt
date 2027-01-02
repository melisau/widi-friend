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

/** A bag over the shoulder, or worn [across] the body. */
enum class Bag(val code: Char, @StringRes val labelRes: Int, val hex: Int, val across: Boolean = false) {
    NONE('N', R.string.extra_none, 0),
    BEIGE('B', R.string.cloth_beige, 0xFFDCC5A3.toInt()),
    BROWN('R', R.string.cloth_brown, 0xFF94633F.toInt()),
    BLACK('K', R.string.cloth_black, 0xFF3A3742.toInt()),
    RED('E', R.string.cloth_red, 0xFFC93F4C.toInt()),
    PINK('P', R.string.cloth_pink, 0xFFEB8FB0.toInt()),
    ACROSS_BROWN('C', R.string.bag_across_brown, 0xFFA9713F.toInt(), across = true),
    ACROSS_BLACK('X', R.string.bag_across_black, 0xFF3A3742.toInt(), across = true),
    ACROSS_PINK('Y', R.string.bag_across_pink, 0xFFEB8FB0.toInt(), across = true);

    companion object {
        fun fromCode(code: Char?): Bag = entries.firstOrNull { it.code == code } ?: NONE
    }
}

/** Only offered for the woman. */
enum class Lipstick(val code: Char, @StringRes val labelRes: Int, val hex: Int) {
    NONE('N', R.string.extra_none, 0),
    ROSE('R', R.string.lipstick_rose, 0xFFB23A6B.toInt()),
    PEACH('P', R.string.lipstick_peach, 0xFFD97B70.toInt()),
    RED('E', R.string.cloth_red, 0xFFC8283C.toInt()),
    PLUM('U', R.string.lipstick_plum, 0xFF7C2F55.toInt());

    companion object {
        fun fromCode(code: Char?): Lipstick = entries.firstOrNull { it.code == code } ?: NONE
    }
}

/** What somebody has in the hands, [left] and [right] on the screen, while they have nothing else to do. */
enum class Carried(val code: Char, @StringRes val labelRes: Int, val left: HeldProp, val right: HeldProp) {
    NONE('N', R.string.extra_none, HeldProp.NONE, HeldProp.NONE),
    MUG('M', R.string.carried_mug, HeldProp.COFFEE, HeldProp.NONE),
    CUP('C', R.string.carried_cup, HeldProp.PAPER_CUP, HeldProp.NONE),
    PHONE('P', R.string.carried_phone, HeldProp.NONE, HeldProp.PHONE),
    MUG_PHONE('B', R.string.carried_mug_phone, HeldProp.COFFEE, HeldProp.PHONE),
    CUP_PHONE('D', R.string.carried_cup_phone, HeldProp.PAPER_CUP, HeldProp.PHONE);

    companion object {
        fun fromCode(code: Char?): Carried = entries.firstOrNull { it.code == code } ?: NONE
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
