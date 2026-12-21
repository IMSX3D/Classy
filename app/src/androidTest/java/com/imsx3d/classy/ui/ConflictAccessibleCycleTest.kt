package com.imsx3d.classy.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.util.ConflictCluster
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ConflictAccessibleCycleTest {
    private val compose = createComposeRule()
    @get:Rule val rules:org.junit.rules.TestRule=org.junit.rules.RuleChain.outerRule(ClassyForegroundRule()).around(compose)
    @Test fun fourLayersVisitEveryCourseAndWrap() = exercise(4,false)
    @Test fun fiveLayersVisitEveryCourseAndWrap() = exercise(5,false)
    @Test fun fourLayerPickerExposesTouchSelectionAndCancelsWithoutWriting() = exercise(4,true)
    @Test fun fiveLayerPickerExposesTouchSelectionAndCancelsWithoutWriting() = exercise(5,true)
    @Test fun retainedFourLayersVisitEveryCourseAndWrap() = exercise(4,false,true)
    @Test fun retainedFiveLayersVisitEveryCourseAndWrap() = exercise(5,false,true)
    @Test fun retainedFourLayerPickerExposesTouchSelectionAndCancelsWithoutWriting() = exercise(4,true,true)
    @Test fun retainedFiveLayerPickerExposesTouchSelectionAndCancelsWithoutWriting() = exercise(5,true,true)
    private fun exercise(count: Int, picker: Boolean,retained: Boolean=false) {
        val rows=(1..count).map { CourseEntity(id=it.toLong(),tableId=95000,groupId="cycle-$it",
            courseName="Layer $it",day=1,startNode=1,step=2,startWeek=1,endWeek=16,color="#AACCEE") }
        val slots=(1..4).map { n -> val start=LocalTime.of(7+n,0)
            TimeSlot("$n",start,start.plusMinutes(45),start.toString(),start.plusMinutes(45).toString(),n,n) }
        var step by mutableIntStateOf(0)
        val opened=mutableListOf<Long>()
        var writes=0
        compose.setContent { SleepyThemeProvider {
            val page=remember {CourseGridPage()}
            val worker=rememberGridPageTextCache()
            CompositionLocalProvider(LocalCourseGridPage provides if(retained) page else null,LocalGridPageTextCache provides worker) {
            Box(Modifier.padding(20.dp).then(if(retained) Modifier.courseGridPage(page) {0} else Modifier)) {
                ConflictClusterCard(ConflictCluster(1,rows),"rail",null,{ writes++ },{ opened.add(it.id) },
                    colW=120.dp,rowH=64.dp,maxNode=4,timeW=0.dp,gapW=0.dp,gapH=4.dp,
                    timeSlots=slots,isGrey=false,rotationStep=step,onRotate={step++},
                    onPickFromBadge={step=it},modifier=Modifier.testTag("cycle"))
            }
            }
        } }
        val node=compose.onNodeWithTag("cycle")
        if (!picker) {
            repeat(count) {
                node.performTouchInput { click(center) }
                node.performTouchInput { click(Offset(width-8f,height-8f)) }
            }
            node.performTouchInput { click(center) }
            compose.runOnIdle {
                assertEquals(rows.map {it.id}.toSet(),opened.take(count).toSet())
                assertEquals(opened.first(),opened.last());assertEquals(count+1,opened.size)
                assertEquals(count,step);assertEquals(0,writes)
            }
        } else {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val badge = compose.onNodeWithContentDescription(context.getString(R.string.conflict_choose_visible))
            val pickerTitle = compose.onNodeWithText(context.getString(R.string.import_conflicts))
            val rowAction = isSelectable() and hasClickAction()
            val pickerRows = compose.onAllNodes(hasText("Layer ", substring = true) and rowAction)
            fun row(number: Int) = compose.onNode(hasText("Layer $number") and rowAction)
            fun openPicker(selected: Int) {
                badge.assertIsDisplayed().performTouchInput { click() }
                compose.waitForIdle()
                pickerTitle.assertIsDisplayed()
                pickerRows.assertCountEquals(count)
                for (number in 1..count) {
                    val item = row(number).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                    if (number == selected) item.assertIsSelected() else item.assertIsNotSelected()
                }
            }
            fun assertClosed() {
                compose.waitForIdle()
                pickerTitle.assertDoesNotExist()
                pickerRows.assertCountEquals(0)
                badge.assertIsDisplayed()
            }

            openPicker(selected = 1)
            androidx.test.espresso.Espresso.pressBackUnconditionally()
            assertClosed()
            compose.runOnIdle { assertEquals(0, step); assertTrue(opened.isEmpty()); assertEquals(0, writes) }

            openPicker(selected = 1)
            row(count).performTouchInput { click() }
            assertClosed()
            compose.runOnIdle { assertEquals(count - 1, step); assertTrue(opened.isEmpty()); assertEquals(0, writes) }
            node.performTouchInput { click(center) }
            compose.runOnIdle { assertEquals(listOf(count.toLong()), opened); assertEquals(0, writes) }

            openPicker(selected = count)
            androidx.test.espresso.Espresso.pressBackUnconditionally()
            assertClosed()
            compose.runOnIdle { assertEquals(count - 1, step); assertEquals(listOf(count.toLong()), opened); assertEquals(0, writes) }
        }
    }
}
