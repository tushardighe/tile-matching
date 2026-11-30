package app.tilematching.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DealTest {

    @Test
    fun everyShapeInPlayIsOnExactlyTwoTiles() {
        for (size in BoardSize.entries) for (rule in Rule.entries) {
            val game = Deal.deal(size, rule, Random(1))
            assertEquals(size.columns, game.columns)
            assertEquals(size.rows, game.rows)
            assertEquals(size.places, game.shapes.size)
            assertEquals(size.pairs, game.pairs)
            // Fewer pairs use the first shapes of the table.
            for (shape in 0 until size.pairs) assertEquals(2, game.shapes.count { it == shape })
            assertTrue(game.cleared.none { it })
        }
    }

    @Test
    fun theBoardsAreThoseOfThePrd() {
        assertEquals(listOf(6 to 4, 4 to 4, 4 to 3), listOf(12, 8, 6).map { BoardSize.of(it).run { columns to rows } })
        assertEquals(BoardSize.Twelve, BoardSize.of(5))
    }

    @Test
    fun everyNewGameIsShuffled() {
        for (rule in Rule.entries) {
            assertNotEquals(Deal.deal(BoardSize.Twelve, rule, Random(1)).shapes, Deal.deal(BoardSize.Twelve, rule, Random(2)).shapes)
        }
    }

    /** PRD 13, test 7: fifty games under the ends-of-rows rule, played with Help me alone, all finish. */
    @Test
    fun fiftyEndsOfRowsGamesFinishWithHelpAlone() {
        for (size in BoardSize.entries) for (seed in 1..50) {
            var game = Deal.deal(size, Rule.EndsOfRows, Random(seed))
            var moves = 0
            while (!game.finished) {
                val helped = game.help()
                assertEquals("size $size, seed $seed: no free pair after $moves pairs", 2, helped.hint.size)
                assertTrue(helped.hint.all(helped::isFree))
                game = helped.tap(helped.hint[0]).tap(helped.hint[1])
                moves++
                assertEquals(moves, game.found)
            }
            assertEquals(size.pairs, moves)
        }
    }

    /** She can clear free pairs in any order she likes and still never get stuck. */
    @Test
    fun endsOfRowsGamesFinishInAnyOrderOfPlay() {
        for (seed in 1..200) {
            val random = Random(seed)
            var game = Deal.deal(BoardSize.Twelve, Rule.EndsOfRows, random)
            while (!game.finished) {
                val open = game.shapes.indices.filter { !game.cleared[it] && game.isFree(it) }
                val pairs = open.filter { a -> open.any { b -> b != a && game.shapes[a] == game.shapes[b] } }
                assertTrue("seed $seed: stuck after ${game.found} pairs", pairs.isNotEmpty())
                val first = pairs.random(random)
                val second = open.first { it != first && game.shapes[it] == game.shapes[first] }
                game = game.tap(first).tap(second)
            }
        }
    }
}
