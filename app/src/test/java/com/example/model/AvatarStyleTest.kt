package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AvatarStyleTest {

    @Test
    fun `every part of a look survives saving`() {
        val looks = HairStyle.entries.map { AvatarStyle(hairStyle = it) } + HairColor.entries.map { AvatarStyle(hairColor = it) } +
            EyeShape.entries.map { AvatarStyle(eyeShape = it) } + EyeColor.entries.map { AvatarStyle(eyeColor = it) } +
            Glasses.entries.map { AvatarStyle(glasses = it) } + FrameColor.entries.map { AvatarStyle(frameColor = it) } +
            Beard.entries.map { AvatarStyle(beard = it) } +
            TopStyle.entries.map { AvatarStyle(top = it) } + BottomStyle.entries.map { AvatarStyle(bottom = it) } + ShoeStyle.entries.map { AvatarStyle(shoes = it) } +
            ClothColor.entries.map { AvatarStyle(bottomColor = it) } + ClothColor.entries.map { AvatarStyle(shoeColor = it) } +
            HairExtra.entries.map { AvatarStyle(hairExtra = it) } + ExtraColor.entries.map { AvatarStyle(extraColor = it) } +
            Necklace.entries.map { AvatarStyle(necklace = it) } + Ring.entries.map { AvatarStyle(ring = it) } +
            Bracelet.entries.map { AvatarStyle(bracelet = it) } + JewelColor.entries.map { AvatarStyle(jewelColor = it) } + Figure.entries.map { AvatarStyle(figure = it) } + Bag.entries.map { AvatarStyle(bag = it) } +
            Lipstick.entries.map { AvatarStyle(lipstick = it) } + Carried.entries.map { AvatarStyle(carried = it) } + OutfitColor.entries.map { AvatarStyle(outfitColor = it) } + ReadyCharacter.all.map { it.style }
        for (look in looks) for (species in listOf(PetSpecies.GIRL, PetSpecies.BOY)) {
            assertEquals(look, AvatarStyle.decode(look.encode(), species))
        }
    }

    @Test
    fun `looks saved before faces could be changed stay as they were`() {
        val woman = AvatarStyle.decode("CURLY|PINK|SHORT|SKY|TAN|2", PetSpecies.GIRL)
        assertEquals(AvatarStyle(HairStyle.CURLY, HairColor.PINK, HeightType.SHORT, OutfitColor.SKY, SkinTone.TAN, necklace = Necklace.FINE), woman)
        // Every woman had a fine necklace and every man had stubble
        assertEquals(woman.copy(necklace = Necklace.NONE, beard = Beard.STUBBLE), AvatarStyle.decode("CURLY|PINK|SHORT|SKY|TAN|2", PetSpecies.BOY))
    }

    @Test
    fun `looks saved before clothes could be chosen stay as they were`() {
        val woman = AvatarStyle.decode("BOB|PINK|SHORT|SKY|TAN|2|C|BL|R|GO|N", PetSpecies.GIRL)
        assertEquals(
            AvatarStyle(HairStyle.BOB, HairColor.PINK, HeightType.SHORT, OutfitColor.SKY, SkinTone.TAN, EyeShape.CAT, EyeColor.BLUE, Glasses.ROUND, FrameColor.GOLD, necklace = Necklace.FINE),
            woman
        )
    }

    @Test
    fun `parts that this version does not know fall back`() {
        assertEquals(AvatarStyle.defaultFor(PetSpecies.GIRL).copy(hairColor = HairColor.BLUE), AvatarStyle.decode("SOMENEW|BLUE|MEDIUM|WHITE|LIGHT|2|?|??|?|??|?|?????|??????|NEW", PetSpecies.GIRL))
    }

    /** firestore.rules refuse a longer one, and the app would cut it. */
    @Test
    fun `the longest look fits into 80 characters`() {
        fun longest(names: List<String>) = names.maxOf { it.length }
        val length = longest(HairStyle.entries.map { it.name }) + longest(HairColor.entries.map { it.name }) +
            longest(HeightType.entries.map { it.name }) + longest(OutfitColor.entries.map { it.name }) + longest(SkinTone.entries.map { it.name }) + 1 +
            longest(EyeShape.entries.map { it.code }) + longest(EyeColor.entries.map { it.code }) + longest(Glasses.entries.map { it.code }) +
            longest(FrameColor.entries.map { it.code }) + longest(Beard.entries.map { it.code }) + 6 + 9 + 12
        assertTrue("$length", length <= 80)
    }

    @Test
    fun `codes and ready characters are unique`() {
        val codes = listOf(EyeShape.entries.map { it.code }, EyeColor.entries.map { it.code }, Glasses.entries.map { it.code }, FrameColor.entries.map { it.code }, Beard.entries.map { it.code }) +
            listOf(
                TopStyle.entries.map { it.code }, BottomStyle.entries.map { it.code }, ShoeStyle.entries.map { it.code }, ClothColor.entries.map { it.code },
                HairExtra.entries.map { it.code }, ExtraColor.entries.map { it.code }, Necklace.entries.map { it.code }, Ring.entries.map { it.code },
                Bracelet.entries.map { it.code }, JewelColor.entries.map { it.code }, Figure.entries.map { it.code }, Bag.entries.map { it.code }, Lipstick.entries.map { it.code }, Carried.entries.map { it.code }
            ).map { codes -> codes.map(Char::toString) }
        codes.forEach { assertEquals(it, it.distinct()) }
        assertEquals(ReadyCharacter.all.size, ReadyCharacter.all.map { it.key }.toSet().size)
        assertEquals((ReadyCharacter.women + ReadyCharacter.men).size, (ReadyCharacter.women + ReadyCharacter.men).map { it.style }.toSet().size)
    }

    @Test
    fun `a name that somebody saved is not replaced`() {
        assertTrue(ReadyCharacter.isOwnName("Luna", saved = "Luna"))
        assertTrue(ReadyCharacter.isOwnName("Deniz", saved = "Luna"))
        assertFalse(ReadyCharacter.isOwnName("Deniz", saved = "Deniz"))
        assertFalse(ReadyCharacter.isOwnName("Rex", saved = "Luna"))
    }
}
