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
            Beard.entries.map { AvatarStyle(beard = it) } + ReadyCharacter.all.map { it.style }
        for (look in looks) for (species in listOf(PetSpecies.GIRL, PetSpecies.BOY)) {
            assertEquals(look, AvatarStyle.decode(look.encode(), species))
        }
    }

    @Test
    fun `looks saved before faces could be changed stay as they were`() {
        val woman = AvatarStyle.decode("CURLY|PINK|SHORT|SKY|TAN|2", PetSpecies.GIRL)
        assertEquals(AvatarStyle(HairStyle.CURLY, HairColor.PINK, HeightType.SHORT, OutfitColor.SKY, SkinTone.TAN), woman)
        // Every man had stubble
        assertEquals(woman.copy(beard = Beard.STUBBLE), AvatarStyle.decode("CURLY|PINK|SHORT|SKY|TAN|2", PetSpecies.BOY))
    }

    @Test
    fun `parts that this version does not know fall back`() {
        assertEquals(AvatarStyle.defaultFor(PetSpecies.GIRL).copy(hairColor = HairColor.BLUE), AvatarStyle.decode("MOHAWK|BLUE|MEDIUM|WHITE|LIGHT|2|X|XX|X|XX|X|NEW", PetSpecies.GIRL))
    }

    /** firestore.rules refuse a longer one, and the app would cut it. */
    @Test
    fun `the longest look fits into 80 characters`() {
        fun longest(names: List<String>) = names.maxOf { it.length }
        val length = longest(HairStyle.entries.map { it.name }) + longest(HairColor.entries.map { it.name }) +
            longest(HeightType.entries.map { it.name }) + longest(OutfitColor.entries.map { it.name }) + longest(SkinTone.entries.map { it.name }) + 1 +
            longest(EyeShape.entries.map { it.code }) + longest(EyeColor.entries.map { it.code }) + longest(Glasses.entries.map { it.code }) +
            longest(FrameColor.entries.map { it.code }) + longest(Beard.entries.map { it.code }) + 10
        assertTrue("$length", length <= 80)
    }

    @Test
    fun `codes and ready characters are unique`() {
        val codes = listOf(EyeShape.entries.map { it.code }, EyeColor.entries.map { it.code }, Glasses.entries.map { it.code }, FrameColor.entries.map { it.code }, Beard.entries.map { it.code })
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
