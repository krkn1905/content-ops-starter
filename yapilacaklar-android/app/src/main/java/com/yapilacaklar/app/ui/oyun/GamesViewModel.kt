package com.yapilacaklar.app.ui.oyun

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.data.games.C4Game
import com.yapilacaklar.app.data.games.C4Mapping
import com.yapilacaklar.app.data.games.ConnectFour
import com.yapilacaklar.app.data.games.GameKind
import com.yapilacaklar.app.data.games.GameMapping
import com.yapilacaklar.app.data.games.GameResult
import com.yapilacaklar.app.data.games.dayKey
import com.yapilacaklar.app.data.games.streak
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bulmaca sonuçları ve Dört Taş oyunları (ortak). Bugün ekranı ve oyunlar ekranı aynı
 * örneği kullanır; sekme değişse de bilgisayara karşı oyunun durumu burada korunur.
 */
class GamesViewModel : ViewModel() {
    private var store: FamilyStore? = null
    private var listener: ListenerRegistration? = null
    private var c4Listener: ListenerRegistration? = null
    var memberId: String = ""
        private set

    var results by mutableStateOf(emptyList<GameResult>())
        private set

    /** Eşlerle oynanan Dört Taş oyunları (en yeni önce). */
    var c4Games by mutableStateOf(emptyList<C4Game>())
        private set
    var c4Error by mutableStateOf<String?>(null)

    fun attach(code: String?, memberId: String) {
        this.memberId = memberId
        if (code == store?.code) return
        listener?.remove()
        c4Listener?.remove()
        listener = null
        c4Listener = null
        results = emptyList()
        c4Games = emptyList()
        store = null
        if (code == null) return
        val s = FamilyStore(code)
        store = s
        // Son 90 günün sonuçları (seri ve karşılaştırma için yeterli).
        val since = dayKey(System.currentTimeMillis() - 90L * 24 * 3600_000)
        listener = s.gameResults.whereGreaterThanOrEqualTo("day", since).addSnapshotListener { snap, _ ->
            if (snap != null) results = snap.documents.mapNotNull { GameMapping.from(it) }
        }
        c4Listener = s.connect4.orderBy("updatedAt", Query.Direction.DESCENDING).limit(60)
            .addSnapshotListener { snap, e ->
                if (snap != null) {
                    c4Games = snap.documents.mapNotNull { C4Mapping.from(it) }
                    c4Error = null
                } else if (e != null && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    c4Error = "Eşle Dört Taş için Firebase kurallarına 'connect4' eklenmeli."
                }
            }
    }

    override fun onCleared() {
        listener?.remove()
        c4Listener?.remove()
    }

    fun today(): String = dayKey(System.currentTimeMillis())

    fun resultOf(kind: GameKind, day: String, member: String): GameResult? =
        results.firstOrNull { it.kind == kind && it.day == day && it.memberId == member }

    fun todaysResults(kind: GameKind): List<GameResult> =
        results.filter { it.kind == kind && it.day == today() }.sortedBy { it.rank }

    private fun solvedDays(member: String) =
        results.filter { it.memberId == member && !it.failed }.map { it.day }.toSet()

    fun myStreak(): Int = streak(solvedDays(memberId), System.currentTimeMillis())

    fun streakOf(member: String): Int = streak(solvedDays(member), System.currentTimeMillis())

    /** Günün bulmacası ilk kez bittiğinde sonucu kaydeder. */
    fun saveDaily(kind: GameKind, seconds: Int, hints: Int, moves: Int = 0, failed: Boolean = false) {
        val s = store ?: return
        val r = GameResult(kind, today(), memberId, seconds, hints, System.currentTimeMillis(), moves, failed)
        if (resultOf(kind, r.day, memberId) != null) return
        s.gameResults.document(r.id).set(GameMapping.map(r))
    }

    // ------------------------------------------------------------------
    // Dört Taş: eşle
    // ------------------------------------------------------------------

    fun c4Active(opponent: String): C4Game? =
        c4Games.firstOrNull { !it.finished && it.involves(memberId) && it.involves(opponent) }

    fun c4MyTurnCount(): Int = c4Games.count { !it.finished && it.turn == memberId }

    fun c4Game(id: String): C4Game? = c4Games.firstOrNull { it.id == id }

    /** Yeni oyun açar (aynı rakiple süren oyun varsa onu döndürür). Başlayan kırmızı olur. */
    fun c4NewGame(opponent: String, iStart: Boolean): String? {
        c4Active(opponent)?.let { return it.id }
        val s = store ?: return null
        val ref = s.connect4.document()
        val first = if (iStart) memberId else opponent
        val second = if (iStart) opponent else memberId
        ref.set(C4Mapping.newGame(first, second, first, memberId, System.currentTimeMillis()))
            .addOnFailureListener { c4Error = "Oyun açılamadı: ${it.localizedMessage}" }
        return ref.id
    }

    fun c4Move(gameId: String, col: Int) {
        val s = store ?: return
        val ref = s.connect4.document(gameId)
        val me = memberId
        s.transaction { tx ->
            val g = C4Mapping.from(tx.get(ref)) ?: return@transaction null
            if (g.finished || g.turn != me) return@transaction null
            val p = g.playerOf(me)
            val row = ConnectFour.dropRow(g.board, col)
            if (p == 0 || row < 0) return@transaction null
            val nb = ConnectFour.play(g.board, col, p)!!
            val won = ConnectFour.winner(nb) == p
            val draw = !won && ConnectFour.isFull(nb)
            tx.update(
                ref,
                mapOf(
                    "board" to ConnectFour.encode(nb),
                    "turn" to if (won || draw) "" else g.opponentOf(me),
                    "finished" to (won || draw),
                    "winner" to if (won) me else "",
                    "moves" to g.moves + 1,
                    "lastIdx" to row * ConnectFour.COLS + col,
                    "lastBy" to me,
                    "updatedAt" to System.currentTimeMillis(),
                ),
            )
            null
        }.addOnFailureListener {
            c4Error = "Hamle gönderilemedi. İnternet bağlantınızı kontrol edin."
        }
    }

    fun c4Resign(gameId: String) {
        val s = store ?: return
        val g = c4Game(gameId) ?: return
        if (g.finished) return
        s.connect4.document(gameId).update(
            mapOf(
                "finished" to true,
                "winner" to g.opponentOf(memberId),
                "resigned" to true,
                "turn" to "",
                "lastBy" to memberId,
                "updatedAt" to System.currentTimeMillis(),
            ),
        )
    }

    fun c4Delete(gameId: String) {
        store?.connect4?.document(gameId)?.delete()
    }

    // ------------------------------------------------------------------
    // Dört Taş: bilgisayara karşı (yerel). Oyuncu kırmızı (1), bilgisayar sarı (2).
    // ------------------------------------------------------------------

    var cpuBoard by mutableStateOf(ConnectFour.empty())
        private set
    var cpuLevel by mutableStateOf(ConnectFour.Level.MEDIUM)
    var cpuHumanFirst by mutableStateOf(true)
    var cpuActive by mutableStateOf(false)
        private set
    var cpuThinking by mutableStateOf(false)
        private set
    var cpuLastIdx by mutableIntStateOf(-1)
        private set

    val cpuWinner: Int get() = ConnectFour.winner(cpuBoard)
    val cpuOver: Boolean get() = cpuWinner != 0 || ConnectFour.isFull(cpuBoard)

    /** Oyun bitince çağrılır: 1 oyuncu kazandı, 2 bilgisayar kazandı, 0 berabere. */
    var onCpuFinished: (Int) -> Unit = {}

    fun cpuStart() {
        cpuBoard = ConnectFour.empty()
        cpuLastIdx = -1
        cpuActive = true
        if (!cpuHumanFirst) cpuReply()
    }

    fun cpuQuit() {
        cpuActive = false
        cpuBoard = ConnectFour.empty()
        cpuLastIdx = -1
    }

    fun cpuPlay(col: Int) {
        if (cpuThinking || cpuOver) return
        val row = ConnectFour.dropRow(cpuBoard, col)
        val nb = ConnectFour.play(cpuBoard, col, 1) ?: return
        cpuLastIdx = row * ConnectFour.COLS + col
        cpuBoard = nb
        if (cpuOver) onCpuFinished(cpuWinner) else cpuReply()
    }

    private fun cpuReply() {
        cpuThinking = true
        val board = cpuBoard
        val level = cpuLevel
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            val col = withContext(Dispatchers.Default) { ConnectFour.bestMove(board, 2, level) }
            // Oyuncunun taşının düştüğü görülsün diye kısa bir bekleme.
            val wait = 450 - (System.currentTimeMillis() - started)
            if (wait > 0) delay(wait)
            cpuThinking = false
            if (cpuBoard !== board || !cpuActive) return@launch
            val row = ConnectFour.dropRow(board, col)
            val nb = ConnectFour.play(board, col, 2) ?: return@launch
            cpuLastIdx = row * ConnectFour.COLS + col
            cpuBoard = nb
            if (cpuOver) onCpuFinished(cpuWinner)
        }
    }
}
