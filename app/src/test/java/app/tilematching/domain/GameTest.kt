package app.tilematching.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameTest {

    /** The mockup's fixed 6 x 4 board. Shape 3 is on places 0 and 14, shape 7 on 1 and 21. */
    private val shapes = listOf(3, 7, 0, 10, 5, 1, 8, 2, 11, 4, 9, 6, 0, 9, 3, 6, 2, 10, 5, 11, 1, 7, 4, 8)

    private fun game(rule: Rule = Rule.Any) = Game(6, 4, rule, shapes, List(24) { false })

    @Test
    fun tappingATileSelectsItAndTappingItAgainDeselects() {
        val one = game().tap(0)
        assertEquals(0, one.selected)
        assertEquals(Headline.Title, one.headline)
        assertEquals(Game.NONE, one.tap(0).selected)
    }

    @Test
    fun twoTilesWithTheSameShapeClearAndTheCountGoesUp() {
        val after = game().tap(0).tap(14)
        assertTrue(after.cleared[0] && after.cleared[14])
        assertEquals(22, after.cleared.count { !it })
        assertEquals(1, after.found)
        assertEquals(12, after.pairs)
        assertEquals(Game.NONE, after.selected)
        assertEquals(Headline.Pair, after.headline)
    }

    @Test
    fun twoDifferentTilesShowTheMessageAndTheSecondBecomesSelected() {
        val after = game().tap(0).tap(1)
        assertEquals(1, after.selected)
        assertEquals(Headline.Different, after.headline)
        assertEquals(0, after.found)
        assertTrue(after.cleared.none { it })
        // The message stays until her next tap.
        assertEquals(Headline.Title, after.tap(1).headline)
    }

    @Test
    fun aClearedPlaceIgnoresTaps() {
        val after = game().tap(0).tap(14)
        assertSame(after, after.tap(0))
    }

    @Test
    fun helpHighlightsAMatchingPairWithoutClearingIt() {
        val helped = game().help()
        assertEquals(2, helped.hint.size)
        assertEquals(helped.shapes[helped.hint[0]], helped.shapes[helped.hint[1]])
        assertTrue(helped.hint.all(helped::isHighlighted))
        assertEquals(Headline.Hint, helped.headline)
        assertTrue(helped.cleared.none { it })
        assertEquals(0, helped.found)
    }

    @Test
    fun helpShowsThePartnerOfTheTileSheHasChosen() {
        val helped = game().tap(1).help()
        assertEquals(listOf(1, 21), helped.hint)
        assertEquals(Game.NONE, helped.selected)
    }

    @Test
    fun theSuggestionStaysWhileSheTapsTheTwoTiles() {
        val helped = game().help()
        val (a, b) = helped.hint
        val first = helped.tap(a)
        assertEquals(listOf(a, b), first.hint)
        assertEquals(Headline.Hint, first.headline)
        val second = first.tap(b)
        assertTrue(second.cleared[a] && second.cleared[b])
        assertTrue(second.hint.isEmpty())
    }

    @Test
    fun tappingAnotherTileDropsTheSuggestion() {
        val helped = game().help()
        val other = (0 until 24).first { it !in helped.hint }
        val after = helped.tap(other)
        assertTrue(after.hint.isEmpty())
        assertEquals(other, after.selected)
    }

    @Test
    fun undoRestoresTheLastPairToItsPlaces() {
        val start = game()
        val two = start.tap(0).tap(14).tap(1).tap(21)
        assertEquals(2, two.found)
        val one = two.undo()
        assertFalse(one.cleared[1] || one.cleared[21])
        assertTrue(one.cleared[0] && one.cleared[14])
        assertEquals(1, one.found)
        val none = one.undo()
        assertEquals(start, none)
        assertSame(none, none.undo())
    }

    @Test
    fun clearingTheLastPairFinishesTheGame() {
        var game = game()
        repeat(12) {
            assertFalse(game.finished)
            val (a, b) = game.help().hint
            game = game.tap(a).tap(b)
        }
        assertTrue(game.finished)
        assertEquals(12, game.found)
        assertSame(game, game.help())
    }

    @Test
    fun underEndsOfRowsOnlyTheEndsCanBeChosen() {
        val game = game(Rule.EndsOfRows)
        assertTrue(game.isFree(0) && game.isFree(5) && game.isFree(6) && game.isFree(23))
        assertFalse(game.isFree(1) || game.isFree(4) || game.isFree(14))

        val blocked = game.tap(0).tap(14)
        assertEquals(Headline.NotFree, blocked.headline)
        assertEquals(0, blocked.selected)
        assertEquals(0, blocked.found)
    }

    @Test
    fun underEndsOfRowsClearingATileFreesItsNeighbour() {
        // Shape 8 is on places 6 and 23, both at the end of a row.
        val after = game(Rule.EndsOfRows).tap(6).tap(23)
        assertTrue(after.cleared[6] && after.cleared[23])
        assertTrue(after.isFree(7) && after.isFree(22))
        assertFalse(after.isFree(8))
    }

    @Test
    fun underEndsOfRowsHelpOnlySuggestsFreePairs() {
        val helped = game(Rule.EndsOfRows).help()
        assertEquals(listOf(6, 23), helped.hint)
    }

    @Test
    fun aSavedGameComesBackExactly() {
        val game = game(Rule.EndsOfRows).tap(6).tap(23).tap(0).help()
        assertEquals(game, GameCodec.decode(GameCodec.encode(game)))
        val selected = game().tap(0).tap(14).tap(3)
        assertEquals(selected, GameCodec.decode(GameCodec.encode(selected)))
    }

    @Test
    fun everyBoardSizeSurvivesSaving() {
        for (size in BoardSize.entries) for (rule in Rule.entries) {
            val game = Deal.deal(size, rule, Random(7))
            assertNotNull(GameCodec.decode(GameCodec.encode(game)))
        }
    }

    @Test
    fun aDamagedSaveReadsAsNothing() {
        val good = GameCodec.encode(game().tap(0).tap(14))
        assertNull(GameCodec.decode(""))
        assertNull(GameCodec.decode("not json"))
        assertNull(GameCodec.decode(good.dropLast(10)))
        // A third tile of one shape.
        assertNull(GameCodec.decode(GameCodec.encode(game().copy(shapes = shapes.toMutableList().also { it[1] = 3 }))))
        // A cleared tile that is not in the undo history.
        assertNull(GameCodec.decode(GameCodec.encode(game().copy(cleared = List(24) { it == 0 }))))
        // A selection off the board, and a board of the wrong size.
        assertNull(GameCodec.decode(GameCodec.encode(game().copy(selected = 24))))
        assertNull(GameCodec.decode(GameCodec.encode(game().copy(columns = 8, rows = 3))))
    }

    // ---- The memory game ----

    /** The same board face down, with place 0 (shape 3, partner on 14) turned up. */
    private fun memory() = Game(6, 4, Rule.Any, shapes, List(24) { false }, selected = 0, mode = Mode.Memory)

    @Test
    fun inMemoryOnlyOneTileIsFaceUp() {
        val game = memory()
        assertEquals(listOf(0), (0 until 24).filter(game::isFaceUp))
        assertTrue((0 until 24).all(game().copy(selected = 0)::isFaceUp))
        assertTrue((0 until 24).none(game::isHighlighted))
    }

    @Test
    fun turningADifferentTilePutsTheFirstBackDown() {
        val after = memory().tap(1)
        assertEquals(listOf(1), (0 until 24).filter(after::isFaceUp))
        assertEquals(1, after.turns)
        assertEquals(0, after.found)
        assertEquals(Headline.Title, after.headline)
        // The tile that is already up is not a turn.
        assertSame(after, after.tap(1))
    }

    @Test
    fun turningThePartnerMakesAPairAndTheAppTurnsUpAnother() {
        val after = memory().tap(1).tap(21, Random(3))
        assertTrue(after.cleared[1] && after.cleared[21])
        assertEquals(1, after.found)
        assertEquals(2, after.turns)
        assertEquals(Headline.Pair, after.headline)
        assertTrue(after.selected != Game.NONE && !after.cleared[after.selected])
        assertEquals(1, (0 until 24).count { !after.cleared[it] && after.isFaceUp(it) })
    }

    @Test
    fun inMemoryHelpPointsAtThePartnerWhichStaysFaceDown() {
        val helped = memory().help()
        assertEquals(listOf(0, 14), helped.hint)
        assertEquals(0, helped.selected)
        assertFalse(helped.isFaceUp(14))
        assertTrue(helped.isHighlighted(14))
        assertEquals(0, helped.turns)
        assertSame(helped, helped.help())
        assertTrue(helped.tap(14).cleared[14])
        // Turning another tile instead drops the suggestion.
        assertTrue(helped.tap(5).hint.isEmpty())
    }

    @Test
    fun memoryHasNoUndoAndIgnoresTheRowRule() {
        val after = memory().tap(14)
        assertSame(after, after.undo())
        assertTrue((0 until 24).all(memory().copy(rule = Rule.EndsOfRows)::isFree))
    }

    @Test
    fun aMemoryGameFinishesAndCountsEveryTurn() {
        for (size in BoardSize.entries) {
            val random = Random(size.pairs)
            var game = Deal.deal(size, Rule.EndsOfRows, random, Mode.Memory)
            assertEquals(Mode.Memory, game.mode)
            assertEquals(Rule.Any, game.rule)
            var taps = 0
            while (!game.finished) {
                // One wrong tile, then its partner straight away.
                val wrong = game.shapes.indices.firstOrNull {
                    !game.cleared[it] && it != game.selected && game.shapes[it] != game.shapes[game.selected]
                }
                if (wrong != null) {
                    game = game.tap(wrong, random)
                    taps++
                    assertEquals(wrong, game.selected)
                }
                val partner = game.shapes.indices.first { it != game.selected && game.shapes[it] == game.shapes[game.selected] }
                game = game.tap(partner, random)
                taps++
                assertEquals(taps, game.turns)
                assertEquals(game, GameCodec.decode(GameCodec.encode(game)))
            }
            assertEquals(size.pairs, game.found)
            assertEquals(Game.NONE, game.selected)
        }
    }

    @Test
    fun aSaveFromBeforeTheMemoryGameStillOpens() {
        val old = """{"columns":4,"rows":3,"rule":"Any","shapes":[0,0,1,1,2,2,3,3,4,4,5,5],"cleared":[false,false,false,false,false,false,false,false,false,false,false,false]}"""
        val game = GameCodec.decode(old)!!
        assertEquals(Mode.Match, game.mode)
        assertEquals(0, game.turns)
    }
}
