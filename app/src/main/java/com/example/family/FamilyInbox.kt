package com.example.family

import android.content.Context
import android.text.format.DateUtils
import com.example.model.FriendRequest
import com.example.notifications.FamilyNotification
import com.google.firebase.Timestamp
import java.util.Date

/** Remembers what was announced about the family, so the push and the background check never do it twice. */
object FamilyInbox {
    internal const val PREFS = "family_inbox"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Shows who of [members] said "I'm fine" since the last time; yesterday's is no news. */
    fun announceOks(context: Context, ownUid: String, members: List<FamilyMember>, now: Long = System.currentTimeMillis()) =
        newOks(context, ownUid, members)
            .filter { now - it.okMillis!! < DateUtils.DAY_IN_MILLIS }
            .forEach { FamilyNotification.showOk(context, it) }

    fun announceRequests(context: Context, ownUid: String, familyName: String, requests: List<FriendRequest>) =
        newRequests(context, ownUid, requests).take(MAX_AT_ONCE).forEach { FamilyNotification.showRequest(context, familyName, it) }

    /** The owner has these in front of them. */
    fun seen(context: Context, ownUid: String, groups: List<FamilyGroup>) {
        newOks(context, ownUid, groups.flatMap { it.members })
        newRequests(context, ownUid, groups.flatMap { it.requests })
        groups.forEach { group ->
            group.members.forEach { FamilyNotification.cancelOk(context, it.uid) }
            group.requests.forEach { FamilyNotification.cancelRequest(context, it.fromUid) }
        }
    }

    @Synchronized
    private fun newOks(context: Context, ownUid: String, members: List<FamilyMember>): List<FamilyMember> {
        val prefs = prefs(context)
        fun key(member: FamilyMember) = "ok/$ownUid/${member.uid}"
        // In two families at once it is the same news
        val new = members.distinctBy { it.uid }
            .filter { it.uid != ownUid && (it.okMillis ?: -1L) > prefs.getLong(key(it), -1L) }
        prefs.edit().apply { new.forEach { putLong(key(it), it.okMillis!!) } }.apply()
        return new
    }

    @Synchronized
    private fun newRequests(context: Context, ownUid: String, requests: List<FriendRequest>): List<FriendRequest> {
        val prefs = prefs(context)
        // Who was declined can ask again
        fun at(request: FriendRequest) = request.createdAt?.toDate()?.time ?: 0L
        fun key(request: FriendRequest) = "ask/$ownUid/${request.fromUid}"
        val new = requests.filter { at(it) > prefs.getLong(key(it), -1L) }
        prefs.edit().apply { new.forEach { putLong(key(it), at(it)) } }.apply()
        return new
    }

    /** What server/push.js has sent to [ownUid] about the family. False if it is something else. */
    fun receive(context: Context, ownUid: String, data: Map<String, String>, now: Long = System.currentTimeMillis()): Boolean {
        val kind = data["kind"]
        if (kind != "family_ok" && kind != "family_request" || data["recipientUid"] != ownUid) return false
        val uid = data["uid"] ?: return false
        val at = Timestamp(Date(data["createdAt"]?.toLongOrNull() ?: return false))
        val petName = data["petName"].orEmpty()
        val species = data["petSpecies"].orEmpty()
        val label = data["ownerLabel"].orEmpty()
        if (kind == "family_ok") announceOks(
            context, ownUid,
            listOf(FamilyMember(uid = uid, petName = petName, petSpecies = species, ownerLabel = label, avatarStyle = data["avatarStyle"], okAt = at)),
            now
        ) else announceRequests(
            context, ownUid, data["familyName"].orEmpty(),
            listOf(FriendRequest(fromUid = uid, petName = petName, petSpecies = species, ownerLabel = label, avatarStyle = data["avatarStyle"], createdAt = at))
        )
        return true
    }

    /** The same while the app is closed and no push came. Looks at the members only if somebody said something. */
    suspend fun check(context: Context, ownUid: String, repository: FamilyRepository) {
        repository.families(ownUid).forEach { family ->
            announceRequests(context, ownUid, family.name, repository.requests(family.code))
            val key = "sign/$ownUid/${family.code}"
            val signAt = family.signAt?.toDate()?.time ?: return@forEach
            if (signAt > prefs(context).getLong(key, -1L)) {
                announceOks(context, ownUid, (family.memberUids - ownUid).mapNotNull { repository.member(family.code, it) })
                prefs(context).edit().putLong(key, signAt).apply()
            }
        }
    }

    private const val MAX_AT_ONCE = 3
}

/** The codes of families whose answer this account waits for. Only the one who asked can look a request up. */
object FamilyAsked {
    internal const val PREFS = "family_asked"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun of(context: Context, uid: String): Set<String> = prefs(context).getStringSet(uid, null).orEmpty().toSet()

    fun set(context: Context, uid: String, codes: Set<String>) = prefs(context).edit().putStringSet(uid, codes).apply()
}
