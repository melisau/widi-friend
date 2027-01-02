package com.example.model

import androidx.annotation.Keep
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.AngryColor
import com.example.ui.theme.BobaBackdrop
import com.example.ui.theme.GreetingColor
import com.example.ui.theme.HugColor
import com.example.ui.theme.KissColor
import com.example.ui.theme.LuluBackdrop
import com.example.ui.theme.MochiBackdrop
import com.example.ui.theme.PipBackdrop
import com.example.ui.theme.SparkleColor
import com.example.ui.theme.VisitColor
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PetSpecies(
    val defaultName: String,
    @StringRes val taglineRes: Int,
    val backdropColor: Color,
    val accentColor: Color,
    val isHuman: Boolean = false
) {
    GIRL(
        defaultName = "Luna",
        taglineRes = R.string.tagline_girl,
        backdropColor = Color(0xFFFFEAF0),
        accentColor = Color(0xFFD9647E),
        isHuman = true
    ),
    BOY(
        defaultName = "Leo",
        taglineRes = R.string.tagline_boy,
        backdropColor = Color(0xFFFFF3DC),
        accentColor = Color(0xFFD99A3B),
        isHuman = true
    ),
    MOCHI(
        defaultName = "Mochi",
        taglineRes = R.string.tagline_mochi,
        backdropColor = MochiBackdrop,
        accentColor = Color(0xFFFF8552)
    ),
    PIP(
        defaultName = "Pip",
        taglineRes = R.string.tagline_pip,
        backdropColor = PipBackdrop,
        accentColor = Color(0xFF2EC4B6)
    ),
    BOBA(
        defaultName = "Boba",
        taglineRes = R.string.tagline_boba,
        backdropColor = BobaBackdrop,
        accentColor = Color(0xFFD96B43)
    ),
    LULU(
        defaultName = "Lulu",
        taglineRes = R.string.tagline_lulu,
        backdropColor = LuluBackdrop,
        accentColor = Color(0xFF8B5CF6)
    ),
    MILO(
        defaultName = "Milo",
        taglineRes = R.string.tagline_milo,
        backdropColor = Color(0xFFFFEFD6),
        accentColor = Color(0xFFE0893B)
    ),
    PANKO(
        defaultName = "Panko",
        taglineRes = R.string.tagline_panko,
        backdropColor = Color(0xFFFFEBE4),
        accentColor = Color(0xFFD9605A)
    ),
    POMI(
        defaultName = "Pomi",
        taglineRes = R.string.tagline_pomi,
        backdropColor = Color(0xFFEAF5E1),
        accentColor = Color(0xFF6BA84F)
    );

    companion object {
        fun fromRaw(raw: String?): PetSpecies =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GIRL
    }
}

// --- Customizable Human Chibi Attributes ---

enum class HairStyle(@StringRes val labelRes: Int) {
    WAVY(R.string.hair_wavy),
    LONG(R.string.hair_long),
    MIDWAVE(R.string.hair_midwave),
    BOB(R.string.hair_bob),
    SIDEBOB(R.string.hair_sidebob),
    PONYTAIL(R.string.hair_ponytail),
    MESSY(R.string.hair_messy),
    SHORT(R.string.hair_short),
    TOUSLED(R.string.hair_tousled),
    COMBED(R.string.hair_combed),
    FLOW(R.string.hair_flow),
    CURLY(R.string.hair_curly),
    SPIKY(R.string.hair_spiky),
    SWEPT(R.string.hair_swept),
    BUN(R.string.hair_bun),
    BUNS(R.string.hair_buns),
    SPACEBUN(R.string.hair_spacebun),
    BRAIDS(R.string.hair_braids),
    BANGS(R.string.hair_bangs),
    PIXIE(R.string.hair_pixie),
    PARTED(R.string.hair_parted),
    QUIFF(R.string.hair_quiff),
    BUZZ(R.string.hair_buzz),
    AFRO(R.string.hair_afro),
    TAILS(R.string.hair_tails),
    HALFUP(R.string.hair_halfup),
    HALFWAVE(R.string.hair_halfwave),
    LOWBUN(R.string.hair_lowbun),
    MERMAID(R.string.hair_mermaid),
    PLAIT(R.string.hair_plait),
    MULLET(R.string.hair_mullet),
    MOHAWK(R.string.hair_mohawk),
    BALD(R.string.hair_bald);

    companion object {
        fun fromRaw(raw: String?, fallback: HairStyle = WAVY): HairStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }
}

enum class HairColor(@StringRes val labelRes: Int, val hex: Int, val highlightHex: Int, val shadowHex: Int) {
    BROWN(R.string.hair_color_brown, android.graphics.Color.parseColor("#5C3D2E"), android.graphics.Color.parseColor("#8C624C"), android.graphics.Color.parseColor("#3B241A")),
    BLACK(R.string.hair_color_black, android.graphics.Color.parseColor("#2A2630"), android.graphics.Color.parseColor("#524B5C"), android.graphics.Color.parseColor("#16131A")),
    BLONDE(R.string.hair_color_blonde, android.graphics.Color.parseColor("#E3B962"), android.graphics.Color.parseColor("#FFE299"), android.graphics.Color.parseColor("#B58936")),
    AUBURN(R.string.hair_color_auburn, android.graphics.Color.parseColor("#9E4630"), android.graphics.Color.parseColor("#CC6F56"), android.graphics.Color.parseColor("#6B2B1C")),
    PINK(R.string.hair_color_pink, android.graphics.Color.parseColor("#D97A9D"), android.graphics.Color.parseColor("#F5B0CA"), android.graphics.Color.parseColor("#A34C6C")),
    SILVER(R.string.hair_color_silver, android.graphics.Color.parseColor("#A6AAB8"), android.graphics.Color.parseColor("#D8DCE6"), android.graphics.Color.parseColor("#737887")),
    DARK_BROWN(R.string.hair_color_dark_brown, android.graphics.Color.parseColor("#40291F"), android.graphics.Color.parseColor("#74503E"), android.graphics.Color.parseColor("#261712")),
    CARAMEL(R.string.hair_color_caramel, android.graphics.Color.parseColor("#A8713F"), android.graphics.Color.parseColor("#D6A26B"), android.graphics.Color.parseColor("#744823")),
    GINGER(R.string.hair_color_ginger, android.graphics.Color.parseColor("#D06A2C"), android.graphics.Color.parseColor("#F39A5B"), android.graphics.Color.parseColor("#97431A")),
    BURGUNDY(R.string.hair_color_burgundy, android.graphics.Color.parseColor("#7A2540"), android.graphics.Color.parseColor("#AD4C68"), android.graphics.Color.parseColor("#4F1427")),
    BLUE(R.string.hair_color_blue, android.graphics.Color.parseColor("#4574C4"), android.graphics.Color.parseColor("#82A9EC"), android.graphics.Color.parseColor("#2B4C8C")),
    LILAC(R.string.hair_color_lilac, android.graphics.Color.parseColor("#9A7BD0"), android.graphics.Color.parseColor("#C9B2F2"), android.graphics.Color.parseColor("#6C5099")),
    MINT(R.string.hair_color_mint, android.graphics.Color.parseColor("#4FAE98"), android.graphics.Color.parseColor("#93DCCA"), android.graphics.Color.parseColor("#2F7867")),
    PLATINUM(R.string.hair_color_platinum, android.graphics.Color.parseColor("#E9DEC6"), android.graphics.Color.parseColor("#F1EADA"), android.graphics.Color.parseColor("#9A9383")),
    HONEY(R.string.hair_color_honey, android.graphics.Color.parseColor("#C8923F"), android.graphics.Color.parseColor("#DBB882"), android.graphics.Color.parseColor("#84602A")),
    CHESTNUT(R.string.hair_color_chestnut, android.graphics.Color.parseColor("#7B4630"), android.graphics.Color.parseColor("#A98778"), android.graphics.Color.parseColor("#512E20")),
    RED(R.string.hair_color_red, android.graphics.Color.parseColor("#C23A3A"), android.graphics.Color.parseColor("#D77F7F"), android.graphics.Color.parseColor("#802626")),
    CORAL(R.string.hair_color_coral, android.graphics.Color.parseColor("#EE8672"), android.graphics.Color.parseColor("#F4B0A3"), android.graphics.Color.parseColor("#9D584B")),
    PURPLE(R.string.hair_color_purple, android.graphics.Color.parseColor("#6B3FA0"), android.graphics.Color.parseColor("#9F82C1"), android.graphics.Color.parseColor("#472A6A")),
    NAVY(R.string.hair_color_navy, android.graphics.Color.parseColor("#2E3F73"), android.graphics.Color.parseColor("#7782A4"), android.graphics.Color.parseColor("#1E2A4C")),
    GREEN(R.string.hair_color_green, android.graphics.Color.parseColor("#5A9A4B"), android.graphics.Color.parseColor("#94BD8A"), android.graphics.Color.parseColor("#3B6631"));

    companion object {
        fun fromRaw(raw: String?): HairColor =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BROWN
    }
}

enum class HeightType(@StringRes val labelRes: Int, val heightScale: Float, val widthScale: Float) {
    SHORT(R.string.height_short, 0.90f, 1.04f),
    MEDIUM(R.string.height_medium, 1.00f, 1.00f),
    TALL(R.string.height_tall, 1.13f, 0.94f);

    companion object {
        fun fromRaw(raw: String?): HeightType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class OutfitColor(@StringRes val labelRes: Int, val hex: Int, val darkHex: Int, val lightHex: Int) {
    ROSE(R.string.outfit_rose, android.graphics.Color.parseColor("#C96B7B"), android.graphics.Color.parseColor("#964554"), android.graphics.Color.parseColor("#E396A3")),
    BLUSH(R.string.outfit_blush, android.graphics.Color.parseColor("#CF9EA2"), android.graphics.Color.parseColor("#A06F76"), android.graphics.Color.parseColor("#E6C3C4")),
    MUSTARD(R.string.outfit_mustard, android.graphics.Color.parseColor("#E2AD4D"), android.graphics.Color.parseColor("#B37F25"), android.graphics.Color.parseColor("#F5CE7E")),
    SKY(R.string.outfit_sky, android.graphics.Color.parseColor("#6AA8DE"), android.graphics.Color.parseColor("#4277A8"), android.graphics.Color.parseColor("#9FC9F0")),
    SAGE(R.string.outfit_sage, android.graphics.Color.parseColor("#6CB599"), android.graphics.Color.parseColor("#42826A"), android.graphics.Color.parseColor("#9ED4BF")),
    LAVENDER(R.string.outfit_lavender, android.graphics.Color.parseColor("#A68AE0"), android.graphics.Color.parseColor("#7458B0"), android.graphics.Color.parseColor("#CAB6F5")),
    CHARCOAL(R.string.outfit_charcoal, android.graphics.Color.parseColor("#545666"), android.graphics.Color.parseColor("#333540"), android.graphics.Color.parseColor("#7B7E91")),
    WHITE(R.string.outfit_white, android.graphics.Color.parseColor("#F4EFE7"), android.graphics.Color.parseColor("#CFC6BA"), android.graphics.Color.parseColor("#FFFFFF")),
    GRAY(R.string.outfit_gray, android.graphics.Color.parseColor("#9DA0A8"), android.graphics.Color.parseColor("#71747D"), android.graphics.Color.parseColor("#C3C5CB")),
    BLACK(R.string.outfit_black, android.graphics.Color.parseColor("#34323C"), android.graphics.Color.parseColor("#25242B"), android.graphics.Color.parseColor("#717076")),
    RED(R.string.outfit_red, android.graphics.Color.parseColor("#CF4450"), android.graphics.Color.parseColor("#95313A"), android.graphics.Color.parseColor("#DD7C84")),
    ORANGE(R.string.outfit_orange, android.graphics.Color.parseColor("#E98643"), android.graphics.Color.parseColor("#A86030"), android.graphics.Color.parseColor("#F0AA7B")),
    PINK(R.string.outfit_pink, android.graphics.Color.parseColor("#F09BB8"), android.graphics.Color.parseColor("#AD7084"), android.graphics.Color.parseColor("#F4B9CD")),
    NAVY(R.string.outfit_navy, android.graphics.Color.parseColor("#35497F"), android.graphics.Color.parseColor("#26355B"), android.graphics.Color.parseColor("#7280A5")),
    TEAL(R.string.outfit_teal, android.graphics.Color.parseColor("#35A5A4"), android.graphics.Color.parseColor("#267776"), android.graphics.Color.parseColor("#72C0BF")),
    GREEN(R.string.outfit_green, android.graphics.Color.parseColor("#4F9457"), android.graphics.Color.parseColor("#396B3F"), android.graphics.Color.parseColor("#84B489")),
    BROWN(R.string.outfit_brown, android.graphics.Color.parseColor("#94694B"), android.graphics.Color.parseColor("#6B4C36"), android.graphics.Color.parseColor("#B49681"));

    companion object {
        fun fromRaw(raw: String?): OutfitColor =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ROSE
    }
}

enum class SkinTone(@StringRes val labelRes: Int, val lightHex: Int, val midHex: Int, val darkHex: Int) {
    FAIR(R.string.skin_fair, android.graphics.Color.parseColor("#FFF4EB"), android.graphics.Color.parseColor("#FCE2CE"), android.graphics.Color.parseColor("#E8C0A5")),
    LIGHT(R.string.skin_light, android.graphics.Color.parseColor("#FFECDC"), android.graphics.Color.parseColor("#F5D0B5"), android.graphics.Color.parseColor("#D9A886")),
    MEDIUM(R.string.skin_medium, android.graphics.Color.parseColor("#F2CCB0"), android.graphics.Color.parseColor("#DFAB87"), android.graphics.Color.parseColor("#BA825E")),
    TAN(R.string.skin_tan, android.graphics.Color.parseColor("#D9A884"), android.graphics.Color.parseColor("#C28B64"), android.graphics.Color.parseColor("#9C6844")),
    DEEP(R.string.skin_deep, android.graphics.Color.parseColor("#9E6D4E"), android.graphics.Color.parseColor("#825236"), android.graphics.Color.parseColor("#5C3620"));

    companion object {
        fun fromRaw(raw: String?): SkinTone =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LIGHT
    }
}

data class AvatarStyle(
    val hairStyle: HairStyle = HairStyle.WAVY,
    val hairColor: HairColor = HairColor.BROWN,
    val height: HeightType = HeightType.MEDIUM,
    val outfitColor: OutfitColor = OutfitColor.ROSE,
    val skinTone: SkinTone = SkinTone.LIGHT,
    val eyeShape: EyeShape = EyeShape.ROUND,
    val eyeColor: EyeColor = EyeColor.BROWN,
    val glasses: Glasses = Glasses.NONE,
    val frameColor: FrameColor = FrameColor.BLACK,
    val beard: Beard = Beard.NONE,
    val top: TopStyle = TopStyle.CLASSIC,
    val bottom: BottomStyle = BottomStyle.TROUSERS,
    val bottomColor: ClothColor = ClothColor.USUAL,
    val shoes: ShoeStyle = ShoeStyle.SNEAKERS,
    val shoeColor: ClothColor = ClothColor.USUAL,
    val hairExtra: HairExtra = HairExtra.NONE,
    val extraColor: ExtraColor = ExtraColor.PINK,
    val necklace: Necklace = Necklace.NONE,
    val ring: Ring = Ring.NONE,
    val bracelet: Bracelet = Bracelet.NONE,
    val jewelColor: JewelColor = JewelColor.GOLD,
    val figure: Figure = Figure.SMALL,
    val bag: Bag = Bag.NONE,
    val lipstick: Lipstick = Lipstick.NONE,
    val carried: Carried = Carried.NONE
) {
    /**
     * At most 80 characters, which is what firestore.rules accept. The "2" marks styles saved since the
     * current default looks. Older apps ignore it and what follows, and show a hair style that they do
     * not know as the default one.
     */
    fun encode(): String =
        "${hairStyle.name}|${hairColor.name}|${height.name}|${outfitColor.name}|${skinTone.name}|2|" +
            "${eyeShape.code}|${eyeColor.code}|${glasses.code}|${frameColor.code}|${beard.code}|" +
            // One letter each without separators: clothes, then what is worn with them
            "${top.code}${bottom.code}${bottomColor.code}${shoes.code}${shoeColor.code}${if (figure == Figure.SMALL) "" else figure.code}|" +
            "${hairExtra.code}${extraColor.code}${necklace.code}${ring.code}${bracelet.code}${jewelColor.code}" +
            // Came later: left out at the end where there is nothing, so that looks without them are saved as before
            "${bag.code}${lipstick.code}${carried.code}".trimEnd(Bag.NONE.code)

    companion object {
        // Saved automatically before the default looks changed, so nobody picked them on purpose.
        private const val OLD_BOY_DEFAULT = "MESSY|BROWN|MEDIUM|MUSTARD|LIGHT"
        private const val OLD_GIRL_DEFAULT = "WAVY|BROWN|MEDIUM|ROSE|LIGHT"

        fun defaultFor(species: PetSpecies): AvatarStyle = when (species) {
            PetSpecies.BOY -> AvatarStyle(
                hairStyle = HairStyle.SWEPT,
                hairColor = HairColor.DARK_BROWN,
                height = HeightType.TALL,
                outfitColor = OutfitColor.WHITE,
                skinTone = SkinTone.LIGHT,
                beard = Beard.STUBBLE
            )
            else -> AvatarStyle(
                hairStyle = HairStyle.LONG,
                hairColor = HairColor.DARK_BROWN,
                height = HeightType.MEDIUM,
                outfitColor = OutfitColor.WHITE,
                skinTone = SkinTone.LIGHT,
                necklace = Necklace.FINE
            )
        }

        fun decode(raw: String?, species: PetSpecies): AvatarStyle {
            if (raw.isNullOrBlank() || raw == OLD_BOY_DEFAULT || raw == OLD_GIRL_DEFAULT) return defaultFor(species)
            val parts = raw.split("|")
            if (parts.size < 5) return defaultFor(species)
            val def = defaultFor(species)
            val clothes = parts.getOrNull(11).orEmpty()
            val worn = parts.getOrNull(12).orEmpty()
            return AvatarStyle(
                hairStyle = HairStyle.fromRaw(parts[0], def.hairStyle),
                hairColor = HairColor.fromRaw(parts[1]),
                height = HeightType.fromRaw(parts[2]),
                outfitColor = OutfitColor.fromRaw(parts[3]),
                skinTone = SkinTone.fromRaw(parts[4]),
                // Not there in looks saved before faces could be changed
                eyeShape = EyeShape.fromCode(parts.getOrNull(6), def.eyeShape),
                eyeColor = EyeColor.fromCode(parts.getOrNull(7), def.eyeColor),
                glasses = Glasses.fromCode(parts.getOrNull(8), def.glasses),
                frameColor = FrameColor.fromCode(parts.getOrNull(9), def.frameColor),
                beard = Beard.fromCode(parts.getOrNull(10), def.beard),
                top = TopStyle.fromCode(clothes.getOrNull(0)),
                bottom = BottomStyle.fromCode(clothes.getOrNull(1)),
                bottomColor = ClothColor.fromCode(clothes.getOrNull(2)),
                shoes = ShoeStyle.fromCode(clothes.getOrNull(3)),
                shoeColor = ClothColor.fromCode(clothes.getOrNull(4)),
                hairExtra = HairExtra.fromCode(worn.getOrNull(0), def.hairExtra),
                extraColor = ExtraColor.fromCode(worn.getOrNull(1), def.extraColor),
                necklace = Necklace.fromCode(worn.getOrNull(2), def.necklace),
                ring = Ring.fromCode(worn.getOrNull(3), def.ring),
                bracelet = Bracelet.fromCode(worn.getOrNull(4), def.bracelet),
                jewelColor = JewelColor.fromCode(worn.getOrNull(5), def.jewelColor),
                figure = Figure.fromCode(clothes.getOrNull(5)),
                bag = Bag.fromCode(worn.getOrNull(6)),
                lipstick = Lipstick.fromCode(worn.getOrNull(7)),
                carried = Carried.fromCode(worn.getOrNull(8))
            )
        }
    }
}

enum class PetMood(
    val label: String,
    val badgeColor: Color
) {
    HAPPY("Happy", Color(0xFFFFB74D)),
    MOTIVATED("Motivated", Color(0xFF26A69A)),
    UNHAPPY("Down", Color(0xFF78909C)),
    EXCITED("Excited", Color(0xFFFF7043)),
    NERVOUS("Nervous", Color(0xFFAB47BC)),
    SAD("Sad", Color(0xFF5C9CE6)),
    GRUMPY("Angry", Color(0xFFE55353)),
    LOVED("In Love", Color(0xFFEC407A)),
    SLEEPY("Sleepy", Color(0xFF5C6BC0)),
    /**
     * Free: does whatever it likes, see [IdleLife]. Keeps the stored name of the former "Waving"
     * mood, which the server rules and older app versions already accept.
     */
    GREETING("Free", Color(0xFF66BB6A)),
    WORKING("Working", Color(0xFF3F7CAC)),
    DANCING("Sing & Dance", Color(0xFFE255A1)),
    /** Only shown in the morning, see [DayRhythm]; nobody can choose it. */
    WAKING("Just woke up", Color(0xFFF2A65A));

    /**
     * The server and older app versions know only the first ten moods. A newer one is stored there as
     * the closest of them, and [com.example.data.OwnMood] remembers the real one on this phone.
     */
    val serverName: String get() = when (this) {
        WORKING -> MOTIVATED.name
        DANCING -> EXCITED.name
        WAKING -> SLEEPY.name
        else -> name
    }

    companion object {
        fun fromRaw(raw: String?): PetMood =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HAPPY

        val selectableMoods: List<PetMood> = listOf(
            HAPPY, WORKING, DANCING, MOTIVATED, EXCITED, LOVED, UNHAPPY, NERVOUS, SAD, GRUMPY, SLEEPY, GREETING
        )
    }
}

enum class ReactionType(
    val label: String,
    val defaultNote: String,
    val badgeColor: Color
) {
    GREETING(
        label = "Greet",
        defaultNote = "Hii! Thinking of you!",
        badgeColor = GreetingColor
    ),
    KISS(
        label = "Kiss",
        defaultNote = "Mwah! Big kiss for you!",
        badgeColor = KissColor
    ),
    ANGRY(
        label = "Angry",
        defaultNote = "Hmph! Pay attention to me!",
        badgeColor = AngryColor
    ),
    VISIT(
        label = "Knock",
        defaultNote = "Knock knock! Open up!",
        badgeColor = VisitColor
    ),
    HUG(
        label = "Hug",
        defaultNote = "I'm here! Big warm hug!",
        badgeColor = HugColor
    ),
    SIT(
        label = "Sit",
        defaultNote = "Came to sit beside you!",
        badgeColor = Color(0xFF4A90D9)
    ),
    FLOWER(
        label = "Flowers",
        defaultNote = "Picked fresh flowers for you!",
        badgeColor = Color(0xFFE06D94)
    ),
    CHOCOLATE(
        label = "Chocolate",
        defaultNote = "Sweet chocolate treat for you!",
        badgeColor = Color(0xFF8D5B4C)
    ),
    TEA_COFFEE(
        label = "Tea/Coffee",
        defaultNote = "Warm drink break together!",
        badgeColor = Color(0xFFB07D56)
    ),
    BACK_TO_BACK(
        label = "Sulking",
        defaultNote = "Hmph... sitting in my corner!",
        badgeColor = Color(0xFF607D8B)
    ),
    MAKE_UP(
        label = "Make Up",
        defaultNote = "Let's make up! Peace & hugs!",
        badgeColor = Color(0xFF39A388)
    ),
    SELFIE(
        label = "Selfie",
        defaultNote = "Say cheese! Selfie time!",
        badgeColor = Color(0xFF7B61FF)
    ),
    GOOD_NIGHT_KISS(
        label = "GN Kiss",
        defaultNote = "Good night kiss! Sweet dreams!",
        badgeColor = Color(0xFF5C6BC0)
    ),
    SPARKLE(
        label = "Sparkle",
        defaultNote = "You're glowing today!",
        badgeColor = SparkleColor
    );

    companion object {
        fun fromRaw(raw: String?): ReactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GREETING
    }
}

enum class QuickWish(
    val message: String,
    val suggestedReaction: ReactionType
) {
    GOOD_NIGHT("Good night! Sweet dreams!", ReactionType.GOOD_NIGHT_KISS),
    GN_KISS("Good night kiss! Sleep tight!", ReactionType.GOOD_NIGHT_KISS),
    GOOD_LUCK("Good luck today, you got this!", ReactionType.SPARKLE),
    SAFE_TRIP("Have a safe and happy trip!", ReactionType.GREETING),
    STUDY_WELL("Good luck studying! Keep going!", ReactionType.TEA_COFFEE),
    STAY_FOCUSED("Don't forget to stay focused!", ReactionType.SPARKLE),
    DRINK_WATER("Don't forget to drink water!", ReactionType.TEA_COFFEE),

    /** Starts the celebration on both phones. */
    BIRTHDAY("Happy birthday! Have a wonderful year!", ReactionType.FLOWER)
}

enum class InteractionStatus {
    SENT,
    SEEN,
    REPLIED;

    companion object {
        fun fromRaw(raw: String?): InteractionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SENT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val petName: String = "Luna",
    val petSpecies: String = PetSpecies.GIRL.name,
    val petMood: String = PetMood.HAPPY.name,
    val friendCode: String = "",
    val avatarStyle: String? = null,
    val lastVisitorName: String? = null,
    val lastVisitorSpecies: String? = null,
    val lastReactionType: String? = null,
    val lastReactionNote: String? = null,
    /** See [Birthday.encode]. */
    val birthday: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val birthdayDate: Birthday? get() = Birthday.parse(birthday)
    val speciesEnum: PetSpecies get() = PetSpecies.fromRaw(petSpecies)
    val moodEnum: PetMood get() = PetMood.fromRaw(petMood)
    val avatarStyleObj: AvatarStyle get() = AvatarStyle.decode(avatarStyle, speciesEnum)
}

@Keep
@IgnoreExtraProperties
data class FriendCodeEntry(
    @DocumentId val code: String = "",
    val ownerUid: String = "",
    val petName: String = "Luna",
    val petSpecies: String = PetSpecies.GIRL.name,
    val ownerLabel: String = "",
    val avatarStyle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val speciesEnum: PetSpecies get() = PetSpecies.fromRaw(petSpecies)
    val avatarStyleObj: AvatarStyle get() = AvatarStyle.decode(avatarStyle, speciesEnum)
}

@Keep
@IgnoreExtraProperties
data class FriendLink(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val friendCode: String = "",
    val petName: String = "Luna",
    val petSpecies: String = PetSpecies.GIRL.name,
    val ownerLabel: String = "",
    val avatarStyle: String? = null,
    val lastAction: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val speciesEnum: PetSpecies get() = PetSpecies.fromRaw(petSpecies)
    val avatarStyleObj: AvatarStyle get() = AvatarStyle.decode(avatarStyle, speciesEnum)

    /** The friend as they look today; without a shared [home] as they looked when they were saved. */
    fun lookingLike(home: PetHome?): FriendLink = if (home == null) this else copy(
        petName = home.petName.ifBlank { petName },
        petSpecies = home.petSpecies,
        avatarStyle = home.avatarStyle
    )
}

/** What approved friends see of somebody's home. Never holds a place; the birthday only if its owner entered one. */
@Keep
@IgnoreExtraProperties
data class PetHome(
    val petName: String = "",
    val petSpecies: String = PetSpecies.GIRL.name,
    val avatarStyle: String? = null,
    /** What the character shows now, by its real name and not by [PetMood.serverName]. */
    val mood: String = PetMood.HAPPY.name,
    val weatherEffect: String = WeatherEffect.NONE.name,
    val birthday: String? = null,
    /** Minutes between UTC and the clock of this phone: tells the hour, but not the place. */
    val utcOffset: Int? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val birthdayDate: Birthday? get() = Birthday.parse(birthday)
    val speciesEnum: PetSpecies get() = PetSpecies.fromRaw(petSpecies)
    val moodEnum: PetMood get() = PetMood.fromRaw(mood)
    val weatherEnum: WeatherEffect get() = WeatherEffect.fromRaw(weatherEffect)
}

/** A friend request that waits in the inbox of the person it was sent to. */
@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val friendCode: String = "",
    val petName: String = "Luna",
    val petSpecies: String = PetSpecies.GIRL.name,
    val ownerLabel: String = "",
    val avatarStyle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val speciesEnum: PetSpecies get() = PetSpecies.fromRaw(petSpecies)
    val avatarStyleObj: AvatarStyle get() = AvatarStyle.decode(avatarStyle, speciesEnum)
}

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val petName: String = "Luna",
    val petSpecies: String = PetSpecies.GIRL.name,
    val ownerLabel: String = "",
    val avatarStyle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val speciesEnum: PetSpecies get() = PetSpecies.fromRaw(petSpecies)
    val avatarStyleObj: AvatarStyle get() = AvatarStyle.decode(avatarStyle, speciesEnum)
}

@Keep
@IgnoreExtraProperties
data class PetInteraction(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val recipientUid: String = "",
    val participantUids: List<String> = emptyList(),
    val senderPetName: String = "Luna",
    val senderPetSpecies: String = PetSpecies.GIRL.name,
    val senderOwnerLabel: String = "",
    val senderFriendCode: String = "",
    val senderAvatarStyle: String? = null,
    val senderMood: String? = null,
    val recipientPetName: String = "Leo",
    val type: String = ReactionType.GREETING.name,
    val note: String = "",
    val status: String = InteractionStatus.SENT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val senderSpeciesEnum: PetSpecies get() = PetSpecies.fromRaw(senderPetSpecies)
    val senderAvatarStyleObj: AvatarStyle get() = AvatarStyle.decode(senderAvatarStyle, senderSpeciesEnum)
    val senderMoodEnum: PetMood? get() = senderMood?.takeIf { it.isNotBlank() }?.let { PetMood.fromRaw(it) }
    val typeEnum: ReactionType get() = ReactionType.fromRaw(type)
    val statusEnum: InteractionStatus get() = InteractionStatus.fromRaw(status)
}
