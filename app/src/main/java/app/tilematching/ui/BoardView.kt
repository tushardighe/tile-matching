package app.tilematching.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.tilematching.R
import app.tilematching.domain.Game
import app.tilematching.domain.Mode

/** The twelve shapes of PRD 5.3: a name for screen readers and an SVG path on a 24-unit square. */
private val SHAPES: List<Pair<Int, String>> = listOf(
    R.string.shape_circle to "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18z",
    R.string.shape_square to "M4 4h16v16H4z",
    R.string.shape_triangle to "M12 3l10 18H2z",
    R.string.shape_star to "M12 2l3 7h7l-5.5 4.5 2 7.5-6.5-4.5L5.5 21l2-7.5L2 9h7z",
    R.string.shape_heart to "M12 21C5 15 2 11.5 2 8a5 5 0 0 1 10-1.5A5 5 0 0 1 22 8c0 3.5-3 7-10 13z",
    R.string.shape_plus to "M9 3h6v6h6v6h-6v6H9v-6H3V9h6z",
    R.string.shape_moon to "M15 3a9 9 0 1 0 6 15A8 8 0 0 1 15 3z",
    R.string.shape_ring to "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zm0 5a4 4 0 1 1 0 8a4 4 0 0 1 0-8z",
    R.string.shape_house to "M12 3l10 9h-3v9H5v-9H2z",
    R.string.shape_arrow to "M12 2l9 10h-5v10H8V12H3z",
    R.string.shape_two_bars to "M3 4h18v6H3zM3 14h18v6H3z",
    R.string.shape_cross to "M6 3l6 6 6-6 3 3-6 6 6 6-3 3-6-6-6 6-3-3 6-6-6-6z",
)

private val PATHS: List<Path> by lazy {
    SHAPES.map { (_, data) -> PathParser().parsePathString(data).toPath().apply { fillType = PathFillType.EvenOdd } }
}

/**
 * The ways a tile can look (PRD 5.2 and 6.2). Each differs in frame and shadow, not only in colour.
 * [Back] and [BackChosen] are the face-down tile of the memory game, plain and pointed at by Help me.
 */
private enum class Look { Plain, Chosen, Blocked, Back, BackChosen }

/** The grid of tiles. A cleared tile leaves its place empty; nothing moves or closes up. */
@Composable
fun BoardView(game: Game, onTile: (Int) -> Unit, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    val gap = Arrangement.spacedBy(s.dp(12))
    Column(modifier, verticalArrangement = gap) {
        for (row in 0 until game.rows) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = gap) {
                for (column in 0 until game.columns) {
                    val place = row * game.columns + column
                    key(place) {
                        Tile(
                            shape = game.shapes[place],
                            look = when {
                                !game.isFaceUp(place) -> if (game.isHighlighted(place)) Look.BackChosen else Look.Back
                                game.isHighlighted(place) -> Look.Chosen
                                game.isFree(place) -> Look.Plain
                                else -> Look.Blocked
                            },
                            cleared = game.cleared[place],
                            linger = game.mode == Mode.Memory,
                            onClick = { onTile(place) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

/** One tile. When its pair is found it fades out over 300 ms, face up and looking chosen; Undo fades it back in. */
@Composable
private fun Tile(shape: Int, look: Look, cleared: Boolean, linger: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val s = LocalScale.current
    val accent = LocalAccent.current
    // In the memory game the pair stays in view for a moment first, so she sees the tile she turned.
    val wait = if (cleared && linger) 500 else 0
    val alpha by animateFloatAsState(if (cleared) 0f else 1f, tween(300, delayMillis = wait), label = "tile")
    Box(modifier) {
        if (alpha > 0f) {
            val shown = if (cleared) Look.Chosen else look
            // A face-down tile does not give its shape away to a screen reader either.
            val faceDown = shown == Look.Back || shown == Look.BackChosen
            val name = stringResource(if (faceDown) R.string.tile_face_down else SHAPES[shape].first)
            Pressable(onClick, Modifier.matchParentSize().semantics { contentDescription = name }, enabled = !cleared) {
                Canvas(Modifier.matchParentSize()) {
                    if (alpha < 1f) {
                        // The shadow hangs below the tile, so the fading layer is taller than the tile.
                        val bounds = Rect(0f, 0f, size.width, size.height + s.dp(6).toPx())
                        drawIntoCanvas { canvas ->
                            canvas.saveLayer(bounds, Paint().apply { this.alpha = alpha })
                            drawTile(PATHS[shape], shown, s, accent)
                            canvas.restore()
                        }
                    } else {
                        drawTile(PATHS[shape], shown, s, accent)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawTile(path: Path, look: Look, s: Scale, accent: Color) {
    val radius = s.dp(20).toPx()
    val chosen = look == Look.Chosen || look == Look.BackChosen
    val border = s.dp(if (chosen) 8 else 4).toPx()
    // A solid shadow 6 below, on a plain tile only.
    if (look == Look.Plain || look == Look.Back) drawRoundRect(Palette.Ink, Offset(0f, s.dp(6).toPx()), size, CornerRadius(radius))
    drawRoundRect(
        color = when (look) {
            Look.Plain -> Palette.White
            Look.Chosen, Look.BackChosen -> Palette.Selected
            Look.Blocked -> Palette.PalePink
            // Dark where a face-up tile is white, so the two differ in more than hue.
            Look.Back -> accent
        },
        cornerRadius = CornerRadius(radius),
    )
    drawRoundRect(
        color = if (look == Look.Blocked) Palette.SoftLine else Palette.Ink,
        topLeft = Offset(border / 2, border / 2),
        size = Size(size.width - border, size.height - border),
        cornerRadius = CornerRadius(radius - border / 2),
        style = Stroke(
            width = border,
            pathEffect = if (look == Look.Blocked) {
                PathEffect.dashPathEffect(floatArrayOf(s.dp(12).toPx(), s.dp(8).toPx()))
            } else null,
        ),
    )
    if (look == Look.Back || look == Look.BackChosen) {
        // The back of a tile: a small flower where the shape would be.
        val flower = size.width * 0.5f
        drawFlower(Offset((size.width - flower) / 2f, (size.height - flower) / 2f), flower, centre = Palette.White)
        return
    }
    // The shape: 78 percent of the tile's width, centred.
    val side = size.width * 0.78f
    withTransform({
        translate((size.width - side) / 2f, (size.height - side) / 2f)
        scale(side / 24f, side / 24f, pivot = Offset.Zero)
    }) {
        drawPath(path, Palette.Ink, alpha = if (look == Look.Blocked) 0.35f else 1f)
    }
}
