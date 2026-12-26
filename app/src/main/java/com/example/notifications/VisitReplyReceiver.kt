package com.example.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.R
import com.example.model.PetInteraction
import com.example.model.ReactionType
import com.example.model.labelRes
import com.example.visits.VisitReplies
import com.example.visits.VisitReply

/** Sends the answer that was tapped on the notification about a visit, without opening the app. */
class VisitReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val reply = replyOf(intent) ?: return
        VisitReplies.send(app, reply)
        VisitNotificationHelper.cancel(app, reply.visitId)
        Toast.makeText(app, app.getString(R.string.visit_answer_sent, app.getString(reply.type.labelRes)), Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val VISIT = "visitId"
        private const val FRIEND = "friendUid"
        private const val FRIEND_NAME = "friendPetName"
        private const val OWN = "ownUid"
        private const val TYPE = "type"

        /** Null if nobody can answer [visit]. */
        fun answer(context: Context, visit: PetInteraction, type: ReactionType): PendingIntent? {
            if (visit.id.isBlank() || visit.senderUid.isBlank() || visit.recipientUid.isBlank()) return null
            val intent = Intent(context, VisitReplyReceiver::class.java)
                .setData(Uri.fromParts("visit", visit.id, type.name)) // each answer is an intent of its own
                .putExtra(VISIT, visit.id)
                .putExtra(FRIEND, visit.senderUid)
                .putExtra(FRIEND_NAME, visit.senderPetName)
                .putExtra(OWN, visit.recipientUid)
                .putExtra(TYPE, type.name)
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        internal fun replyOf(intent: Intent): VisitReply? = VisitReply(
            visitId = intent.getStringExtra(VISIT) ?: return null,
            friendUid = intent.getStringExtra(FRIEND) ?: return null,
            friendPetName = intent.getStringExtra(FRIEND_NAME).orEmpty(),
            ownUid = intent.getStringExtra(OWN) ?: return null,
            type = ReactionType.entries.firstOrNull { it.name == intent.getStringExtra(TYPE) } ?: return null
        )
    }
}
