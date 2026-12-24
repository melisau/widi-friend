package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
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
    val tagline: String,
    @DrawableRes val drawableRes: Int,
    val backdropColor: Color,
    val accentColor: Color,
    val isHuman: Boolean = false
) {
    GIRL(
        defaultName = "Luna",
        tagline = "Custom Woman Chibi",
        drawableRes = R.drawable.img_pet_mochi,
        backdropColor = Color(0xFFFFEAF0),
        accentColor = Color(0xFFD9647E),
        isHuman = true
    ),
    BOY(
        defaultName = "Leo",
        tagline = "Custom Man Chibi",
        drawableRes = R.drawable.img_pet_boba,
        backdropColor = Color(0xFFFFF3DC),
        accentColor = Color(0xFFD99A3B),
        isHuman = true
    ),
    MOCHI(
        defaultName = "Mochi",
        tagline = "Sunny Shiba-Bunny",
        drawableRes = R.drawable.img_pet_mochi,
        backdropColor = MochiBackdrop,
        accentColor = Color(0xFFFF8552)
    ),
    PIP(
        defaultName = "Pip",
        tagline = "Dewy Frog Sprite",
        drawableRes = R.drawable.img_pet_pip,
        backdropColor = PipBackdrop,
        accentColor = Color(0xFF2EC4B6)
    ),
    BOBA(
        defaultName = "Boba",
        tagline = "Cozy Bear-Cat",
        drawableRes = R.drawable.img_pet_boba,
        backdropColor = BobaBackdrop,
        accentColor = Color(0xFFD96B43)
    ),
    LULU(
        defaultName = "Lulu",
        tagline = "Starry Owl-Fox",
        drawableRes = R.drawable.img_pet_lulu,
        backdropColor = LuluBackdrop,
        accentColor = Color(0xFF8B5CF6)
    );

    companion object {
        fun fromRaw(raw: String?): PetSpecies =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GIRL
    }
}

// --- Customizable Human Chibi Attributes ---

enum class HairStyle(val label: String) {
    WAVY("Wavy"),
    LONG("Long"),
    BOB("Bob"),
    PONYTAIL("Ponytail"),
    MESSY("Messy"),
    SHORT("Short"),
    CURLY("Curly"),
    SPIKY("Spiky"),
    SWEPT("Swept back");

    companion object {
        fun fromRaw(raw: String?, fallback: HairStyle = WAVY): HairStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }
}

enum class HairColor(val label: String, val hex: Int, val highlightHex: Int, val shadowHex: Int) {
    BROWN("Brown", android.graphics.Color.parseColor("#5C3D2E"), android.graphics.Color.parseColor("#8C624C"), android.graphics.Color.parseColor("#3B241A")),
    BLACK("Black", android.graphics.Color.parseColor("#2A2630"), android.graphics.Color.parseColor("#524B5C"), android.graphics.Color.parseColor("#16131A")),
    BLONDE("Blonde", android.graphics.Color.parseColor("#E3B962"), android.graphics.Color.parseColor("#FFE299"), android.graphics.Color.parseColor("#B58936")),
    AUBURN("Auburn", android.graphics.Color.parseColor("#9E4630"), android.graphics.Color.parseColor("#CC6F56"), android.graphics.Color.parseColor("#6B2B1C")),
    PINK("Rose", android.graphics.Color.parseColor("#D97A9D"), android.graphics.Color.parseColor("#F5B0CA"), android.graphics.Color.parseColor("#A34C6C")),
    SILVER("Silver", android.graphics.Color.parseColor("#A6AAB8"), android.graphics.Color.parseColor("#D8DCE6"), android.graphics.Color.parseColor("#737887")),
    DARK_BROWN("Dark brown", android.graphics.Color.parseColor("#40291F"), android.graphics.Color.parseColor("#74503E"), android.graphics.Color.parseColor("#261712"));

    companion object {
        fun fromRaw(raw: String?): HairColor =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BROWN
    }
}

enum class HeightType(val label: String, val heightScale: Float, val widthScale: Float) {
    SHORT("Petite", 0.90f, 1.04f),
    MEDIUM("Average", 1.00f, 1.00f),
    TALL("Tall", 1.13f, 0.94f);

    companion object {
        fun fromRaw(raw: String?): HeightType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class OutfitColor(val label: String, val hex: Int, val darkHex: Int, val lightHex: Int) {
    ROSE("Rose", android.graphics.Color.parseColor("#C96B7B"), android.graphics.Color.parseColor("#964554"), android.graphics.Color.parseColor("#E396A3")),
    MUSTARD("Mustard", android.graphics.Color.parseColor("#E2AD4D"), android.graphics.Color.parseColor("#B37F25"), android.graphics.Color.parseColor("#F5CE7E")),
    SKY("Sky", android.graphics.Color.parseColor("#6AA8DE"), android.graphics.Color.parseColor("#4277A8"), android.graphics.Color.parseColor("#9FC9F0")),
    SAGE("Sage", android.graphics.Color.parseColor("#6CB599"), android.graphics.Color.parseColor("#42826A"), android.graphics.Color.parseColor("#9ED4BF")),
    LAVENDER("Lilac", android.graphics.Color.parseColor("#A68AE0"), android.graphics.Color.parseColor("#7458B0"), android.graphics.Color.parseColor("#CAB6F5")),
    CHARCOAL("Slate", android.graphics.Color.parseColor("#545666"), android.graphics.Color.parseColor("#333540"), android.graphics.Color.parseColor("#7B7E91")),
    WHITE("White", android.graphics.Color.parseColor("#F4EFE7"), android.graphics.Color.parseColor("#CFC6BA"), android.graphics.Color.parseColor("#FFFFFF")),
    GRAY("Gray", android.graphics.Color.parseColor("#9DA0A8"), android.graphics.Color.parseColor("#71747D"), android.graphics.Color.parseColor("#C3C5CB"));

    companion object {
        fun fromRaw(raw: String?): OutfitColor =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ROSE
    }
}

enum class SkinTone(val label: String, val lightHex: Int, val midHex: Int, val darkHex: Int) {
    FAIR("Fair", android.graphics.Color.parseColor("#FFF4EB"), android.graphics.Color.parseColor("#FCE2CE"), android.graphics.Color.parseColor("#E8C0A5")),
    LIGHT("Light", android.graphics.Color.parseColor("#FFECDC"), android.graphics.Color.parseColor("#F5D0B5"), android.graphics.Color.parseColor("#D9A886")),
    MEDIUM("Warm", android.graphics.Color.parseColor("#F2CCB0"), android.graphics.Color.parseColor("#DFAB87"), android.graphics.Color.parseColor("#BA825E")),
    TAN("Tan", android.graphics.Color.parseColor("#D9A884"), android.graphics.Color.parseColor("#C28B64"), android.graphics.Color.parseColor("#9C6844")),
    DEEP("Deep", android.graphics.Color.parseColor("#9E6D4E"), android.graphics.Color.parseColor("#825236"), android.graphics.Color.parseColor("#5C3620"));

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
    val skinTone: SkinTone = SkinTone.LIGHT
) {
    /** The trailing "2" marks styles saved since the current default looks; older apps ignore it. */
    fun encode(): String =
        "${hairStyle.name}|${hairColor.name}|${height.name}|${outfitColor.name}|${skinTone.name}|2"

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
                skinTone = SkinTone.LIGHT
            )
            else -> AvatarStyle(
                hairStyle = HairStyle.LONG,
                hairColor = HairColor.DARK_BROWN,
                height = HeightType.MEDIUM,
                outfitColor = OutfitColor.WHITE,
                skinTone = SkinTone.LIGHT
            )
        }

        fun decode(raw: String?, species: PetSpecies): AvatarStyle {
            if (raw.isNullOrBlank() || raw == OLD_BOY_DEFAULT || raw == OLD_GIRL_DEFAULT) return defaultFor(species)
            val parts = raw.split("|")
            if (parts.size < 5) return defaultFor(species)
            val def = defaultFor(species)
            return AvatarStyle(
                hairStyle = HairStyle.fromRaw(parts[0], def.hairStyle),
                hairColor = HairColor.fromRaw(parts[1]),
                height = HeightType.fromRaw(parts[2]),
                outfitColor = OutfitColor.fromRaw(parts[3]),
                skinTone = SkinTone.fromRaw(parts[4])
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

    /** Follows the name of the character. */
    val status: String get() = when (this) {
        WORKING -> "is busy working"
        DANCING -> "is singing and dancing"
        WAKING -> "just woke up"
        else -> "is feeling ${label.lowercase()}"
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
    val verb: String,
    val defaultNote: String,
    val badgeColor: Color
) {
    GREETING(
        label = "Greet",
        verb = "waved hello!",
        defaultNote = "Hii! Thinking of you!",
        badgeColor = GreetingColor
    ),
    KISS(
        label = "Kiss",
        verb = "blew a kiss!",
        defaultNote = "Mwah! Big kiss for you!",
        badgeColor = KissColor
    ),
    ANGRY(
        label = "Angry",
        verb = "got super grumpy!",
        defaultNote = "Hmph! Pay attention to me!",
        badgeColor = AngryColor
    ),
    VISIT(
        label = "Knock",
        verb = "knocked on your screen!",
        defaultNote = "Knock knock! Open up!",
        badgeColor = VisitColor
    ),
    HUG(
        label = "Hug",
        verb = "came to hug you!",
        defaultNote = "I'm here! Big warm hug!",
        badgeColor = HugColor
    ),
    SIT(
        label = "Sit",
        verb = "sat down with you!",
        defaultNote = "Came to sit beside you!",
        badgeColor = Color(0xFF4A90D9)
    ),
    FLOWER(
        label = "Flowers",
        verb = "brought you flowers!",
        defaultNote = "Picked fresh flowers for you!",
        badgeColor = Color(0xFFE06D94)
    ),
    CHOCOLATE(
        label = "Chocolate",
        verb = "brought you chocolate!",
        defaultNote = "Sweet chocolate treat for you!",
        badgeColor = Color(0xFF8D5B4C)
    ),
    TEA_COFFEE(
        label = "Tea/Coffee",
        verb = "brought tea & coffee!",
        defaultNote = "Warm drink break together!",
        badgeColor = Color(0xFFB07D56)
    ),
    BACK_TO_BACK(
        label = "Sulking",
        verb = "is sitting back-to-back!",
        defaultNote = "Hmph... sitting in my corner!",
        badgeColor = Color(0xFF607D8B)
    ),
    MAKE_UP(
        label = "Make Up",
        verb = "came to make up!",
        defaultNote = "Let's make up! Peace & hugs!",
        badgeColor = Color(0xFF39A388)
    ),
    SELFIE(
        label = "Selfie",
        verb = "took a selfie with you!",
        defaultNote = "Say cheese! Selfie time!",
        badgeColor = Color(0xFF7B61FF)
    ),
    GOOD_NIGHT_KISS(
        label = "GN Kiss",
        verb = "sent a good night kiss!",
        defaultNote = "Good night kiss! Sweet dreams!",
        badgeColor = Color(0xFF5C6BC0)
    ),
    SPARKLE(
        label = "Sparkle",
        verb = "sent happy sparkles!",
        defaultNote = "You're glowing today!",
        badgeColor = SparkleColor
    );

    companion object {
        fun fromRaw(raw: String?): ReactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GREETING
    }
}

enum class QuickWish(
    val label: String,
    val message: String,
    val suggestedReaction: ReactionType
) {
    GOOD_NIGHT("Good night", "Good night! Sweet dreams!", ReactionType.GOOD_NIGHT_KISS),
    GN_KISS("GN Kiss", "Good night kiss! Sleep tight!", ReactionType.GOOD_NIGHT_KISS),
    GOOD_LUCK("Good luck", "Good luck today, you got this!", ReactionType.SPARKLE),
    SAFE_TRIP("Safe trip", "Have a safe and happy trip!", ReactionType.GREETING),
    STUDY_WELL("Study well", "Good luck studying! Keep going!", ReactionType.TEA_COFFEE),
    STAY_FOCUSED("Stay focused", "Don't forget to stay focused!", ReactionType.SPARKLE),
    DRINK_WATER("Drink water", "Don't forget to drink water!", ReactionType.TEA_COFFEE)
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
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

/** What approved friends see of somebody's home. Never holds a place or anything else private. */
@Keep
@IgnoreExtraProperties
data class PetHome(
    val petName: String = "",
    val petSpecies: String = PetSpecies.GIRL.name,
    val avatarStyle: String? = null,
    /** What the character shows now, by its real name and not by [PetMood.serverName]. */
    val mood: String = PetMood.HAPPY.name,
    val weatherEffect: String = WeatherEffect.NONE.name,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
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
