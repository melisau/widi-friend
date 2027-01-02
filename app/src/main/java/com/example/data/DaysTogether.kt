package com.example.data

import android.content.Context
import com.example.model.Countdown
import com.example.model.FriendDays
import com.example.model.FriendLink
import com.example.model.PetHome
import com.example.model.SharedDays
import com.example.model.dayNumber
import com.example.widget.PawsyWidgetProvider
import org.json.JSONArray
import org.json.JSONObject

/** The days with each friend as this phone knows them, so that the widget can count while the app is closed. */
object DaysTogether {
    internal const val PREFS = "days_together"
    private const val KEY_USER = "user"
    private const val KEY_PEOPLE = "people"
    private const val KEY_CHECKED = "checked"
    private const val CHECK_MS = 3 * 60 * 60 * 1000L

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun of(context: Context, userId: String): List<FriendDays> =
        if (prefs(context).getString(KEY_USER, null) == userId) saved(context) else emptyList()

    /** For the widget, which shows the account that used the app last. */
    fun next(context: Context, now: Long): Countdown? = Countdown.mostImportant(saved(context), dayNumber(now))

    fun save(context: Context, userId: String, people: List<FriendDays>) {
        val before = prefs(context)
        val encoded = encode(people)
        if (before.getString(KEY_USER, null) == userId && before.getString(KEY_PEOPLE, null) == encoded) return
        before.edit().putString(KEY_USER, userId).putString(KEY_PEOPLE, encoded).apply()
        PawsyWidgetProvider.updateLabels(context)
    }

    /**
     * The days with [friends], and with nobody else. Whoever is missing in [homes] or [shared] has not
     * been loaded yet and stays as [known].
     */
    fun merge(
        known: List<FriendDays>,
        friends: List<FriendLink>,
        homes: Map<String, PetHome>,
        shared: Map<String, SharedDays>
    ): List<FriendDays> = friends.map { friend ->
        val before = known.firstOrNull { it.uid == friend.friendUid }
        val home = homes[friend.friendUid]
        val days = shared[friend.friendUid]
        FriendDays(
            uid = friend.friendUid,
            name = friend.petName,
            reunion = if (days != null) days.reunion else before?.reunion,
            anniversary = if (days != null) days.anniversary else before?.anniversary,
            birthday = if (home != null) home.birthday else before?.birthday
        )
    }

    /** Now and then while the app is closed: a friend may have set a day. [load] gives null for nobody's friend. */
    suspend fun refreshIfDue(context: Context, userId: String, now: Long, load: suspend (friendUid: String) -> SharedDays?) {
        if (now - prefs(context).getLong(KEY_CHECKED, 0L) in 0 until CHECK_MS) return
        val people = of(context, userId).mapNotNull { person ->
            load(person.uid)?.let { person.copy(reunion = it.reunion, anniversary = it.anniversary) }
        }
        prefs(context).edit().putLong(KEY_CHECKED, now).apply()
        // Nobody known: then the app has not been opened with this account yet
        if (of(context, userId).isNotEmpty()) save(context, userId, people)
    }

    private fun encode(people: List<FriendDays>): String = JSONArray().apply {
        people.forEach {
            put(
                JSONObject().put("uid", it.uid).put("name", it.name)
                    .putOpt("reunion", it.reunion).putOpt("anniversary", it.anniversary).putOpt("birthday", it.birthday)
            )
        }
    }.toString()

    private fun saved(context: Context): List<FriendDays> {
        val people = JSONArray(prefs(context).getString(KEY_PEOPLE, null) ?: return emptyList())
        return List(people.length()) { index ->
            people.getJSONObject(index).run {
                fun text(key: String) = if (has(key)) getString(key) else null
                FriendDays(getString("uid"), getString("name"), text("reunion"), text("anniversary"), text("birthday"))
            }
        }
    }
}
