package com.example.model

import com.example.model.HairStyle as Hair
import com.example.model.HairColor as Tint
import com.example.model.HeightType as Tall
import com.example.model.OutfitColor as Cloth

/** Characters to start from. Every part of them can be changed afterwards. */
data class ReadyCharacter(val species: PetSpecies, val name: String, val style: AvatarStyle) {
    /** Tells the characters apart in lists and tests. */
    val key: String = if (name == species.defaultName) species.name.lowercase() else name.lowercase()

    companion object {
        private fun woman(
            name: String, hair: Hair, tint: Tint, tall: Tall, cloth: Cloth, skin: SkinTone,
            eyes: EyeShape, eyeColor: EyeColor, glasses: Glasses = Glasses.NONE, frame: FrameColor = FrameColor.BLACK
        ) = ReadyCharacter(PetSpecies.GIRL, name, AvatarStyle(hair, tint, tall, cloth, skin, eyes, eyeColor, glasses, frame))

        private fun man(
            name: String, hair: Hair, tint: Tint, tall: Tall, cloth: Cloth, skin: SkinTone,
            eyes: EyeShape, eyeColor: EyeColor, beard: Beard, glasses: Glasses = Glasses.NONE, frame: FrameColor = FrameColor.BLACK
        ) = ReadyCharacter(PetSpecies.BOY, name, AvatarStyle(hair, tint, tall, cloth, skin, eyes, eyeColor, glasses, frame, beard))

        private fun usual(species: PetSpecies) = ReadyCharacter(species, species.defaultName, AvatarStyle.defaultFor(species))

        val women: List<ReadyCharacter> = listOf(
            usual(PetSpecies.GIRL),
            woman("Ela", Hair.BUN, Tint.CARAMEL, Tall.MEDIUM, Cloth.SAGE, SkinTone.LIGHT, EyeShape.ALMOND, EyeColor.GREEN, Glasses.ROUND, FrameColor.GOLD),
            woman("Mira", Hair.BANGS, Tint.BLACK, Tall.SHORT, Cloth.LAVENDER, SkinTone.FAIR, EyeShape.CAT, EyeColor.BLACK),
            woman("Nora", Hair.AFRO, Tint.DARK_BROWN, Tall.TALL, Cloth.MUSTARD, SkinTone.DEEP, EyeShape.BIG, EyeColor.BROWN),
            woman("Alev", Hair.BRAIDS, Tint.GINGER, Tall.SHORT, Cloth.SKY, SkinTone.FAIR, EyeShape.BIG, EyeColor.BLUE),
            woman("Suna", Hair.BOB, Tint.BURGUNDY, Tall.MEDIUM, Cloth.CHARCOAL, SkinTone.MEDIUM, EyeShape.CAT, EyeColor.HAZEL, Glasses.CAT, FrameColor.RED),
            woman("Pera", Hair.PIXIE, Tint.BLONDE, Tall.TALL, Cloth.ROSE, SkinTone.LIGHT, EyeShape.ROUND, EyeColor.GRAY),
            woman("Yuki", Hair.BUNS, Tint.PINK, Tall.SHORT, Cloth.WHITE, SkinTone.FAIR, EyeShape.SMILING, EyeColor.BROWN),
            woman("Derya", Hair.WAVY, Tint.BLUE, Tall.MEDIUM, Cloth.GRAY, SkinTone.TAN, EyeShape.SLEEPY, EyeColor.HAZEL)
        )

        val men: List<ReadyCharacter> = listOf(
            usual(PetSpecies.BOY),
            man("Can", Hair.QUIFF, Tint.BLACK, Tall.TALL, Cloth.SKY, SkinTone.MEDIUM, EyeShape.ALMOND, EyeColor.BROWN, Beard.FULL),
            man("Arda", Hair.PARTED, Tint.CARAMEL, Tall.MEDIUM, Cloth.SAGE, SkinTone.LIGHT, EyeShape.ROUND, EyeColor.GREEN, Beard.NONE, Glasses.SQUARE),
            man("Malik", Hair.BUZZ, Tint.BLACK, Tall.TALL, Cloth.MUSTARD, SkinTone.DEEP, EyeShape.ROUND, EyeColor.BLACK, Beard.GOATEE),
            man("Deniz", Hair.CURLY, Tint.GINGER, Tall.SHORT, Cloth.CHARCOAL, SkinTone.FAIR, EyeShape.BIG, EyeColor.BLUE, Beard.NONE),
            man("Baran", Hair.BUN, Tint.BROWN, Tall.TALL, Cloth.GRAY, SkinTone.TAN, EyeShape.SLEEPY, EyeColor.HAZEL, Beard.FULL),
            man("Kemal", Hair.SHORT, Tint.SILVER, Tall.MEDIUM, Cloth.LAVENDER, SkinTone.LIGHT, EyeShape.SMILING, EyeColor.GRAY, Beard.MUSTACHE, Glasses.ROUND, FrameColor.BROWN),
            man("Kai", Hair.SPIKY, Tint.MINT, Tall.SHORT, Cloth.WHITE, SkinTone.LIGHT, EyeShape.CAT, EyeColor.GRAY, Beard.NONE),
            man("Efe", Hair.AFRO, Tint.DARK_BROWN, Tall.MEDIUM, Cloth.ROSE, SkinTone.TAN, EyeShape.ROUND, EyeColor.BROWN, Beard.STUBBLE, Glasses.SUN)
        )

        val animals: List<ReadyCharacter> = PetSpecies.entries.filter { !it.isHuman }.map(::usual)

        val all: List<ReadyCharacter> = women + men + animals

        /**
         * Whether [name] came with a character, so that the next character may bring its own. A person
         * can really be called Deniz: a [saved] name is only taken for ours if it is one of the first names.
         */
        fun isOwnName(name: String, saved: String): Boolean = name.isBlank() ||
            PetSpecies.entries.any { it.defaultName.equals(name, ignoreCase = true) } ||
            (name != saved && all.any { it.name.equals(name, ignoreCase = true) })
    }
}
