package com.example.family

import com.example.data.FriendCard
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.sanitizeLabel
import com.example.model.FriendRequest
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

/** The family groups on the server. firestore.test.js writes the same batches to check the rules. */
class FamilyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun familyRef(code: String) = db.collection("families").document(code)
    private fun memberRef(code: String, uid: String) = db.collection("familyMembers").document("${code}_$uid")
    private fun requestRef(code: String, uid: String) = familyRef(code).collection("joinRequests").document(uid)
    private fun familiesOf(uid: String) = db.collection("families").whereArrayContains("memberUids", uid)

    fun observeFamilies(uid: String): Flow<List<Family>> =
        familiesOf(uid).snapshots().map { it.toObjects(Family::class.java, ESTIMATE).oldestFirst() }

    suspend fun families(uid: String): List<Family> =
        familiesOf(uid).get(Source.SERVER).await().toObjects(Family::class.java).oldestFirst()

    private fun List<Family>.oldestFirst() = sortedBy { it.createdAt ?: Timestamp.now() }

    fun observeMember(code: String, uid: String): Flow<FamilyMember?> =
        memberRef(code, uid).snapshots().map { it.toObject(FamilyMember::class.java, ESTIMATE) }

    /** Null if there is a block between the two: then the server refuses. */
    suspend fun member(code: String, uid: String): FamilyMember? = try {
        memberRef(code, uid).get(Source.SERVER).await().toObject(FamilyMember::class.java)
    } catch (e: FirebaseFirestoreException) {
        if (!isRefused(e)) throw e
        null
    }

    fun observeRequests(code: String): Flow<List<FriendRequest>> =
        familyRef(code).collection("joinRequests").snapshots().map { it.toObjects(FriendRequest::class.java, ESTIMATE) }

    suspend fun requests(code: String): List<FriendRequest> =
        familyRef(code).collection("joinRequests").get(Source.SERVER).await().toObjects(FriendRequest::class.java)

    /** Whether the own request is still waiting; it goes away with the answer. */
    fun observeOwnRequest(code: String, uid: String): Flow<Boolean> =
        requestRef(code, uid).snapshots().filterNot { !it.exists() && it.metadata.isFromCache }.map { it.exists() }

    /** Gives the code of the new group. */
    suspend fun create(profile: UserProfile, name: String): Result<String> = change(profile.userId, "families") { uid ->
        val code = newCode()
        db.batch()
            .set(
                familyRef(code),
                mapOf(
                    "name" to sanitizeLabel(name, Family.MAX_NAME, "Family"),
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .set(memberRef(code, uid), cardOf(code, FriendCard.of(profile)))
            .commit().await()
        code
    }

    /** The server refuses it if nobody has this [code]. */
    suspend fun ask(profile: UserProfile, code: String): Result<Unit> = change(profile.userId, "families/$code") { uid ->
        requestRef(code, uid).set(FriendCard.of(profile).asRequest()).await()
    }

    /** Takes back the own request or declines the one of somebody else. */
    suspend fun dropRequest(ownUid: String, code: String, fromUid: String): Result<Unit> =
        change(ownUid, "families/$code") { requestRef(code, fromUid).delete().await() }

    suspend fun letIn(ownUid: String, code: String, request: FriendRequest): Result<Unit> =
        change(ownUid, "families/$code") {
            db.batch()
                .update(
                    familyRef(code),
                    mapOf("memberUids" to FieldValue.arrayUnion(request.fromUid), "updatedAt" to FieldValue.serverTimestamp())
                )
                .set(memberRef(code, request.fromUid), cardOf(code, FriendCard.of(request)))
                .delete(requestRef(code, request.fromUid))
                .commit().await()
        }

    /** [memberUid] leaves by themselves, or [ownUid] owns the group and removes them. The last one takes the group along. */
    suspend fun letOut(ownUid: String, family: Family, memberUid: String): Result<Unit> =
        change(ownUid, "families/${family.code}") {
            val others = family.memberUids - memberUid
            val batch = db.batch().delete(memberRef(family.code, memberUid))
            if (others.isEmpty()) {
                familyRef(family.code).collection("joinRequests").get(Source.SERVER).await().forEach { batch.delete(it.reference) }
                batch.delete(familyRef(family.code))
            } else {
                val changes = mutableMapOf<String, Any>(
                    "memberUids" to FieldValue.arrayRemove(memberUid), "updatedAt" to FieldValue.serverTimestamp()
                )
                if (family.ownerUid == memberUid) changes["ownerUid"] = others.first()
                batch.update(familyRef(family.code), changes)
            }
            batch.commit().await()
        }

    suspend fun updateLook(profile: UserProfile, code: String): Result<Unit> = change(profile.userId, "familyMembers") { uid ->
        memberRef(code, uid).update(
            FriendCard.of(profile).asRequest().filterKeys { it in FamilyMember.LOOK } + ("updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    /**
     * Tells every family of [ownUid] that they are fine and gives the time at which it arrived, or null
     * without a family. Nothing waits in the offline queue of Firestore: hours later it could be wrong.
     */
    suspend fun sayOk(ownUid: String): Result<Long?> = change(ownUid, "familyMembers") { uid ->
        val codes = families(uid).map { it.code }
        if (codes.isEmpty()) return@change null
        try {
            db.runTransaction { transaction ->
                codes.forEach { code ->
                    transaction.update(
                        memberRef(code, uid),
                        mapOf("okAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
                    )
                    transaction.update(familyRef(code), mapOf("signAt" to FieldValue.serverTimestamp()))
                }
            }.await()
            member(codes.first(), uid)?.okMillis ?: System.currentTimeMillis()
        } catch (e: Exception) {
            // Once a minute at most, so a refusal may mean that the last try has arrived after all
            if (!isRefused(e)) throw e
            member(codes.first(), uid)?.okMillis?.takeIf { System.currentTimeMillis() - it < JUST_NOW_MS } ?: throw e
        }
    }

    /** For deleting the account: leaves every group and takes the requests to [asked] back. */
    suspend fun forget(uid: String, asked: Set<String>) {
        val families = try {
            families(uid)
        } catch (e: FirebaseFirestoreException) {
            // Rules from before there were families: then there are none
            if (!isRefused(e)) throw e
            return
        }
        families.forEach { letOut(uid, it, uid).getOrThrow() }
        asked.forEach { requestRef(it, uid).delete().await() }
    }

    private fun cardOf(code: String, person: FriendCard): Map<String, Any> =
        person.asRequest() - "fromUid" + mapOf("familyCode" to code, "uid" to person.uid)

    private suspend fun <T> change(ownUid: String, path: String, work: suspend (uid: String) -> T): Result<T> = try {
        check(auth.currentUser?.uid == ownUid && ownUid.isNotBlank()) { "Account changed; please retry." }
        Result.success(work(ownUid))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, path)
        Result.failure(e)
    }

    companion object {
        private const val JUST_NOW_MS = 5 * 60_000L

        /** Without letters and numbers that look alike. */
        private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        internal fun newCode(): String {
            val random = SecureRandom()
            return buildString { repeat(Family.CODE_LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }
        }

        internal fun isRefused(error: Throwable): Boolean = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }
}
