package com.yapilacaklar.app.sync

import android.content.Context
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.Member
import com.yapilacaklar.app.data.games.C4Mapping
import com.yapilacaklar.app.reminder.ReminderScheduler
import kotlinx.coroutines.tasks.await

/** Dört Taş: sıra bu telefondaki kişiye geldiğinde ya da eşi oyunu bitirdiğinde bir kez bildirir. */
object GameNotify {
    private const val PREFS = "oyunlar"
    private const val SEEN = "c4_bildirilen"

    suspend fun check(context: Context, store: FamilyStore, me: String?, members: List<Member>) {
        if (me == null) return
        // Son hamleyi (ya da pes etmeyi) eşin yaptığı, bu kişinin oynadığı son oyunlar.
        val games = store.connect4.orderBy("updatedAt", com.google.firebase.firestore.Query.Direction.DESCENDING).limit(30)
            .get().await().documents.mapNotNull { C4Mapping.from(it) }
            .filter { it.involves(me) && it.lastBy.isNotEmpty() && it.lastBy != me }
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val seen = HashSet(sp.getStringSet(SEEN, emptySet()) ?: emptySet())
        val now = System.currentTimeMillis()
        var changed = false
        for (g in games) {
            if (now - g.updatedAt > 3 * 24 * 3600_000L) continue
            val tag = "${g.id}@${g.moves}@${g.finished}"
            if (tag in seen) continue
            val name = members.firstOrNull { it.id == g.lastBy }?.name ?: "Eşiniz"
            val (title, text) = when {
                !g.finished && g.turn == me && g.moves == 0 -> "Dört Taş: yeni oyun" to "$name sizi bir oyuna çağırdı, ilk hamle sizde."
                !g.finished && g.turn == me -> "Dört Taş: sıra sizde" to "$name hamlesini yaptı."
                g.finished && g.resigned -> "Dört Taş: kazandınız" to "$name pes etti."
                g.finished && g.winner == g.lastBy -> "Dört Taş: $name kazandı" to "Rövanş için oyunu açın."
                g.finished -> "Dört Taş: berabere" to "Tahta doldu, kimse kazanamadı."
                else -> continue
            }
            ReminderScheduler.notify(context, ReminderScheduler.CHANNEL_GAME, g.id.hashCode() + 11, title, text)
            seen += tag
            changed = true
        }
        if (changed) {
            // Liste büyümesin: yalnızca son kayıtlar tutulur.
            val keep = if (seen.size > 200) seen.toList().takeLast(100).toSet() else seen
            sp.edit().putStringSet(SEEN, keep).apply()
        }
    }
}
