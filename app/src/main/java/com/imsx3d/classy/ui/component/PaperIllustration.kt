package com.imsx3d.classy.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyTheme

internal enum class PaperScene { DayOff, Done, Notebook, Imported, Graduation, Draft, Offline }

@Composable
internal fun PaperIllustration(
    scene: PaperScene, width: Dp = 144.dp,
    ink: Color = ClassyTheme.colors.contentPrimary,
    page: Color = ClassyTheme.colors.page,
    accent: Color = ClassyTheme.colors.accent,
) {
    Canvas(Modifier.width(width).aspectRatio(1.6f)) {
        scale(size.width / 160f, pivot = Offset.Zero) {
            val line = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val dash = Stroke(1.6f, cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f)))
            fun trail(block: Path.() -> Unit) = drawPath(Path().apply(block), ink.copy(alpha = .48f), style = dash)
            fun paper(block: Path.() -> Unit) {
                val path = Path().apply(block)
                drawPath(path, page)
                drawPath(path, ink, style = line)
            }
            fun plane() {
                drawPath(Path().apply {
                    moveTo(87f, 22f); lineTo(139f, 7f); lineTo(119f, 46f); lineTo(108f, 35f)
                    lineTo(99f, 41f); lineTo(100f, 29f); close()
                }, accent)
                drawPath(Path().apply {
                    moveTo(100f, 29f); lineTo(139f, 7f); lineTo(105f, 32f); lineTo(99f, 41f); close()
                }, page.copy(alpha = .65f))
            }
            drawCircle(accent.copy(alpha = .09f), 43f, Offset(79f, 49f))
            drawCircle(accent.copy(alpha = .45f), 3f, Offset(32f, 25f))
            drawCircle(ink.copy(alpha = .36f), 1.6f, Offset(132f, 59f))
            when (scene) {
                PaperScene.DayOff -> {
                    trail {
                        moveTo(73f, 75f)
                        cubicTo(5f, 55f, 41f, 18f, 59f, 41f)
                        cubicTo(74f, 62f, 30f, 52f, 61f, 30f)
                    }
                    plane()
                    val book = Path().apply {
                        moveTo(34f, 68f); quadraticTo(55f, 65f, 78f, 77f)
                        quadraticTo(99f, 65f, 121f, 68f); lineTo(131f, 85f)
                        quadraticTo(104f, 81f, 78f, 93f); quadraticTo(50f, 81f, 24f, 85f); close()
                    }
                    drawPath(book, page)
                    drawPath(book, ink, style = Stroke(2f))
                    drawLine(ink, Offset(78f, 77f), Offset(78f, 93f), 2f)
                    drawPath(Path().apply {
                        moveTo(22f, 90f); quadraticTo(49f, 86f, 74f, 97f)
                        lineTo(82f, 97f); quadraticTo(107f, 86f, 134f, 90f)
                    }, accent, style = Stroke(3f, cap = StrokeCap.Round))
                }
                PaperScene.Done -> {
                    trail { moveTo(30f, 56f); quadraticTo(42f, 13f, 84f, 21f) }
                    drawPath(Path().apply {
                        moveTo(107f, 9f); cubicTo(84f, 10f, 84f, 45f, 107f, 45f)
                        quadraticTo(119f, 44f, 124f, 33f); quadraticTo(100f, 37f, 107f, 9f)
                    }, accent)
                    paper {
                        moveTo(44f, 66f); lineTo(120f, 66f); lineTo(120f, 81f); lineTo(44f, 81f)
                        cubicTo(33f, 81f, 33f, 66f, 44f, 66f); close()
                    }
                    paper {
                        moveTo(39f, 68f); lineTo(59f, 43f); lineTo(109f, 43f); lineTo(121f, 66f)
                        lineTo(45f, 66f); quadraticTo(41f, 66f, 39f, 68f); close()
                    }
                    drawPath(Path().apply {
                        moveTo(84f, 66f); lineTo(95f, 66f); lineTo(95f, 89f); lineTo(89f, 84f); lineTo(84f, 89f); close()
                    }, accent)
                }
                PaperScene.Notebook, PaperScene.Draft -> {
                    val notebook = scene == PaperScene.Notebook
                    trail { moveTo(25f, 70f); cubicTo(49f, 96f, 134f, 71f, 126f, 26f) }
                    rotate(if (notebook) -8f else 7f, pivot = Offset(80f, 50f)) {
                        if (notebook) drawRoundRect(accent, Offset(56f, 17f), Size(58f, 73f), CornerRadius(5f))
                        paper {
                            moveTo(49f, 12f); lineTo(96f, 12f); lineTo(109f, 25f)
                            lineTo(109f, 85f); lineTo(49f, 85f); close()
                        }
                        drawPath(Path().apply { moveTo(96f, 12f); lineTo(96f, 25f); lineTo(109f, 25f) }, ink, style = line)
                        if (notebook) repeat(5) {
                            val y = 23f + it * 13f
                            drawLine(ink, Offset(43f, y), Offset(55f, y), 3f, StrokeCap.Round)
                        }
                    }
                    if (!notebook) rotate(38f, Offset(101f, 54f)) {
                        drawRect(accent, Offset(95f, 19f), Size(12f, 58f))
                        drawLine(page, Offset(95f, 28f), Offset(107f, 28f), 2f)
                        paper { moveTo(95f, 77f); lineTo(101f, 89f); lineTo(107f, 77f); close() }
                    }
                }
                PaperScene.Imported -> {
                    paper {
                        moveTo(21f, 33f); lineTo(103f, 33f); lineTo(103f, 90f); lineTo(21f, 90f); close()
                    }
                    drawLine(ink, Offset(21f, 48f), Offset(103f, 48f), 3f)
                    for (x in listOf(38f, 72f)) drawLine(ink, Offset(x, 24f), Offset(x, 39f), 5f, StrokeCap.Round)
                    trail { moveTo(36f, 74f); cubicTo(88f, 85f, 59f, 43f, 99f, 36f) }
                    drawPath(Path().apply { moveTo(35f, 65f); lineTo(44f, 74f); lineTo(60f, 56f) }, accent, style = Stroke(6f, cap = StrokeCap.Round))
                    plane()
                }
                PaperScene.Graduation -> {
                    trail { moveTo(20f, 52f); quadraticTo(55f, 107f, 133f, 73f) }
                    paper {
                        moveTo(49f, 42f); lineTo(49f, 67f); quadraticTo(78f, 84f, 107f, 67f); lineTo(107f, 42f); close()
                    }
                    drawPath(Path().apply {
                        moveTo(25f, 38f); lineTo(78f, 17f); lineTo(131f, 38f); lineTo(78f, 58f); close()
                    }, accent)
                    drawPath(Path().apply { moveTo(78f, 38f); lineTo(119f, 48f); lineTo(119f, 69f) }, ink, style = line)
                    drawCircle(accent, 4f, Offset(119f, 69f))
                    for ((x,y) in listOf(37f to 68f, 112f to 12f, 59f to 9f, 92f to 85f)) {
                        drawLine(accent, Offset(x, y), Offset(x + 5f, y + 6f), 3f)
                    }
                }
                PaperScene.Offline -> {
                    trail {
                        moveTo(17f, 75f); cubicTo(86f, 88f, 45f, 26f, 34f, 52f); quadraticTo(29f, 67f, 61f, 61f)
                        moveTo(91f, 49f); quadraticTo(98f, 44f, 100f, 37f)
                    }
                    drawLine(accent, Offset(66f, 45f), Offset(73f, 52f), 3f, StrokeCap.Round)
                    drawLine(accent, Offset(78f, 60f), Offset(85f, 67f), 3f, StrokeCap.Round)
                    plane()
                }
            }
        }
    }
}
