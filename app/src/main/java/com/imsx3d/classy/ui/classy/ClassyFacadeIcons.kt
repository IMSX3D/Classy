package com.imsx3d.classy.ui.classy

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R

object ClassyFacadeIcons {
    data class Pair(val outline: ImageVector, val filled: ImageVector)

    val today = Pair(todayInk(false), todayInk(true))
    val todaySun = Pair(sun(false), sun(true))
    val schedule = Pair(timetableInk(false), timetableInk(true))
    val mine = Pair(mineInk(false), mineInk(true))
    internal val legacyCalendarPair = Pair(legacyCalendar(false), legacyCalendar(true))
    internal val legacyPersonPair = Pair(legacyPerson(false), legacyPerson(true))
    val add = Pair(add(false), add(true))
    val more = Pair(more(false), more(true))
    val down = Pair(down(false), down(true))

    private fun vector(name: String, content: ImageVector.Builder.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(content).build()

    private fun ImageVector.Builder.line(block: PathBuilder.() -> Unit) {
        path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = block)
    }

    private fun ImageVector.Builder.fill(block: PathBuilder.() -> Unit) {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd, pathBuilder = block)
    }

    private fun PathBuilder.circle(x: Float, y: Float, r: Float) {
        moveTo(x + r, y)
        arcToRelative(r, r, 0f, true, true, -2f * r, 0f)
        arcToRelative(r, r, 0f, true, true, 2f * r, 0f)
        close()
    }

    private fun PathBuilder.rect(l: Float, t: Float, r: Float, b: Float, radius: Float = 0f) {
        val k = radius
        moveTo(l+k, t); lineTo(r-k, t)
        curveTo(r, t, r, t, r, t+k); lineTo(r, b-k)
        curveTo(r, b, r, b, r-k, b); lineTo(l+k, b)
        curveTo(l, b, l, b, l, b-k); lineTo(l, t+k)
        curveTo(l, t, l, t, l+k, t); close()
    }

    private fun todayInk(selected: Boolean) = vector("Classy.Today.Ink.$selected") {
        fill {
            circle(12f, 12f, 9.1f)
            moveTo(11.35f, 5.2f); lineTo(12.65f, 5.2f); lineTo(12.65f, 11.45f)
            lineTo(16.4f, 13.55f); lineTo(15.75f, 14.7f); lineTo(11.35f, 12.25f); close()
        }
    }

    private fun sun(filled: Boolean) = vector("Classy.Today.Sun.$filled") {
        if (filled) fill { circle(12f, 12f, 4.6f) } else line { circle(12f, 12f, 4.1f) }
        line {
            moveTo(12f, 2f); lineTo(12f, 4f); moveTo(12f, 20f); lineTo(12f, 22f)
            moveTo(2f, 12f); lineTo(4f, 12f); moveTo(20f, 12f); lineTo(22f, 12f)
            moveTo(4.9f, 4.9f); lineTo(6.3f, 6.3f); moveTo(17.7f, 17.7f); lineTo(19.1f, 19.1f)
            moveTo(4.9f, 19.1f); lineTo(6.3f, 17.7f); moveTo(17.7f, 6.3f); lineTo(19.1f, 4.9f)
        }
    }

    private fun timetableInk(selected: Boolean) = vector("Classy.Schedule.Ink.$selected") {
        fill {
            rect(3.1f, 4.1f, 20.9f, 21.2f, 3f)
            rect(6.1f, 9.1f, 17.9f, 10.45f, .5f)
            val cell = if (selected) 2.4f else 2.2f
            for (y in listOf(12.2f, 16.1f)) {
                for (x in listOf(7.1f, 14.7f)) {
                    rect(x, y, x + cell, y + cell, .5f)
                }
            }
        }
        line {
            moveTo(7.5f, 2.8f); lineTo(7.5f, 5.5f)
            moveTo(16.5f, 2.8f); lineTo(16.5f, 5.5f)
        }
    }

    private fun legacyCalendar(filled: Boolean) = vector("Classy.Schedule.Legacy.$filled") {
        if (filled) fill {
            rect(3f, 4f, 21f, 22f, 3f)
            rect(6f, 7f, 18f, 8.3f, .6f)
            for (y in listOf(11f, 15.5f)) for (x in listOf(6.5f, 11f, 15.5f)) {
                rect(x, y, x + 2.5f, y + 2.5f, .5f)
            }
        } else {
            line {
                rect(3.5f, 4.5f, 20.5f, 21.5f, 2.6f)
                moveTo(3.5f, 8.5f); lineTo(20.5f, 8.5f)
            }
            fill {
                for (y in listOf(11f, 15.5f)) for (x in listOf(6.5f, 11f, 15.5f)) {
                    rect(x, y, x + 2f, y + 2f, .4f)
                }
            }
        }
        line {
            moveTo(7.5f, 2.5f); lineTo(7.5f, 5.5f)
            moveTo(16.5f, 2.5f); lineTo(16.5f, 5.5f)
        }
    }

    private fun mineInk(selected: Boolean) = vector("Classy.Mine.Ink.$selected") {
        fill {
            circle(12f, 7.1f, 3.7f)
            moveTo(4f, 20.6f)
            curveTo(4f, 15.2f, 7.1f, 13f, 12f, 13f)
            curveTo(16.9f, 13f, 20f, 15.2f, 20f, 20.6f)
            close()
        }
    }

    private fun legacyPerson(filled: Boolean) = vector("Classy.Mine.Legacy.$filled") {
        if (filled) fill {
            circle(12f, 7f, 4f)
            moveTo(3f, 21f); curveTo(3f, 12f, 21f, 12f, 21f, 21f); close()
        } else line {
            circle(12f, 7f, 3.3f)
            moveTo(3.5f, 20.5f); curveTo(3.5f, 13f, 20.5f, 13f, 20.5f, 20.5f)
        }
    }

    private fun add(filled: Boolean) = vector("Classy.Add.$filled") {
        if (filled) fill {
            rect(10.5f, 3f, 13.5f, 21f, 1f)
        } else line { moveTo(12f, 4f); lineTo(12f, 20f) }
        if (filled) fill { rect(3f, 10.5f, 21f, 13.5f, 1f) }
        else line { moveTo(4f, 12f); lineTo(20f, 12f) }
    }

    private fun more(filled: Boolean) = vector("Classy.More.$filled") {
        for (x in listOf(5f, 12f, 19f)) {
            if (filled) fill { circle(x, 12f, 2f) } else line { circle(x, 12f, 1.25f) }
        }
    }

    private fun down(filled: Boolean) = vector("Classy.Down.$filled") {
        if (filled) fill {
            moveTo(5f, 8.5f); curveTo(4.2f, 9.3f, 4.2f, 9.8f, 5f, 10.5f)
            lineTo(11f, 16.5f); curveTo(11.7f, 17.2f, 12.3f, 17.2f, 13f, 16.5f)
            lineTo(19f, 10.5f); curveTo(19.8f, 9.8f, 19.8f, 9.3f, 19f, 8.5f)
            lineTo(12f, 15.5f); close()
        } else line { moveTo(5f, 9f); lineTo(12f, 16f); lineTo(19f, 9f) }
    }
}

@Composable
internal fun classyNavigationItems(showMineBadge: Boolean = false): List<ClassyTabItem> {
    return listOf(
        ClassyTabItem(
            icon = ClassyFacadeIcons.today.outline,
            selectedIcon = ClassyFacadeIcons.today.filled,
            label = stringResource(R.string.tab_today),
            railIcon = ClassyFacadeIcons.todaySun.outline,
            railSelectedIcon = ClassyFacadeIcons.todaySun.filled,
        ),
        ClassyTabItem(
            icon = ClassyFacadeIcons.schedule.outline,
            selectedIcon = ClassyFacadeIcons.schedule.filled,
            label = stringResource(R.string.tab_schedule),
            railIcon = ClassyFacadeIcons.legacyCalendarPair.outline,
            railSelectedIcon = ClassyFacadeIcons.legacyCalendarPair.filled,
        ),
        ClassyTabItem(
            icon = ClassyFacadeIcons.mine.outline,
            selectedIcon = ClassyFacadeIcons.mine.filled,
            label = stringResource(R.string.tab_mine),
            badge = showMineBadge,
            railIcon = ClassyFacadeIcons.legacyPersonPair.outline,
            railSelectedIcon = ClassyFacadeIcons.legacyPersonPair.filled,
        ),
    )
}
