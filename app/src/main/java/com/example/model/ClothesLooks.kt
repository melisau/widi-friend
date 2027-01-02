package com.example.model

import androidx.annotation.StringRes
import com.example.R

/**
 * What a person can wear. As with [EyeShape] the [code]s are what is saved, so never change one.
 * [forWomen] marks clothes that are only offered for the woman.
 */
enum class TopStyle(val code: Char, @StringRes val labelRes: Int, val sleeves: Sleeves, val forWomen: Boolean = false) {
    /** What everybody wore before clothes could be chosen: a V-neck for the woman, a T-shirt with a print for the man. */
    CLASSIC('C', R.string.top_classic, Sleeves.USUAL),
    TEE('T', R.string.top_tee, Sleeves.SHORT),
    HEART('H', R.string.top_heart, Sleeves.SHORT),
    STRIPED('S', R.string.top_striped, Sleeves.LONG),
    SHIRT('B', R.string.top_shirt, Sleeves.LONG),
    KNIT('K', R.string.top_knit, Sleeves.GROWN),
    SWEATER('W', R.string.top_sweater, Sleeves.LONG),
    HOODIE('O', R.string.top_hoodie, Sleeves.LONG),
    TURTLENECK('N', R.string.top_turtleneck, Sleeves.LONG),
    JACKET('J', R.string.top_jacket, Sleeves.LONG),
    OVERSHIRT('P', R.string.top_overshirt, Sleeves.ROLLED),
    JERSEY('E', R.string.top_jersey, Sleeves.SHORT),
    OVERALLS('V', R.string.top_overalls, Sleeves.SHORT),
    DRESS('D', R.string.top_dress, Sleeves.SHORT, forWomen = true),
    BLOUSE('L', R.string.top_blouse, Sleeves.LONG, forWomen = true);

    /** [USUAL] is none for the woman and short ones for the man; [GROWN] is short for a small person and long for an adult. */
    enum class Sleeves { USUAL, GROWN, SHORT, ROLLED, LONG }

    companion object {
        fun fromCode(code: Char?): TopStyle = entries.firstOrNull { it.code == code } ?: CLASSIC
    }
}

enum class BottomStyle(val code: Char, @StringRes val labelRes: Int, val forWomen: Boolean = false) {
    TROUSERS('T', R.string.bottom_trousers),
    JEANS('J', R.string.bottom_jeans),
    WIDE('W', R.string.bottom_wide),
    JOGGERS('G', R.string.bottom_joggers),
    SHORTS('S', R.string.bottom_shorts),
    SKIRT('K', R.string.bottom_skirt, forWomen = true);

    companion object {
        fun fromCode(code: Char?): BottomStyle = entries.firstOrNull { it.code == code } ?: TROUSERS
    }
}

enum class ShoeStyle(val code: Char, @StringRes val labelRes: Int) {
    SNEAKERS('S', R.string.shoes_sneakers),
    HIGH_TOPS('H', R.string.shoes_high_tops),
    BOOTS('B', R.string.shoes_boots),
    FLATS('F', R.string.shoes_flats),
    SLIPPERS('L', R.string.shoes_slippers);

    companion object {
        fun fromCode(code: Char?): ShoeStyle = entries.firstOrNull { it.code == code } ?: SNEAKERS
    }
}

/** How a person is built. Nothing is saved for the small one, which everybody was before this could be chosen. */
enum class Figure(val code: Char, @StringRes val labelRes: Int) {
    SMALL('S', R.string.figure_small),
    ADULT('A', R.string.figure_adult);

    companion object {
        fun fromCode(code: Char?): Figure = entries.firstOrNull { it.code == code } ?: SMALL
    }
}

/** For trousers and shoes. */
enum class ClothColor(val code: Char, @StringRes val labelRes: Int, val hex: Int) {
    /** The color from before it could be chosen, which is not the same for both people: see [pants] and [shoes]. */
    USUAL('U', R.string.cloth_usual, 0xFF4B4A62.toInt()),
    BLACK('K', R.string.cloth_black, 0xFF2C2A33.toInt()),
    WHITE('W', R.string.cloth_white, 0xFFF1ECE4.toInt()),
    DENIM('D', R.string.cloth_denim, 0xFF5B86BD.toInt()),
    NAVY('N', R.string.cloth_navy, 0xFF2F4377.toInt()),
    BEIGE('B', R.string.cloth_beige, 0xFFD3B78F.toInt()),
    BROWN('R', R.string.cloth_brown, 0xFF855A3D.toInt()),
    OLIVE('O', R.string.cloth_olive, 0xFF74804A.toInt()),
    RED('E', R.string.cloth_red, 0xFFC93F4C.toInt()),
    PINK('P', R.string.cloth_pink, 0xFFEB8FB0.toInt()),
    YELLOW('Y', R.string.cloth_yellow, 0xFFEFBE45.toInt()),
    PURPLE('V', R.string.cloth_purple, 0xFF8767C2.toInt());

    fun pants(isWoman: Boolean): Int = if (this != USUAL) hex else if (isWoman) 0xFF45435A.toInt() else 0xFF4D5468.toInt()

    fun shoes(isWoman: Boolean): Int = if (this != USUAL) hex else if (isWoman) 0xFF8E4B58.toInt() else 0xFF6E5341.toInt()

    companion object {
        fun fromCode(code: Char?): ClothColor = entries.firstOrNull { it.code == code } ?: USUAL
    }
}
