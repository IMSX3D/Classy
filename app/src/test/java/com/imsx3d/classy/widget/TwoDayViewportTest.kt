package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class TwoDayViewportTest {
    @Test fun firstGapFollowsTheGroupWithoutMovingAnyBottomRows() {
        assertEquals(CourseEdges(116, 20, 20, 1), twoDayEdges(116, List(4) { 48 }))
        assertEquals(CourseEdges(116, 8, 20, 1), twoDayEdges(116, listOf(48, 60, 48, 48)))
        assertEquals(CourseEdges(116, 20, 20), twoDayEdges(116, List(3) { 48 }))
    }

    @Test fun oversizedCourseDoesNotDisableTheOppositeEdge() {
        assertEquals(CourseEdges(222, 30, 30), courseEdges(222, listOf(192, 243, 192)))
        assertEquals(CourseEdges(222, 0, 30), courseEdges(222, listOf(243, 192)))
        assertEquals(CourseEdges(222, 30, 0), courseEdges(222, listOf(192, 243)))
        assertEquals(CourseEdges(222), courseEdges(222, listOf(243, 243)))
    }

    @Test fun mixedRowsAlignBothEndsWithoutHidingTheTallestCourse() {
        assertEquals(CourseEdges(190, 38, 0), courseEdges(190, listOf(152, 152, 190)))
        assertEquals(CourseEdges(310, 10, 120), courseEdges(310, listOf(150, 150, 190)))
        assertEquals(CourseEdges(210, 60, 60), courseEdges(210, listOf(150, 190, 150)))
        assertEquals(CourseEdges(310), courseEdges(310, listOf(150, 150)))
        assertEquals(CourseEdges(120), courseEdges(120, listOf(150, 150)))
    }

    @Test fun bothEdgesScrollInsteadOfReservingABottomBand() {
        assertEquals(CourseEdges(239, 87, 87), courseEdges(239, List(6) { 152 }))
        assertEquals(CourseEdges(310, 6, 120), courseEdges(310, listOf(152, 152, 152, 190)))
    }

    @Test fun wrappedLastTitleDoesNotLeavePartOfPreviousTitleAtBottomStop() {
        // The first two fit but the last pair needs another line.
        assertEquals(TwoDayViewport(264, true), twoDayViewport(310, listOf(152, 152, 152, 190), List(4) { 132 }))
    }

    @Test fun stackedDetailsKeepOnlyTheWrappedLastCourseWhenTheLastPairCannotFit() {
        // One long room rules out the inline layout. Two ordinary rows fit, but the
        // extra title line at the end would leave a fragment just below the heading.
        val collapsed = listOf(152, 190, 152, 152, 190)
        for (rows in listOf(collapsed, listOf(190) + collapsed)) {
            assertEquals(TwoDayViewport(190, false), twoDayViewport(310, rows, null))
            assertEquals(TwoDayViewport(342, false), twoDayViewport(342, rows, null))
        }
    }

    @Test fun matchingEdgesKeepLongTitlesAndUseWholeRows() {
        assertEquals(TwoDayViewport(342, false), twoDayViewport(350, listOf(152, 190, 190, 152), List(4) { 132 }))
    }

    @Test fun fullyVisibleTomorrowDoesNotInheritTodaysConstraint() {
        assertEquals(TwoDayViewport(300, false), twoDayViewport(315, List(4) { 150 }, List(4) { 115 }))
        assertEquals(TwoDayViewport(315, false), twoDayViewport(315, List(2) { 150 }, List(2) { 115 }))
    }

    @Test fun eveningEmptyThenTwoAndThreeCoursesAfterMidnight() {
        assertEquals(TwoDayViewport(180, false), twoDayViewport(180, emptyList(), emptyList()))
        assertEquals(TwoDayViewport(180, true), twoDayViewport(180, listOf(155, 190), List(2) { 80 }))
        assertEquals(TwoDayViewport(160, true), twoDayViewport(180, listOf(155, 190, 155), List(3) { 80 }))
    }

    @Test fun tinyHostRetainsEveryAvailablePixel() {
        assertEquals(TwoDayViewport(72, true), twoDayViewport(72, listOf(155), listOf(80)))
        assertEquals(TwoDayViewport(72, false), twoDayViewport(72, listOf(155), null))
        assertEquals(TwoDayViewport(0, false), twoDayViewport(0, listOf(155), listOf(80)))
    }

    @Test fun bottomStopUsesWholeMeasuredShortRowsWhenLastRowDiffers() {
        val rows = listOf(132, 132, 132, 162)
        assertEquals(TwoDayViewport(252, true), twoDayViewport(278, rows, listOf(118, 118, 118, 134)))
        assertEquals(TwoDayViewport(220, true), twoDayViewport(278, rows, listOf(118, 118, 118, 102)))
    }

    @Test fun keepsACleanFirstScreenWhenALowerSharedBoundaryExists() {
        val rows = listOf(140, 160, 65, 180, 90, 70, 140)
        assertEquals(TwoDayViewport(300, false), twoDayViewport(400, rows, List(7) { 115 }))
    }

    @Test fun narrowColumnKeepsStackedDetailsAndRemeasuresOnRecovery() {
        val wideRows = listOf(132, 132, 132, 162)
        val narrowRows = listOf(132, 132, 132, 156)
        val shortRows = List(4) { 118 }
        val wide = twoDayViewport(290, wideRows, shortRows)
        val tomorrow = twoDayViewport(290, listOf(132, 132), null)

        // At narrow width, the short layout's single detail line cannot fit both fields.
        assertEquals(TwoDayViewport(288, false), twoDayViewport(290, narrowRows, null))
        assertEquals(TwoDayViewport(290, false), tomorrow)
        assertEquals(tomorrow, twoDayViewport(290, listOf(144, 144), null))
        assertEquals(TwoDayViewport(236, true), wide)
        assertEquals(wide, twoDayViewport(290, wideRows, shortRows))
    }
}
