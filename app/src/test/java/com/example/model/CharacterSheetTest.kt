package com.example.model

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Draws every character at every 30 degrees into app/build/character-sheets for a visual check. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CharacterSheetTest {

    @Test
    fun `draw turnaround sheets`() {
        val girls = HairStyle.entries.map { PetSpecies.GIRL to AvatarStyle.defaultFor(PetSpecies.GIRL).copy(hairStyle = it) }
        val boys = HairStyle.entries.map { PetSpecies.BOY to AvatarStyle.defaultFor(PetSpecies.BOY).copy(hairStyle = it) }
        val animals = PetSpecies.entries.filter { !it.isHuman }.map { it to AvatarStyle.defaultFor(it) }
        sheet("girls", girls)
        sheet("boys", boys)
        sheet("animals", animals)
    }

    @Test
    fun `draw ready characters and faces`() {
        val turns = listOf(0f, 40f, 90f, 135f, 180f, -90f)
        turning("ready_women", ReadyCharacter.women.map { it.species to it.style }, turns)
        turning("ready_men", ReadyCharacter.men.map { it.species to it.style }, turns)
        val woman = AvatarStyle.defaultFor(PetSpecies.GIRL)
        val man = AvatarStyle.defaultFor(PetSpecies.BOY)
        val faces = EyeShape.entries.map { PetSpecies.GIRL to woman.copy(eyeShape = it, eyeColor = EyeColor.entries[it.ordinal % EyeColor.entries.size]) } +
            EyeShape.entries.map { PetSpecies.BOY to man.copy(eyeShape = it, eyeColor = EyeColor.entries[it.ordinal % EyeColor.entries.size]) } +
            Glasses.entries.map { PetSpecies.GIRL to woman.copy(glasses = it, frameColor = FrameColor.entries[it.ordinal]) } +
            Beard.entries.map { PetSpecies.BOY to man.copy(beard = it) }
        turning("faces", faces, listOf(0f, 40f, -90f))
        val clothes = TopStyle.entries.map { PetSpecies.GIRL to woman.copy(hairStyle = HairStyle.BUN, top = it, outfitColor = OutfitColor.entries[it.ordinal]) } +
            TopStyle.entries.filter { !it.forWomen }.map { PetSpecies.BOY to man.copy(top = it, outfitColor = OutfitColor.entries[(it.ordinal + 5) % OutfitColor.entries.size]) } +
            BottomStyle.entries.map { PetSpecies.GIRL to woman.copy(hairStyle = HairStyle.BUN, bottom = it, bottomColor = ClothColor.entries[it.ordinal + 3], shoes = ShoeStyle.entries[it.ordinal % 5], shoeColor = ClothColor.entries[it.ordinal + 5]) }
        turning("clothes", clothes, listOf(0f, 40f, 90f, 180f))
        val hair = HairStyle.entries.drop(HairStyle.TAILS.ordinal)
        turning("new_hair", (hair.map { PetSpecies.GIRL to woman.copy(hairStyle = it, hairColor = HairColor.entries[(it.ordinal - 5) % HairColor.entries.size]) } +
            hair.map { PetSpecies.BOY to man.copy(hairStyle = it) }), listOf(0f, 40f, 90f, 180f))
        val extras = HairExtra.entries.drop(1).flatMap { extra ->
            listOf(PetSpecies.GIRL to woman.copy(hairExtra = extra, extraColor = ExtraColor.entries[extra.ordinal], necklace = Necklace.entries[extra.ordinal % 6]), PetSpecies.GIRL to woman.copy(hairStyle = HairStyle.AFRO, hairExtra = extra, necklace = Necklace.entries[extra.ordinal % 6], top = TopStyle.TEE))
        } + Ring.entries.drop(1).map { PetSpecies.BOY to man.copy(ring = it, bracelet = Bracelet.entries[it.ordinal], hairExtra = HairExtra.CROWN, extraColor = ExtraColor.GOLD, beard = Beard.entries[it.ordinal + 4]) } +
            (PetSpecies.BOY to man.copy(bracelet = Bracelet.WATCH, top = TopStyle.SHIRT, ring = Ring.BAND))
        turning("extras", extras, listOf(0f, 40f, 90f, 180f))
        val sitting = PetPoseState(yawDeg = 30f, sitAmount = 1f)
        sheetOf("sitting", clothes, sitting)
        val buns = woman.copy(hairStyle = HairStyle.SPACEBUN, eyeShape = EyeShape.SMILING, shoes = ShoeStyle.FLATS, shoeColor = ClothColor.PINK)
        turning("buns", listOf(buns, woman, buns.copy(top = TopStyle.TEE, hairColor = HairColor.BLONDE, bottom = BottomStyle.SKIRT)).map { PetSpecies.GIRL to it } + (PetSpecies.BOY to man), listOf(0f, 40f, 90f, 180f))
    }

    @Test
    fun `draw couple and reactions`() {
        val poses = listOf(
            PetPoseState(), PetPoseState(yawDeg = 45f), PetPoseState(yawDeg = 90f), PetPoseState(yawDeg = 180f),
            PetPoseState(yawDeg = -45f, kissAmount = 1f, particleProgress = 0.4f),
            PetPoseState(waveStrength = 1f, wavePhase = 1f, particleProgress = 0.4f),
            PetPoseState(hugAmount = 1f, particleProgress = 0.4f),
            PetPoseState(yawDeg = 60f, walkCycle = 1.2f)
        )
        val cast = listOf(PetSpecies.GIRL, PetSpecies.BOY, PetSpecies.MOCHI, PetSpecies.LULU)
        val cell = 300
        val bitmap = Bitmap.createBitmap(cell * poses.size, cell * cast.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(150, 170, 190))
        cast.forEachIndexed { row, species ->
            poses.forEachIndexed { column, pose ->
                canvas.save()
                canvas.translate(column * cell.toFloat(), row * cell.toFloat())
                Pet3DRenderer.drawPet(canvas, cell.toFloat(), cell.toFloat(), species, pose, transparentMode = true)
                canvas.restore()
            }
        }
        save("poses", bitmap)
    }

    @Test
    fun `draw animals in every pose`() {
        val calm = PetPoseState()
        val poses = listOf(
            calm.copy(waveStrength = 1f, wavePhase = 1f), calm.copy(yawDeg = 50f, walkCycle = 1.2f), calm.copy(yawDeg = -90f, walkCycle = 2.4f),
            calm.copy(hugAmount = 1f, particleProgress = 0.4f), calm.copy(kissAmount = 1f, yawDeg = -30f, particleProgress = 0.4f),
            calm.copy(angryAmount = 1f), calm.copy(sadAmount = 1f), calm.copy(winkAmount = 1f), calm.copy(blinkAmount = 1f), calm.copy(singAmount = 1f),
            calm.copy(prop = HeldProp.WATER, holdAmount = 1f), calm.copy(wipeAmount = 1f, busyPhase = 0.6f)
        ) + listOf(IdleActivity.SIT_ON_SOFA, IdleActivity.LIE_ON_SIDE).map { IdleLife.pose(it, 1f, calm, 0.8f) }
        grid("animals_poses", PetSpecies.entries.filter { !it.isHuman }, poses, 260, 250)
    }

    @Test
    fun `draw idle life and gifts`() {
        val cast = listOf(PetSpecies.GIRL, PetSpecies.BOY, PetSpecies.MOCHI, PetSpecies.LULU)
        val held = HeldProp.entries.drop(1).map { PetPoseState(yawDeg = 14f, prop = it, holdAmount = 1f) }
        val idle = IdleActivity.entries.map { IdleLife.pose(it, 1f, PetPoseState(), 0.8f) }
        val moods = listOf(PetMood.GRUMPY, PetMood.SAD).map { MoodEffects.applyMoodToPose(it, PetPoseState(), 0.8f) }
        grid("idle", cast, idle + moods, 320, 250)
        grid("gifts", cast, held, 320, 250)

        val scenes = listOf(
            ReactionType.CHOCOLATE to "", ReactionType.FLOWER to "",
            ReactionType.TEA_COFFEE to "Don't forget to drink water!", ReactionType.TEA_COFFEE to "Warm tea?",
            ReactionType.HUG to "", ReactionType.VISIT to ""
        )
        val bitmap = Bitmap.createBitmap(720 * 2, 250 * scenes.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(150, 170, 190))
        scenes.forEachIndexed { row, (reaction, note) ->
            listOf(0.3f, 0.75f).forEachIndexed { column, progress ->
                canvas.save()
                canvas.translate(column * 720f, row * 250f)
                DualSceneRenderer.drawDualScene(
                    canvas, 720f, 250f, PetSpecies.BOY, AvatarStyle.defaultFor(PetSpecies.BOY),
                    PetSpecies.GIRL, AvatarStyle.defaultFor(PetSpecies.GIRL), reaction, progress,
                    transparentMode = true, visitorMood = PetMood.GRUMPY, note = note
                )
                canvas.restore()
            }
        }
        save("visits", bitmap)
    }

    @Test
    fun `draw company and reminders`() {
        val poses = listOf(
            IdleActivity.STAND to 0.6f, IdleActivity.LIE_ON_SIDE to 0.6f, IdleActivity.LEAN_RIGHT to 0.6f, IdleActivity.CLEAN_SCREEN to 0.6f
        ).map { (activity, phase) -> IdleLife.pose(activity, 1f, Company.calm(1f, phase), phase) } +
            listOf(HeldProp.WATER to 0.2f, HeldProp.WATER to 1.5f, HeldProp.PILLS to 0.2f, HeldProp.CLOCK to 0.4f).map { (prop, phase) -> IdleLife.remindPose(prop, phase) }
        val bitmap = Bitmap.createBitmap(720 + 360 + 720, 250 * poses.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(150, 170, 190))
        poses.forEachIndexed { row, pose ->
            for ((x, width) in listOf(0f to 720f, 720f to 360f)) {
                canvas.save()
                canvas.translate(x, row * 250f)
                DualSceneRenderer.drawDualScene(
                    canvas, width, 250f, PetSpecies.BOY, AvatarStyle.defaultFor(PetSpecies.BOY),
                    PetSpecies.GIRL, AvatarStyle.defaultFor(PetSpecies.GIRL), ReactionType.TEA_COFFEE, 0.3f,
                    transparentMode = true, visitorMood = PetMood.HAPPY, company = Company(Company.calm(-1f, 0.6f), pose)
                )
                canvas.restore()
            }
            canvas.save()
            canvas.translate(1080f, row * 250f)
            HomeScene.draw(canvas, 720f, 250f, PetSpecies.MOCHI, null, pose, null, 0.35f, transparent = true)
            canvas.restore()
        }
        save("company", bitmap)
    }

    @Test
    fun `draw the room`() {
        val shown = listOf(
            IdleActivity.STAND to PetMood.HAPPY, IdleActivity.SIT_ON_SOFA to PetMood.LOVED, IdleActivity.WORK_AT_DESK to PetMood.WORKING,
            IdleActivity.DANCE to PetMood.DANCING, IdleActivity.SING to PetMood.DANCING, IdleActivity.CLEAN_SCREEN to PetMood.HAPPY,
            IdleActivity.STRETCH to PetMood.WAKING, IdleActivity.LIE_ON_BACK to PetMood.SLEEPY, IdleActivity.LIE_ON_SIDE to PetMood.SLEEPY, IdleActivity.LIE_ON_FRONT to PetMood.SLEEPY
        )
        val cast = listOf(PetSpecies.GIRL, PetSpecies.BOY, PetSpecies.MOCHI)
        val bitmap = Bitmap.createBitmap(720 * cast.size, 250 * (shown.size + 1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(225, 228, 238))
        cast.forEachIndexed { column, species ->
            shown.forEachIndexed { row, (activity, mood) ->
                canvas.save()
                canvas.translate(column * 720f, row * 250f)
                HomeScene.draw(
                    canvas, 720f, 250f, species, AvatarStyle.defaultFor(species),
                    IdleLife.pose(activity, 1f, MoodEffects.applyMoodToPose(mood, PetPoseState(), 0f), if (activity == IdleActivity.STRETCH) 1.5f else 0.6f), mood, 0.35f, transparent = true
                )
                canvas.restore()
            }
            canvas.save()
            canvas.translate(column * 720f, shown.size * 250f)
            DualSceneRenderer.drawDualScene(
                canvas, 720f, 250f, PetSpecies.BOY, AvatarStyle.defaultFor(PetSpecies.BOY),
                PetSpecies.GIRL, AvatarStyle.defaultFor(PetSpecies.GIRL), ReactionType.SIT, 0.2f + column * 0.3f,
                transparentMode = true, visitorMood = PetMood.HAPPY, note = ""
            )
            canvas.restore()
        }
        save("room", bitmap)
    }

    @Test
    fun `draw the weather`() {
        val effects = WeatherEffect.entries.drop(1)
        val bitmap = Bitmap.createBitmap(720 * 2, 250 * effects.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        for (column in 0..1) {
            canvas.save()
            canvas.clipRect(column * 720, 0, (column + 1) * 720, bitmap.height)
            canvas.drawColor(if (column == 0) Color.rgb(205, 218, 236) else Color.rgb(38, 44, 74))
            effects.forEachIndexed { row, effect ->
                canvas.save()
                canvas.translate(column * 720f, row * 250f)
                WeatherOverlayRenderer.drawWeather(canvas, 720f, 250f, effect, 0.3f + 0.3f * column)
                Pet3DRenderer.drawPet(canvas, 720f, 250f, PetSpecies.GIRL, PetPoseState(), transparentMode = true)
                canvas.restore()
            }
            canvas.restore()
        }
        save("weather", bitmap)
    }

    /** Source of res/drawable-nodpi/widget_preview.png: copy it there after the couple changed. */
    @Test
    fun `draw widget preview`() {
        val bitmap = Bitmap.createBitmap(640, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        listOf(PetSpecies.GIRL to 40f, PetSpecies.BOY to -40f).forEachIndexed { index, (species, yaw) ->
            canvas.save()
            canvas.translate(20f + index * 200f, 0f)
            Pet3DRenderer.drawPet(canvas, 400f, 400f, species, PetPoseState(yawDeg = yaw), transparentMode = true)
            canvas.restore()
        }
        save("widget_preview", bitmap)
    }

    /** A full turn may never show a hole in the body or jump from one picture to a different one. */
    @Test
    fun `full turn is solid and smooth`() {
        val size = 120
        val looks = PetSpecies.entries.filter { !it.isHuman }.map { it to AvatarStyle.defaultFor(it) } +
            HairStyle.entries.flatMap { hair ->
                listOf(PetSpecies.GIRL, PetSpecies.BOY).map { it to AvatarStyle.defaultFor(it).copy(hairStyle = hair) }
            } + (ReadyCharacter.women + ReadyCharacter.men).map { it.species to it.style }
        for ((species, style) in looks) {
            var previous: IntArray? = null
            for (yaw in 0..360 step 3) {
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                Pet3DRenderer.drawPet(
                    Canvas(bitmap), size.toFloat(), size.toFloat(), species,
                    PetPoseState(yawDeg = yaw.toFloat()), transparentMode = true, avatarStyle = style
                )
                val pixels = IntArray(size * size).also { bitmap.getPixels(it, 0, size, 0, 0, size, size) }
                val name = "$species ${style.hairStyle} at $yaw degrees"
                // From the crown to the hips, which an adult has higher up, everything is opaque on the middle line
                val top = (0 until size).first { Color.alpha(pixels[it * size + size / 2]) > 250 }
                for (y in top..(size * (if (style.figure == Figure.ADULT) 0.62f else 0.72f)).toInt()) {
                    assertTrue("$name: hole at $y", Color.alpha(pixels[y * size + size / 2]) > 250)
                }
                previous?.let { old ->
                    val changed = pixels.indices.count { i ->
                        abs(Color.red(pixels[i]) - Color.red(old[i])) + abs(Color.alpha(pixels[i]) - Color.alpha(old[i])) > 60
                    }
                    val drawn = pixels.count { Color.alpha(it) > 250 }
                    assertTrue("$name: ${changed * 100 / drawn}% of the picture jumped", changed < drawn * 0.16f)
                }
                previous = pixels
            }
        }
    }

    @Test
    fun `old automatic looks move to the new defaults, chosen ones stay`() {
        assertEquals(AvatarStyle.defaultFor(PetSpecies.BOY), AvatarStyle.decode("MESSY|BROWN|MEDIUM|MUSTARD|LIGHT", PetSpecies.BOY))
        val chosen = AvatarStyle(HairStyle.MESSY, HairColor.BROWN, HeightType.MEDIUM, OutfitColor.MUSTARD, SkinTone.LIGHT)
        assertEquals(chosen, AvatarStyle.decode(chosen.encode(), PetSpecies.BOY))
    }

    private fun grid(name: String, cast: List<PetSpecies>, poses: List<PetPoseState>, w: Int, h: Int) {
        val columns = 7
        val rowsEach = (poses.size + columns - 1) / columns
        val bitmap = Bitmap.createBitmap(w * minOf(columns, poses.size), h * cast.size * rowsEach, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(150, 170, 190))
        cast.forEachIndexed { row, species ->
            poses.forEachIndexed { index, pose ->
                canvas.save()
                canvas.translate((index % columns) * w.toFloat(), (row * rowsEach + index / columns) * h.toFloat())
                Pet3DRenderer.drawPet(canvas, w.toFloat(), h.toFloat(), species, pose, transparentMode = true)
                canvas.restore()
            }
        }
        save(name, bitmap)
    }

    /** One column for each look, one row for each turn. */
    private fun turning(name: String, looks: List<Pair<PetSpecies, AvatarStyle>>, turns: List<Float>) {
        val cell = 260
        val bitmap = Bitmap.createBitmap(cell * looks.size, cell * turns.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(222, 226, 236))
        looks.forEachIndexed { column, (species, style) ->
            turns.forEachIndexed { row, yaw ->
                canvas.save()
                canvas.translate(column * cell.toFloat(), row * cell.toFloat())
                Pet3DRenderer.drawPet(canvas, cell.toFloat(), cell.toFloat(), species, PetPoseState(yawDeg = yaw), transparentMode = true, avatarStyle = style)
                canvas.restore()
            }
        }
        save(name, bitmap)
    }

    private fun sheetOf(name: String, looks: List<Pair<PetSpecies, AvatarStyle>>, pose: PetPoseState) {
        val cell = 260
        val bitmap = Bitmap.createBitmap(cell * looks.size, cell, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(222, 226, 236))
        looks.forEachIndexed { column, (species, style) ->
            canvas.save()
            canvas.translate(column * cell.toFloat(), 0f)
            Pet3DRenderer.drawPet(canvas, cell.toFloat(), cell.toFloat(), species, pose, transparentMode = true, avatarStyle = style)
            canvas.restore()
        }
        save(name, bitmap)
    }

    private fun sheet(name: String, rows: List<Pair<PetSpecies, AvatarStyle>>) {
        val cell = 170
        val bitmap = Bitmap.createBitmap(cell * 12, cell * rows.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(150, 170, 190))
        rows.forEachIndexed { row, (species, style) ->
            for (column in 0 until 12) {
                val yaw = column * 30f
                canvas.save()
                canvas.translate(column * cell.toFloat(), row * cell.toFloat())
                Pet3DRenderer.drawPet(
                    canvas, cell.toFloat(), cell.toFloat(), species,
                    PetPoseState(yawDeg = if (yaw > 180f) yaw - 360f else yaw),
                    transparentMode = true, avatarStyle = style
                )
                canvas.restore()
            }
        }
        save(name, bitmap)
    }

    private fun save(name: String, bitmap: Bitmap) {
        val out = File("build/character-sheets/$name.png").apply { parentFile!!.mkdirs() }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
