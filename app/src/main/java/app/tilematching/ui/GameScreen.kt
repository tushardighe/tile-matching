package app.tilematching.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tilematching.GameViewModel
import app.tilematching.R
import app.tilematching.UiState
import app.tilematching.domain.Game
import app.tilematching.domain.Headline
import app.tilematching.domain.Mode
import app.tilematching.domain.Settings

/** Her one screen (PRD 5). Sizes are mockup pixels through [LocalScale]. */
@Composable
@Suppress("ModifierParameter") // [insets] goes on the layout only; the cards cover the whole screen.
fun GameScreen(state: UiState, vm: GameViewModel, insets: Modifier = Modifier) {
    val game = state.game
    Box(Modifier.fillMaxSize()) {
        if (game != null) Box(insets.fillMaxSize()) { GameLayout(game, state.settings, vm) }

        Card(visible = state.askNew, onOutside = vm::dismissNewGame) { NewGameCard(vm) }
        Card(visible = game?.finished == true, onOutside = {}) {
            // The card fades out after the next game is dealt, so it keeps the finished game's words.
            val done = remember { mutableStateOf(game) }
            if (game?.finished == true) done.value = game
            done.value?.let { WinCard(it, state.best[it.pairs], state.newBest, vm) }
        }
    }
}

@Composable
private fun GameLayout(game: Game, settings: Settings, vm: GameViewModel) {
    val s = LocalScale.current
    val rows = Arrangement.spacedBy(s.dp(18))
    val buttons = Arrangement.spacedBy(s.dp(12))
    BoxWithConstraints(Modifier.fillMaxSize().padding(s.dp(40))) {
        if (maxWidth > maxHeight) {
            // Landscape: the board is a square on the left, everything else a column on the right.
            val side = minOf(maxHeight, s.dp(770))
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(s.dp(36)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BoardView(game, vm::onTile, Modifier.size(side))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = rows) {
                    // The column is narrow, so the longest message may take a third line.
                    HeadlineRow(game, vm, messageLines = 3, Modifier.fillMaxWidth().height(s.dp(84)))
                    ProgressPanel(game, wide = false, Modifier.fillMaxWidth().weight(1f))
                    if (hasUndo(game) || settings.helpButton) {
                        Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = buttons) {
                            UndoAndHelp(game, settings, vm)
                        }
                    }
                    NewGameButton(vm, Modifier.fillMaxWidth().height(s.dp(100)))
                }
            }
        } else {
            // Portrait: one column. The board gives way before the progress panel drops under its 132.
            val others = s.dp(84 + 132 + 100) + s.dp(18) * 3
            val side = minOf(maxWidth, maxHeight - others).coerceAtLeast(0.dp)
            Column(Modifier.fillMaxSize(), verticalArrangement = rows, horizontalAlignment = Alignment.CenterHorizontally) {
                HeadlineRow(game, vm, messageLines = 2, Modifier.fillMaxWidth().height(s.dp(84)))
                BoardView(game, vm::onTile, Modifier.size(side))
                ProgressPanel(game, wide = true, Modifier.fillMaxWidth().weight(1f))
                Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = buttons) {
                    // Memory has no Undo, so its row is two equal buttons, or New game alone.
                    val both = hasUndo(game) && settings.helpButton
                    if (hasUndo(game) || settings.helpButton) {
                        Row(Modifier.weight(if (both) 3f else 2f).fillMaxHeight(), horizontalArrangement = buttons) {
                            UndoAndHelp(game, settings, vm)
                        }
                    }
                    NewGameButton(vm, Modifier.weight(2f).fillMaxHeight())
                }
            }
        }
    }
}

/** The game's name, or the message of the moment, with the flower on the right. */
@Composable
private fun HeadlineRow(game: Game, vm: GameViewModel, messageLines: Int, modifier: Modifier) {
    val s = LocalScale.current
    val message = when (game.headline) {
        Headline.Title -> null
        Headline.Pair -> R.string.message_pair
        Headline.Different -> R.string.message_different
        Headline.Hint -> if (game.mode == Mode.Memory) R.string.message_hint_memory else R.string.message_hint
        Headline.NotFree -> R.string.message_not_free
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val space = Modifier.weight(1f).fillMaxHeight().padding(end = s.dp(12))
        if (message == null) {
            FitText(stringResource(R.string.title), s.text(42, color = LocalAccent.current), space, align = Alignment.CenterStart)
        } else {
            FitText(stringResource(message), s.text(27, lineHeight = 1.1f), space, maxLines = messageLines, align = Alignment.CenterStart)
        }
        HoldFlower(s.dp(76), onHeld = vm::openSetup)
    }
}

/**
 * "n of 12" over "pairs found" (PRD 5.5). The memory game adds her turns beside it, or below it
 * when the panel is tall. The numerals are always Western.
 */
@Composable
private fun ProgressPanel(game: Game, wide: Boolean, modifier: Modifier) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(28))
    Box(
        modifier.background(Palette.White, shape).border(s.dp(4), Palette.SoftBorder, shape).padding(horizontal = s.dp(16)),
        contentAlignment = Alignment.Center,
    ) {
        val found = stringResource(R.string.found_of, game.found.toString(), game.pairs.toString())
        val pairs = stringResource(R.string.pairs_found)
        if (game.mode == Mode.Match) {
            Stat(found, pairs)
        } else {
            val turns = pluralStringResource(R.plurals.turns, game.turns)
            if (wide) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Stat(found, pairs, Modifier.weight(1f))
                    Stat(game.turns.toString(), turns, Modifier.weight(1f))
                }
            } else {
                Column(
                    Modifier.wrapContentHeight(unbounded = true),
                    verticalArrangement = Arrangement.spacedBy(s.dp(36)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Stat(found, pairs)
                    Stat(game.turns.toString(), turns)
                }
            }
        }
    }
}

/** A large figure over a small label. */
@Composable
private fun Stat(figure: String, label: String, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    // The two lines stay centred as a pair even when the panel is shorter than their line
    // boxes (portrait on the tablet), where a plain column would push the second line down.
    Column(
        modifier.wrapContentHeight(unbounded = true),
        verticalArrangement = Arrangement.spacedBy(s.dp(6)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            figure,
            style = s.text(64, lineHeight = 1f),
            maxLines = 1,
            // The mockup's line box is 64 high; the font's own is taller, so let it overhang.
            modifier = Modifier.height(s.dp(64)).wrapContentHeight(unbounded = true),
        )
        BasicText(
            label,
            style = s.text(28, weight = 700, color = Palette.SecondaryText),
            maxLines = 1,
            modifier = Modifier.height(s.dp(38)).wrapContentHeight(unbounded = true),
        )
    }
}

/** The memory game has no Undo: a tile she has seen cannot be unseen. */
private fun hasUndo(game: Game) = game.mode == Mode.Match

/** With Help me switched off in the sheet, or Undo absent, the other takes the whole space. */
@Composable
private fun RowScope.UndoAndHelp(game: Game, settings: Settings, vm: GameViewModel) {
    val fill = Modifier.weight(1f).fillMaxHeight()
    if (hasUndo(game)) ActionButton(stringResource(R.string.undo), vm::onUndo, fill)
    if (settings.helpButton) ActionButton(stringResource(R.string.help_me), vm::onHelp, fill)
}

@Composable
private fun NewGameButton(vm: GameViewModel, modifier: Modifier) {
    ActionButton(
        stringResource(R.string.new_game),
        vm::onNewGame,
        modifier,
        fill = LocalAccent.current,
        textColor = Palette.White,
        border = 0.dp,
    )
}

/** A centred white card over the dimmed screen, fading in and out over 150 ms. */
@Composable
private fun Card(visible: Boolean, onOutside: () -> Unit, content: @Composable () -> Unit) {
    val s = LocalScale.current
    AnimatedVisibility(visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.Scrim)
                .pointerInput(onOutside) { detectTapGestures { onOutside() } },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(s.dp(640))
                    .clip(RoundedCornerShape(s.dp(40)))
                    .background(Palette.White)
                    // Taps on the card itself are not taps outside it.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(s.dp(48)),
            ) { content() }
        }
    }
}

/** "Start a new game?": she picks one of the two games, or keeps the one she has. */
@Composable
private fun NewGameCard(vm: GameViewModel) {
    val s = LocalScale.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(20)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            stringResource(R.string.new_game_question),
            style = s.text(50, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.new_game_warning),
            style = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center),
        )
        GameChoice(vm, Modifier.padding(top = s.dp(12)))
        ActionButton(
            stringResource(R.string.keep_playing),
            vm::onKeepPlaying,
            Modifier.fillMaxWidth().height(s.dp(110)),
            fontPx = 34,
            radiusPx = 30,
        )
    }
}

/** The two games side by side. Each button starts that game at once. */
@Composable
private fun GameChoice(vm: GameViewModel, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    Row(modifier.fillMaxWidth().height(s.dp(110)), horizontalArrangement = Arrangement.spacedBy(s.dp(16))) {
        for ((mode, label) in listOf(Mode.Match to R.string.game_match, Mode.Memory to R.string.game_memory)) {
            ActionButton(
                stringResource(label),
                { vm.onConfirmNewGame(mode) },
                Modifier.weight(1f).fillMaxHeight(),
                fill = LocalAccent.current,
                textColor = Palette.White,
                border = 0.dp,
                fontPx = 34,
                radiusPx = 30,
            )
        }
    }
}

@Composable
private fun WinCard(game: Game, best: Int?, newBest: Boolean, vm: GameViewModel) {
    val s = LocalScale.current
    val small = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center)
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Flower(s.dp(140))
        BasicText(
            stringResource(R.string.well_done),
            style = s.text(60, color = LocalAccent.current, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        if (game.mode == Mode.Memory) {
            BasicText(pluralStringResource(R.plurals.finished_in_turns, game.turns, game.turns.toString()), style = small)
            if (newBest) {
                BasicText(stringResource(R.string.new_best), style = small.copy(color = Palette.Ink))
            } else if (best != null) {
                BasicText(pluralStringResource(R.plurals.best_turns, best, best.toString()), style = small)
            }
        } else {
            BasicText(stringResource(R.string.finished), style = small)
        }
        GameChoice(vm, Modifier.padding(top = s.dp(12)))
    }
}
