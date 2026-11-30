package app.tilematching.domain

import kotlin.random.Random

/** The three boards of PRD 6.1. Fewer pairs use the first shapes of the table and give larger tiles. */
enum class BoardSize(val pairs: Int, val columns: Int, val rows: Int) {
    Twelve(12, 6, 4),
    Eight(8, 4, 4),
    Six(6, 4, 3);

    val places: Int get() = columns * rows

    companion object {
        fun of(pairs: Int): BoardSize = entries.firstOrNull { it.pairs == pairs } ?: Twelve
    }
}

/** Lays out a new game: every shape in play on exactly two tiles, shuffled. */
object Deal {

    fun deal(size: BoardSize, rule: Rule, random: Random = Random.Default, mode: Mode = Mode.Match): Game {
        if (mode == Mode.Memory) {
            // Face down there are no ends of rows to see, so the rule does not apply. One tile starts face up.
            val mixed = (0 until size.pairs).flatMap { listOf(it, it) }.shuffled(random)
            return Game(
                size.columns, size.rows, Rule.Any, mixed, cleared = List(size.places) { false },
                selected = random.nextInt(size.places), mode = Mode.Memory,
            )
        }
        val shapes = when (rule) {
            Rule.Any -> (0 until size.pairs).flatMap { listOf(it, it) }.shuffled(random)
            Rule.EndsOfRows -> alongASolution(size, random)
        }
        return Game(size.columns, size.rows, rule, shapes, cleared = List(size.places) { false })
    }

    /**
     * Under the ends-of-rows rule the solution comes first and the tiles are dealt onto it. Starting
     * from a full board, two places that are free at that moment are taken away, again and again
     * until the board is empty; that is one valid order of play. The first two places taken get one
     * shape, the next two another, and so on, so the finished deal is that solution in reverse.
     *
     * Two free places always exist: only ends of rows are ever taken, so the tiles left in a row
     * stay together, a row with two or more has two free ends, and an even number of tiles cannot
     * leave a single one. And she cannot play herself into a corner: clearing a pair only ever
     * frees more tiles, so the next pair of this solution is always open to her.
     */
    private fun alongASolution(size: BoardSize, random: Random): List<Int> {
        val shapes = IntArray(size.places)
        val present = BooleanArray(size.places) { true }
        fun free(place: Int): Boolean {
            val column = place % size.columns
            return column == 0 || !present[place - 1] || column == size.columns - 1 || !present[place + 1]
        }
        for (shape in (0 until size.pairs).shuffled(random)) {
            val (first, second) = (0 until size.places).filter { present[it] && free(it) }.shuffled(random)
            shapes[first] = shape
            shapes[second] = shape
            present[first] = false
            present[second] = false
        }
        return shapes.toList()
    }
}
