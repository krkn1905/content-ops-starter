package com.yapilacaklar.app.ui.oyun

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.ListenerRegistration
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.games.GameKind
import com.yapilacaklar.app.data.games.GameMapping
import com.yapilacaklar.app.data.games.GameResult
import com.yapilacaklar.app.data.games.dayKey
import com.yapilacaklar.app.data.games.streak

/** Bulmaca sonuçları (ortak). Bugün ekranı ve oyunlar ekranı aynı örneği kullanır. */
class GamesViewModel : ViewModel() {
    private var store: FamilyStore? = null
    private var listener: ListenerRegistration? = null
    var memberId: String = ""
        private set

    var results by mutableStateOf(emptyList<GameResult>())
        private set

    fun attach(code: String?, memberId: String) {
        this.memberId = memberId
        if (code == store?.code) return
        listener?.remove()
        listener = null
        results = emptyList()
        store = null
        if (code == null) return
        val s = FamilyStore(code)
        store = s
        // Son 90 günün sonuçları (seri ve karşılaştırma için yeterli).
        val since = dayKey(System.currentTimeMillis() - 90L * 24 * 3600_000)
        listener = s.gameResults.whereGreaterThanOrEqualTo("day", since).addSnapshotListener { snap, _ ->
            if (snap != null) results = snap.documents.mapNotNull { GameMapping.from(it) }
        }
    }

    override fun onCleared() {
        listener?.remove()
    }

    fun today(): String = dayKey(System.currentTimeMillis())

    fun resultOf(kind: GameKind, day: String, member: String): GameResult? =
        results.firstOrNull { it.kind == kind && it.day == day && it.memberId == member }

    fun todaysResults(kind: GameKind): List<GameResult> =
        results.filter { it.kind == kind && it.day == today() }.sortedBy { it.seconds + it.hints * 30 }

    fun myStreak(): Int = streak(results.filter { it.memberId == memberId }.map { it.day }.toSet(), System.currentTimeMillis())

    fun streakOf(member: String): Int = streak(results.filter { it.memberId == member }.map { it.day }.toSet(), System.currentTimeMillis())

    /** Günün bulmacası ilk kez çözüldüğünde sonucu kaydeder. */
    fun saveDaily(kind: GameKind, seconds: Int, hints: Int) {
        val s = store ?: return
        val r = GameResult(kind, today(), memberId, seconds, hints, System.currentTimeMillis())
        if (resultOf(kind, r.day, memberId) != null) return
        s.gameResults.document(r.id).set(GameMapping.map(r))
    }
}
