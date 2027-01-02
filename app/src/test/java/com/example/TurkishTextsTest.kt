package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.PetMood
import com.example.model.status
import com.example.reminders.Reminder
import com.example.reminders.ReminderKind
import com.example.ui.components.schedule
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File

@RunWith(RobolectricTestRunner::class)
class TurkishTextsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val water = Reminder.suggestion(ReminderKind.WATER)

    @Test
    @Config(qualifiers = "tr")
    fun `moods and reminders speak Turkish`() {
        assertEquals("Mochi mutlu", PetMood.HAPPY.status(context, "Mochi"))
        assertEquals("Su içme zamanı!", water.message(context))
        assertEquals("What the user typed stays", "Vitamin D", water.copy(text = "Vitamin D").message(context))
        val schedule = water.copy(days = 1 or 4).schedule(context)
        assertEquals(schedule, true, schedule.startsWith("2 saatte bir, ") && schedule.endsWith("Pzt Çar"))
    }

    @Test
    fun `English texts are as before`() {
        assertEquals("Mochi is feeling happy", PetMood.HAPPY.status(context, "Mochi"))
        assertEquals("Time to drink water!", water.message(context))
        val schedule = water.copy(days = 1 or 4).schedule(context)
        assertEquals(schedule, true, schedule.startsWith("Every 2 h, ") && schedule.contains(" to ") && schedule.endsWith("Mon Wed"))
    }

    @Test
    fun `every text has a Turkish version with the same placeholders`() {
        val english = texts("values") - "app_name" // the name of the app
        val turkish = texts("values-tr")
        assertEquals(english.keys, turkish.keys)
        val placeholder = Regex("%\\d\\$\\w")
        english.forEach { (key, text) ->
            fun used(value: String) = placeholder.findAll(value).map { it.value }.toSet()
            assertEquals(key, used(text), used(turkish.getValue(key)))
        }
    }

    @Test
    fun `the character has as many lines in Turkish`() {
        val lists = listOf(R.array.reminder_lines_water, R.array.reminder_lines_medicine, R.array.reminder_lines_work, R.array.reminder_lines_other)
        fun lines() = lists.map { context.resources.getStringArray(it).toList() }
        val english = lines()
        RuntimeEnvironment.setQualifiers("tr")
        val turkish = lines()
        assertEquals(english.map { it.size }, turkish.map { it.size })
        assertEquals(emptySet<String>(), english.flatten().intersect(turkish.flatten().toSet()))
    }

    private fun texts(folder: String): Map<String, String> = buildMap {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        File("src/main/res/$folder").listFiles { file -> file.name.startsWith("strings") }!!.forEach { file -> file.reader().use { reader ->
            parser.setInput(reader)
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "string") {
                    put(parser.getAttributeValue(null, "name"), parser.nextText())
                }
            }
        } }
    }
}
