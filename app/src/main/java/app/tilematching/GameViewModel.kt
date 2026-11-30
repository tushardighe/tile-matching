package app.tilematching

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tilematching.domain.BoardSize
import app.tilematching.domain.Deal
import app.tilematching.domain.FetchError
import app.tilematching.domain.Game
import app.tilematching.domain.GameCodec
import app.tilematching.domain.Mode
import app.tilematching.domain.SettingLine
import app.tilematching.domain.Settings
import app.tilematching.domain.SheetCache
import app.tilematching.domain.SheetSettings
import app.tilematching.platform.FetchResult
import app.tilematching.platform.SheetFetcher
import app.tilematching.platform.Sounds
import app.tilematching.platform.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { Game, Setup }

/** What the Setup screen shows about the sheet. */
data class SetupState(
    val link: String = "",
    val fetching: Boolean = false,
    val fetchedAt: Long = 0,
    val error: FetchError? = null,
    val lines: List<SettingLine> = emptyList(),
)

data class UiState(
    /** Null only for the moment it takes to read the saved game. */
    val game: Game? = null,
    val settings: Settings = Settings(),
    val screen: Screen = Screen.Game,
    /** The "Start a new game?" card is showing. */
    val askNew: Boolean = false,
    val setup: SetupState = SetupState(),
    /** Her fewest turns in a finished Memory game, by number of pairs. */
    val best: Map<Int, Int> = emptyMap(),
    /** The Memory game just finished beat the best before it. */
    val newBest: Boolean = false,
)

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(app)
    private val sounds = Sounds()

    // Saves run one at a time, in order, and are not cancelled when the screen goes away.
    private val saver = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var sheet = SheetCache()
    private var loaded = false
    private var fetch: Job? = null
    private val lastTap = HashMap<String, Long>()

    init {
        viewModelScope.launch {
            val (cache, saved, best) = withContext(Dispatchers.IO) {
                Triple(storage.readSheet(), storage.readGame(), storage.readBest())
            }
            sheet = cache
            _state.update { it.copy(best = best) }
            publishSheet()
            loaded = true
            // No save, or a damaged one, gives a fresh game without a word (PRD 11).
            val game = saved?.let(GameCodec::decode)
            if (game != null) _state.update { it.copy(game = game) } else newGame()
            fetchIfStale()
        }
    }

    // ---- Playing ----

    fun onTile(place: Int) = play("tile$place") { it.tap(place) }

    fun onUndo() = play("undo") { it.undo() }

    fun onHelp() = play("help") { it.help() }

    /** Applies one tap of hers. A tap that changes nothing makes no sound and saves nothing. */
    private fun play(control: String, change: (Game) -> Game) {
        val before = _state.value
        val game = before.game ?: return
        if (game.finished || !accept(control)) return
        val next = change(game)
        if (next === game) return
        _state.update { it.copy(game = next) }
        click()
        if (next.finished && before.settings.sounds) sounds.chime()
        if (next.finished && next.mode == Mode.Memory) recordBest(next)
        save(next)
    }

    private fun recordBest(game: Game) {
        val before = _state.value.best[game.pairs]
        if (before != null && before <= game.turns) return
        val best = _state.value.best + (game.pairs to game.turns)
        // The first game ever finished sets the best without being called a new one.
        _state.update { it.copy(best = best, newBest = before != null) }
        saver.launch { storage.writeBest(best) }
    }

    fun onNewGame() {
        val game = _state.value.game ?: return
        if (!accept("new")) return
        click()
        if (game.finished) newGame(game.mode) else _state.update { it.copy(askNew = true) }
    }

    fun onKeepPlaying() {
        if (!_state.value.askNew || !accept("keep")) return
        click()
        dismissNewGame()
    }

    /** Tapping outside the card, or system Back. */
    fun dismissNewGame() = _state.update { it.copy(askNew = false) }

    /** She chose one of the two games on a card. */
    fun onConfirmNewGame(mode: Mode) {
        if (!accept("confirm")) return
        click()
        newGame(mode)
    }

    /** Debounce: a second tap on the same control within 300 ms is ignored (PRD 5). */
    private fun accept(control: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val last = lastTap[control]
        if (last != null && now - last < DEBOUNCE_MILLIS) return false
        lastTap[control] = now
        return true
    }

    private fun click() {
        if (_state.value.settings.sounds) sounds.click()
    }

    /** The number of pairs and the rule are read here and nowhere else, so they never change a game in progress. */
    private fun newGame(mode: Mode = Mode.Match) {
        val settings = _state.value.settings
        val game = Deal.deal(BoardSize.of(settings.pairs), settings.rule, mode = mode)
        _state.update { it.copy(game = game, askNew = false, newBest = false) }
        save(game)
    }

    private fun save(game: Game) {
        saver.launch { storage.writeGame(GameCodec.encode(game)) }
    }

    // ---- Setup and the settings sheet ----

    fun openSetup() = _state.update { it.copy(screen = Screen.Setup, askNew = false) }

    fun closeSetup() = _state.update { it.copy(screen = Screen.Game) }

    fun onSaveLink(text: String) {
        val link = text.trim()
        fetch?.cancel()
        // With the link removed there is no sheet, so the game returns to the defaults.
        sheet = if (link.isEmpty()) SheetCache() else sheet.copy(link = link, error = null)
        persistSheet()
        publishSheet(fetching = false)
        fetchNow()
    }

    fun onRefresh() = fetchNow()

    /**
     * The admin sets or clears her best Memory scores, for instance after testing. [entries] maps a
     * number of pairs to the turns to keep, or to null to clear it. A game cannot be finished in
     * fewer turns than it has pairs, so a smaller number is not kept.
     */
    fun onSaveBest(entries: Map<Int, Int?>) {
        val best = _state.value.best.toMutableMap()
        for ((pairs, turns) in entries) {
            if (turns == null) best.remove(pairs) else if (turns >= pairs) best[pairs] = turns
        }
        _state.update { it.copy(best = best.toMap(), newBest = false) }
        saver.launch { storage.writeBest(best) }
    }

    /** The app came to the foreground (PRD 8.3). */
    fun onForegrounded() {
        if (loaded) fetchIfStale()
    }

    private fun fetchIfStale() {
        val age = System.currentTimeMillis() - sheet.fetchedAt
        if (age > STALE_MILLIS || age < 0) fetchNow()
    }

    private fun fetchNow() {
        val link = sheet.link
        if (link.isEmpty() || fetch?.isActive == true) return
        val url = SheetSettings.fetchUrl(link)
        if (url == null) {
            sheet = sheet.copy(error = FetchError.BadLink)
            persistSheet()
            publishSheet()
            return
        }
        fetch = viewModelScope.launch {
            publishSheet(fetching = true)
            val result = withContext(Dispatchers.IO) { SheetFetcher.fetch(url) }
            sheet = when (result) {
                is FetchResult.Ok ->
                    // Google answers with the first tab when there is none named Tiles, so a tab
                    // holding no setting at all is an error, and the last good settings stay.
                    if (SheetSettings.parse(result.text).recognised) {
                        sheet.copy(csv = result.text, fetchedAt = System.currentTimeMillis(), error = null)
                    } else {
                        sheet.copy(error = FetchError.NoTilesTab)
                    }
                FetchResult.Unreachable -> sheet.copy(error = FetchError.Unreachable)
                FetchResult.NotASheet -> sheet.copy(error = FetchError.NotShared)
            }
            persistSheet()
            publishSheet(fetching = false)
        }
    }

    private fun persistSheet() {
        val cache = sheet
        saver.launch { storage.writeSheet(cache) }
    }

    /** Puts the settings now in force, and what Setup says about them, on screen. */
    private fun publishSheet(fetching: Boolean = _state.value.setup.fetching) {
        val report = SheetSettings.parse(sheet.csv)
        _state.update {
            it.copy(
                settings = report.settings,
                setup = SetupState(sheet.link, fetching, sheet.fetchedAt, sheet.error, report.lines),
            )
        }
    }

    override fun onCleared() {
        sounds.release()
    }

    private companion object {
        const val DEBOUNCE_MILLIS = 300L
        const val STALE_MILLIS = 15 * 60 * 1000L
    }
}
