package app.tilematching.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Which tiles may be chosen (PRD 6.2). */
@Serializable
enum class Rule(val key: String) { Any("any"), EndsOfRows("ends_of_rows") }

/** What the headline shows: the game's name, or one of the four messages. */
@Serializable
enum class Headline { Title, Pair, Different, Hint, NotFree }

/** Two places whose tiles were cleared together. */
@Serializable
data class Match(val first: Int, val second: Int)

/**
 * The whole saved state of the game in progress (PRD 11). Places are numbered row by row from the
 * top left. Immutable: every action returns the new game, or the same instance when it does nothing.
 */
@Serializable
data class Game(
    val columns: Int,
    val rows: Int,
    val rule: Rule,
    /** The shape on every place, as an index into the table of PRD 5.3. */
    val shapes: List<Int>,
    val cleared: List<Boolean>,
    /** Every pair cleared so far, oldest first. */
    val history: List<Match> = emptyList(),
    val selected: Int = NONE,
    /** The two places Help me is pointing at, or empty. */
    val hint: List<Int> = emptyList(),
    val headline: Headline = Headline.Title,
) {
    val pairs: Int get() = shapes.size / 2
    val found: Int get() = history.size
    val finished: Boolean get() = cleared.all { it }

    /** Under [Rule.EndsOfRows], a tile is free when the place to its left or right is empty or the edge. */
    fun isFree(place: Int): Boolean {
        if (rule == Rule.Any) return true
        val column = place % columns
        return column == 0 || cleared[place - 1] || column == columns - 1 || cleared[place + 1]
    }

    /** Selected by her, or suggested by Help me: the two look the same. */
    fun isHighlighted(place: Int): Boolean = place == selected || place in hint

    fun tap(place: Int): Game {
        if (place !in shapes.indices || cleared[place]) return this
        if (!isFree(place)) return copy(hint = emptyList(), headline = Headline.NotFree)
        // While she taps the two suggested tiles, the suggestion and its message stay up.
        val keptHint = if (place in hint) hint else emptyList()
        val quiet = if (keptHint.isEmpty()) Headline.Title else Headline.Hint
        return when {
            selected == NONE -> copy(selected = place, hint = keptHint, headline = quiet)
            selected == place -> copy(selected = NONE, hint = keptHint, headline = quiet)
            shapes[selected] == shapes[place] -> {
                val gone = cleared.toMutableList()
                gone[selected] = true
                gone[place] = true
                copy(
                    cleared = gone,
                    history = history + Match(selected, place),
                    selected = NONE,
                    hint = emptyList(),
                    headline = if (gone.all { it }) Headline.Title else Headline.Pair,
                )
            }
            else -> copy(selected = place, hint = emptyList(), headline = Headline.Different)
        }
    }

    /** Points at two tiles that match and can both be chosen. She still taps them herself (PRD 5.6). */
    fun help(): Game {
        val pair = freePair() ?: return this
        return copy(selected = NONE, hint = pair, headline = Headline.Hint)
    }

    private fun freePair(): List<Int>? {
        val open = shapes.indices.filter { !cleared[it] && isFree(it) }
        // If she has already chosen a tile, show her its partner when that is free too.
        if (selected in open) {
            open.firstOrNull { it != selected && shapes[it] == shapes[selected] }?.let {
                return listOf(selected, it).sorted()
            }
        }
        for (a in open) {
            open.firstOrNull { it > a && shapes[it] == shapes[a] }?.let { return listOf(a, it) }
        }
        return null
    }

    /** Brings back the last pair she cleared (PRD 5.7). */
    fun undo(): Game {
        val last = history.lastOrNull() ?: return this
        val back = cleared.toMutableList()
        back[last.first] = false
        back[last.second] = false
        return copy(
            cleared = back,
            history = history.dropLast(1),
            selected = NONE,
            hint = emptyList(),
            headline = Headline.Title,
        )
    }

    companion object {
        const val NONE = -1
    }
}

/** Saves and restores a [Game] as JSON. A save that is damaged in any way reads as null. */
object GameCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(game: Game): String = json.encodeToString(Game.serializer(), game)

    fun decode(text: String): Game? = try {
        json.decodeFromString(Game.serializer(), text).takeIf(::valid)
    } catch (_: Exception) {
        null
    }

    private fun valid(game: Game): Boolean {
        val size = BoardSize.entries.firstOrNull { it.columns == game.columns && it.rows == game.rows } ?: return false
        val places = 0 until size.places
        if (game.shapes.size != size.places || game.cleared.size != size.places) return false
        // Each shape in play sits on exactly two tiles.
        if ((0 until size.pairs).any { shape -> game.shapes.count { it == shape } != 2 }) return false

        // The cleared tiles are exactly the pairs in the undo history.
        val undone = game.history.flatMap { listOf(it.first, it.second) }
        if (undone.any { it !in places } || undone.toSet().size != undone.size) return false
        if (game.history.any { game.shapes[it.first] != game.shapes[it.second] }) return false
        if (places.any { game.cleared[it] != (it in undone) }) return false

        if (game.selected != Game.NONE && (game.selected !in places || game.cleared[game.selected])) return false
        if (game.hint.isNotEmpty()) {
            if (game.hint.size != 2 || game.hint.any { it !in places || game.cleared[it] }) return false
            if (game.hint[0] == game.hint[1] || game.shapes[game.hint[0]] != game.shapes[game.hint[1]]) return false
        }
        return true
    }
}
