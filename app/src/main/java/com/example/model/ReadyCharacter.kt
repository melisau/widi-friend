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
            eyes: EyeShape, eyeColor: EyeColor, glasses: Glasses = Glasses.NONE, frame: FrameColor = FrameColor.BLACK,
            wear: AvatarStyle.() -> AvatarStyle = { this }
        ) = ReadyCharacter(PetSpecies.GIRL, name, AvatarStyle(hair, tint, tall, cloth, skin, eyes, eyeColor, glasses, frame, necklace = Necklace.FINE).wear())

        private fun man(
            name: String, hair: Hair, tint: Tint, tall: Tall, cloth: Cloth, skin: SkinTone,
            eyes: EyeShape, eyeColor: EyeColor, beard: Beard, glasses: Glasses = Glasses.NONE, frame: FrameColor = FrameColor.BLACK,
            wear: AvatarStyle.() -> AvatarStyle = { this }
        ) = ReadyCharacter(PetSpecies.BOY, name, AvatarStyle(hair, tint, tall, cloth, skin, eyes, eyeColor, glasses, frame, beard).wear())

        private fun AvatarStyle.wearing(
            top: TopStyle, bottom: BottomStyle, bottomColor: ClothColor, shoes: ShoeStyle = ShoeStyle.SNEAKERS, shoeColor: ClothColor = ClothColor.USUAL
        ) = copy(top = top, bottom = bottom, bottomColor = bottomColor, shoes = shoes, shoeColor = shoeColor)

        private fun usual(species: PetSpecies) = ReadyCharacter(species, species.defaultName, AvatarStyle.defaultFor(species))

        val women: List<ReadyCharacter> = listOf(
            usual(PetSpecies.GIRL),
            woman("Defne", Hair.HALFWAVE, Tint.BROWN, Tall.MEDIUM, Cloth.WHITE, SkinTone.LIGHT, EyeShape.SMILING, EyeColor.BROWN) {
                wearing(TopStyle.BLOUSE, BottomStyle.TROUSERS, ClothColor.NAVY, ShoeStyle.FLATS, ClothColor.BROWN)
                    .copy(figure = Figure.ADULT, bag = Bag.BEIGE, carried = Carried.CUP_PHONE)
            },
            woman("Selin", Hair.SIDEBOB, Tint.BROWN, Tall.MEDIUM, Cloth.WHITE, SkinTone.LIGHT, EyeShape.ALMOND, EyeColor.HAZEL) {
                wearing(TopStyle.KNIT, BottomStyle.TROUSERS, ClothColor.NAVY, ShoeStyle.FLATS, ClothColor.BROWN)
                    .copy(figure = Figure.ADULT, bag = Bag.BEIGE, lipstick = Lipstick.ROSE, carried = Carried.CUP_PHONE, bracelet = Bracelet.BANGLE, jewelColor = JewelColor.SILVER)
            },
            woman("Ada", Hair.SIDEBOB, Tint.BROWN, Tall.SHORT, Cloth.WHITE, SkinTone.LIGHT, EyeShape.BIG, EyeColor.HAZEL) {
                wearing(TopStyle.KNIT, BottomStyle.TROUSERS, ClothColor.NAVY, ShoeStyle.FLATS, ClothColor.PINK)
                    .copy(carried = Carried.MUG_PHONE, bracelet = Bracelet.BANGLE, jewelColor = JewelColor.SILVER)
            },
            woman("Zeynep", Hair.MIDWAVE, Tint.DARK_BROWN, Tall.MEDIUM, Cloth.BLUSH, SkinTone.LIGHT, EyeShape.ALMOND, EyeColor.OLIVE) {
                wearing(TopStyle.SWEATER, BottomStyle.TROUSERS, ClothColor.NAVY, ShoeStyle.FLATS, ClothColor.NAVY)
                    .copy(figure = Figure.ADULT, bag = Bag.ACROSS_BROWN, lipstick = Lipstick.PEACH, carried = Carried.CUP_PHONE, necklace = Necklace.NONE)
            },
            woman("Duru", Hair.MIDWAVE, Tint.DARK_BROWN, Tall.SHORT, Cloth.BLUSH, SkinTone.LIGHT, EyeShape.BIG, EyeColor.OLIVE) {
                wearing(TopStyle.SWEATER, BottomStyle.JEANS, ClothColor.NAVY, ShoeStyle.HIGH_TOPS, ClothColor.PINK)
                    .copy(carried = Carried.MUG, necklace = Necklace.NONE)
            },
            woman("Lila", Hair.SPACEBUN, Tint.BROWN, Tall.SHORT, Cloth.WHITE, SkinTone.LIGHT, EyeShape.SMILING, EyeColor.BROWN) {
                wearing(TopStyle.CLASSIC, BottomStyle.TROUSERS, ClothColor.USUAL, ShoeStyle.FLATS, ClothColor.PINK)
                    .copy(carried = Carried.MUG_PHONE)
            },
            woman("Ela", Hair.BUN, Tint.CARAMEL, Tall.MEDIUM, Cloth.SAGE, SkinTone.LIGHT, EyeShape.ALMOND, EyeColor.GREEN, Glasses.ROUND, FrameColor.GOLD) {
                wearing(TopStyle.TURTLENECK, BottomStyle.SKIRT, ClothColor.BROWN, ShoeStyle.BOOTS, ClothColor.BROWN)
                    .copy(necklace = Necklace.CHAIN, ring = Ring.BAND)
            },
            woman("Mira", Hair.BANGS, Tint.BLACK, Tall.SHORT, Cloth.LAVENDER, SkinTone.FAIR, EyeShape.CAT, EyeColor.BLACK) {
                wearing(TopStyle.HOODIE, BottomStyle.SHORTS, ClothColor.BLACK, ShoeStyle.HIGH_TOPS, ClothColor.BLACK)
                    .copy(hairExtra = HairExtra.CAT_EARS, extraColor = ExtraColor.BLACK, necklace = Necklace.NONE)
            },
            woman("Nora", Hair.AFRO, Tint.DARK_BROWN, Tall.TALL, Cloth.MUSTARD, SkinTone.DEEP, EyeShape.BIG, EyeColor.BROWN) {
                wearing(TopStyle.DRESS, BottomStyle.TROUSERS, ClothColor.USUAL, ShoeStyle.FLATS, ClothColor.RED)
                    .copy(hairExtra = HairExtra.BAND, extraColor = ExtraColor.GOLD, necklace = Necklace.PEARLS, bracelet = Bracelet.DOUBLE)
            },
            woman("Alev", Hair.BRAIDS, Tint.GINGER, Tall.SHORT, Cloth.SKY, SkinTone.FAIR, EyeShape.BIG, EyeColor.BLUE) {
                wearing(TopStyle.OVERALLS, BottomStyle.JEANS, ClothColor.DENIM, ShoeStyle.HIGH_TOPS, ClothColor.RED)
                    .copy(hairExtra = HairExtra.FLOWERS, necklace = Necklace.NONE)
            },
            woman("Suna", Hair.BOB, Tint.BURGUNDY, Tall.MEDIUM, Cloth.CHARCOAL, SkinTone.MEDIUM, EyeShape.CAT, EyeColor.HAZEL, Glasses.CAT, FrameColor.RED) {
                wearing(TopStyle.SHIRT, BottomStyle.WIDE, ClothColor.BEIGE, ShoeStyle.FLATS, ClothColor.BLACK)
                    .copy(necklace = Necklace.NONE, ring = Ring.STONE, bracelet = Bracelet.WATCH)
            },
            woman("Pera", Hair.PIXIE, Tint.BLONDE, Tall.TALL, Cloth.ROSE, SkinTone.LIGHT, EyeShape.ROUND, EyeColor.GRAY) {
                wearing(TopStyle.JACKET, BottomStyle.JEANS, ClothColor.DENIM, ShoeStyle.BOOTS, ClothColor.BLACK)
                    .copy(hairExtra = HairExtra.CLIP, extraColor = ExtraColor.RED, necklace = Necklace.HEART)
            },
            woman("Yuki", Hair.BUNS, Tint.PINK, Tall.SHORT, Cloth.WHITE, SkinTone.FAIR, EyeShape.SMILING, EyeColor.BROWN) {
                wearing(TopStyle.HEART, BottomStyle.SKIRT, ClothColor.PINK, ShoeStyle.SLIPPERS, ClothColor.PINK)
            },
            woman("Derya", Hair.WAVY, Tint.BLUE, Tall.MEDIUM, Cloth.GRAY, SkinTone.TAN, EyeShape.SLEEPY, EyeColor.HAZEL) {
                wearing(TopStyle.STRIPED, BottomStyle.WIDE, ClothColor.NAVY, ShoeStyle.SNEAKERS, ClothColor.WHITE)
                    .copy(hairExtra = HairExtra.BOW, extraColor = ExtraColor.WHITE, necklace = Necklace.CHOKER, jewelColor = JewelColor.BLACK)
            }
        )

        val men: List<ReadyCharacter> = listOf(
            usual(PetSpecies.BOY),
            man("Mert", Hair.COMBED, Tint.BROWN, Tall.MEDIUM, Cloth.WHITE, SkinTone.LIGHT, EyeShape.ROUND, EyeColor.BROWN, Beard.STUBBLE) {
                wearing(TopStyle.OVERSHIRT, BottomStyle.TROUSERS, ClothColor.NAVY, ShoeStyle.SNEAKERS, ClothColor.BROWN)
                    .copy(figure = Figure.ADULT, bag = Bag.BEIGE, carried = Carried.CUP_PHONE)
            },
            man("Ozan", Hair.FLOW, Tint.BROWN, Tall.MEDIUM, Cloth.SAGE, SkinTone.LIGHT, EyeShape.ROUND, EyeColor.BROWN, Beard.NONE) {
                wearing(TopStyle.OVERSHIRT, BottomStyle.TROUSERS, ClothColor.BEIGE, ShoeStyle.SNEAKERS, ClothColor.BROWN)
                    .copy(figure = Figure.ADULT, bag = Bag.BROWN, carried = Carried.CUP_PHONE)
            },
            man("Umut", Hair.TOUSLED, Tint.BROWN, Tall.SHORT, Cloth.WHITE, SkinTone.LIGHT, EyeShape.ROUND, EyeColor.BROWN, Beard.NONE) {
                wearing(TopStyle.CLASSIC, BottomStyle.JEANS, ClothColor.NAVY, ShoeStyle.SNEAKERS, ClothColor.BROWN)
                    .copy(carried = Carried.MUG_PHONE)
            },
            man("Can", Hair.QUIFF, Tint.BLACK, Tall.TALL, Cloth.SKY, SkinTone.MEDIUM, EyeShape.ALMOND, EyeColor.BROWN, Beard.FULL) {
                wearing(TopStyle.JACKET, BottomStyle.JEANS, ClothColor.DENIM, ShoeStyle.BOOTS, ClothColor.BROWN)
            },
            man("Arda", Hair.PARTED, Tint.CARAMEL, Tall.MEDIUM, Cloth.SAGE, SkinTone.LIGHT, EyeShape.ROUND, EyeColor.GREEN, Beard.NONE, Glasses.SQUARE) {
                wearing(TopStyle.SHIRT, BottomStyle.TROUSERS, ClothColor.BEIGE, ShoeStyle.SNEAKERS, ClothColor.WHITE)
            },
            man("Malik", Hair.BUZZ, Tint.BLACK, Tall.TALL, Cloth.MUSTARD, SkinTone.DEEP, EyeShape.ROUND, EyeColor.BLACK, Beard.GOATEE) {
                wearing(TopStyle.JERSEY, BottomStyle.SHORTS, ClothColor.NAVY, ShoeStyle.HIGH_TOPS, ClothColor.WHITE)
                    .copy(necklace = Necklace.CHAIN, bracelet = Bracelet.WATCH)
            },
            man("Deniz", Hair.CURLY, Tint.GINGER, Tall.SHORT, Cloth.CHARCOAL, SkinTone.FAIR, EyeShape.BIG, EyeColor.BLUE, Beard.NONE) {
                wearing(TopStyle.HOODIE, BottomStyle.JOGGERS, ClothColor.BLACK, ShoeStyle.SNEAKERS, ClothColor.YELLOW)
            },
            man("Baran", Hair.BUN, Tint.BROWN, Tall.TALL, Cloth.GRAY, SkinTone.TAN, EyeShape.SLEEPY, EyeColor.HAZEL, Beard.FULL) {
                wearing(TopStyle.TURTLENECK, BottomStyle.TROUSERS, ClothColor.OLIVE, ShoeStyle.BOOTS, ClothColor.BROWN)
            },
            man("Kemal", Hair.SHORT, Tint.SILVER, Tall.MEDIUM, Cloth.LAVENDER, SkinTone.LIGHT, EyeShape.SMILING, EyeColor.GRAY, Beard.MUSTACHE, Glasses.ROUND, FrameColor.BROWN) {
                wearing(TopStyle.SHIRT, BottomStyle.TROUSERS, ClothColor.BROWN, ShoeStyle.SLIPPERS, ClothColor.BROWN)
            },
            man("Kai", Hair.SPIKY, Tint.MINT, Tall.SHORT, Cloth.WHITE, SkinTone.LIGHT, EyeShape.CAT, EyeColor.GRAY, Beard.NONE) {
                wearing(TopStyle.STRIPED, BottomStyle.SHORTS, ClothColor.DENIM, ShoeStyle.HIGH_TOPS, ClothColor.RED)
                    .copy(bracelet = Bracelet.BEADS, jewelColor = JewelColor.BLACK)
            },
            man("Efe", Hair.AFRO, Tint.DARK_BROWN, Tall.MEDIUM, Cloth.ROSE, SkinTone.TAN, EyeShape.ROUND, EyeColor.BROWN, Beard.STUBBLE, Glasses.SUN) {
                wearing(TopStyle.TEE, BottomStyle.WIDE, ClothColor.WHITE, ShoeStyle.SNEAKERS, ClothColor.BLACK)
            }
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
