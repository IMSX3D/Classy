package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JwClassicEamsParserTest {


    private val tjuLike = """
        <table id="manualArrangeCourseTable" class="gridtable"><tr><td id="TD0_0"></td></tr></table>
        <script>
        var table0 = new CourseTable(2019,84);
        var unitCount = 12;
        var index=0;
        var activity=null;
            var teachers = [{id:6540,name:"曲老师",lab:false},{id:7396,name:"张老师",lab:true}];
            var actTeachers = [{id:7396,name:"张老师",lab:true}];
            var assistantName = "";
                activity = new TaskActivity(actTeacherId.join(','),actTeacherName.join(','),"39603(04127)","离散数学","3883","23楼506","00000000010000000000000000000000000000000000000000000",null,"",assistantName,"","","");
                index =3*unitCount+0;
                table0.activities[index][table0.activities[index].length]=activity;
                index =3*unitCount+1;
                table0.activities[index][table0.activities[index].length]=activity;
            var teachers = [{id:100,name:"李老师",lab:false}];
            var actTeachers = [{id:100,name:"李老师",lab:false}];
            var assistantName = "";
                activity = new TaskActivity(actTeacherId.join(','),actTeacherName.join(','),"39605(04131)","程序设计原理","3901","23楼214","00000000000001010101000000000000000000000000000000000",null,"",assistantName,"","","");
                index =1*unitCount+2;
                table0.activities[index][table0.activities[index].length]=activity;
        table0.marshalTable(2,1,21);
        </script>
    """.trimIndent()

    @Test
    fun `parses TaskActivity blocks with expression teacher resolved from actTeachers`() {
        val courses = JwClassicEamsParser(tjuLike).generateCourseList()
        assertEquals(5, courses.size)
        val discrete = courses.first { it.name == "离散数学" }
        assertEquals("张老师", discrete.teacher)
        assertEquals("23楼506", discrete.room)
    }

    @Test
    fun `index expr maps to day and node one-based`() {
        val courses = JwClassicEamsParser(tjuLike).generateCourseList()
        val discrete = courses.filter { it.name == "离散数学" }
        assertEquals(1, discrete.size)
        assertEquals(4, discrete[0].day)
        assertEquals(1, discrete[0].startNode)
        assertEquals(2, discrete[0].endNode)
    }

    @Test
    fun `week bitmap index i equals week i - no off by one`() {
        val courses = JwClassicEamsParser(tjuLike).generateCourseList()
        val discrete = courses.first { it.name == "离散数学" }
        assertEquals(9, discrete.startWeek)
        assertEquals(9, discrete.endWeek)
        assertEquals(0, discrete.type)
    }

    @Test
    fun `sparse bitmap weeks expand to per-week rows`() {
        val courses = JwClassicEamsParser(tjuLike).generateCourseList()
        val prog = courses.filter { it.name == "程序设计原理" }
        assertEquals(4, prog.size)
        assertEquals(listOf(13, 15, 17, 19), prog.map { it.startWeek })
        assertTrue(prog.all { it.day == 2 && it.startNode == 3 && it.endNode == 3 })
    }


    private val literalLike = """
        <script>
        var table0 = new CourseTable(2025,300);
        var unitCount = 13;
        var activity=null;
            activity = new TaskActivity("9766","韦老师","11870(G0102030.01)","局域网与城域网(G0102030.01)","364","A108","00000000010000000000000000000000000000000000000000000",null,"","","","","");
            index =0*unitCount+0;
            table0.activities[index][table0.activities[index].length]=activity;
            index =0*unitCount+1;
            table0.activities[index][table0.activities[index].length]=activity;
        table0.marshalTable(2,1,21);
        </script>
    """.trimIndent()

    @Test
    fun `parses literal string args - teacher is quoted directly`() {
        val courses = JwClassicEamsParser(literalLike).generateCourseList()
        assertEquals(1, courses.size)
        val lan = courses.single()
        assertEquals("局域网与城域网(G0102030.01)", lan.name)
        assertEquals("韦老师", lan.teacher)
        assertEquals("A108", lan.room)
        assertEquals(1, lan.day)
        assertEquals(1, lan.startNode)
        assertEquals(2, lan.endNode)
        assertEquals(9, lan.startWeek)
        assertEquals(9, lan.endWeek)
        assertEquals(0, lan.type)
    }


    @Test
    fun `unitCount is read from page not hardcoded`() {
        val courses = JwClassicEamsParser(literalLike).generateCourseList()
        assertEquals(1, courses.single().startNode)
    }


    @Test
    fun `parses courseNameLessonNo expression as 4th arg`() {
        val sufe = """
            <script>
            var table0 = new CourseTable(2026,401);
            var unitCount = 12;
            var activity=null;
                var teachers = [{id:9,name:"陈老师",lab:false}];
                var actTeachers = [{id:9,name:"陈老师",lab:false}];
                activity = new TaskActivity(actTeacherId.join(','),actTeacherName.join(','),"20401(X090101.01)",this.courseNameLessonNo,"4002","会计学院201","00000000010000000000000000000000000000000000000000000",null,"","","","","");
                index =4*unitCount+0;
                table0.activities[index][table0.activities[index].length]=activity;
                index =4*unitCount+1;
                table0.activities[index][table0.activities[index].length]=activity;
            var courseNameLessonNo = "会计学原理(ACCT1001)";
            table0.marshalTable(2,1,21);
            </script>
        """.trimIndent()
        val courses = JwClassicEamsParser(sufe).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("会计学原理(ACCT1001)", courses.single().name)
        assertEquals(5, courses.single().day)
        assertEquals(1, courses.single().startNode)
        assertEquals(2, courses.single().endNode)
        assertEquals("陈老师", courses.single().teacher)
    }


    @Test
    fun `activity with negative-one teacher marker is skipped`() {
        val bad = """
            <script>
            var table0 = new CourseTable(2025,1);
            var unitCount = 12;
            var activity=null;
                activity = new TaskActivity("","-1","","停课数据","","","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =0*unitCount+0;
                table0.activities[index][table0.activities[index].length]=activity;
                var teachers = [{id:1,name:"好老师",lab:false}];
                var actTeachers = [{id:1,name:"好老师",lab:false}];
                activity = new TaskActivity(actTeacherId.join(','),actTeacherName.join(','),"1(01)","正常课程","11","教1-101","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =1*unitCount+0;
                table0.activities[index][table0.activities[index].length]=activity;
            table0.marshalTable(2,1,21);
            </script>
        """.trimIndent()
        val courses = JwClassicEamsParser(bad).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("正常课程", courses.single().name)
    }

    @Test
    fun `suspended class room value excludes that week row`() {
        val suspended = """
            <script>
            var table0 = new CourseTable(2025,2);
            var unitCount = 12;
            var activity=null;
                activity = new TaskActivity("1","王老师","2(02)","课程甲","100","停课","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =2*unitCount+0;
                table0.activities[index][table0.activities[index].length]=activity;
            table0.marshalTable(2,1,21);
            </script>
        """.trimIndent()
        val courses = JwClassicEamsParser(suspended).generateCourseList()
        assertTrue("教室=停课 的条目不应输出", courses.isEmpty())
    }

    @Test
    fun `numeric index form is converted via unitCount modulo`() {
        val numeric = """
            <script>
            var table0 = new CourseTable(2025,3);
            var unitCount = 12;
            var activity=null;
                activity = new TaskActivity("2","赵老师","3(03)","课程乙","101","教2-201","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =26;
                table0.activities[index][table0.activities[index].length]=activity;
            table0.marshalTable(2,1,21);
            </script>
        """.trimIndent()
        val courses = JwClassicEamsParser(numeric).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(3, courses.single().day)
        assertEquals(3, courses.single().startNode)
    }

    @Test
    fun `page without TaskActivity yields empty list`() {
        val empty = """
            <html><body><table id="manualArrangeCourseTable"></table>
            <script>var table0 = new CourseTable(2025,4); var unitCount = 12; table0.marshalTable(2,1,21);</script>
            </body></html>
        """.trimIndent()
        val courses = JwClassicEamsParser(empty).generateCourseList()
        assertTrue(courses.isEmpty())
        assertEquals(0, JwClassicEamsParser(empty).confidence())
    }

    @Test
    fun `course name containing comma survives arg splitting`() {
        val comma = """
            <script>
            var table0 = new CourseTable(2025,5);
            var unitCount = 12;
            var activity=null;
                activity = new TaskActivity("3","钱老师","4(04)","概率论与数理统计,上","102","教3-301","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =0*unitCount+4;
                table0.activities[index][table0.activities[index].length]=activity;
            table0.marshalTable(2,1,21);
            </script>
        """.trimIndent()
        val courses = JwClassicEamsParser(comma).generateCourseList()
        assertEquals("概率论与数理统计,上", courses.single().name)
    }


    @Test
    fun `confidence anchors table plus taskactivity plus unitcount`() {
        assertEquals(95, JwClassicEamsParser(tjuLike).confidence())
        val partial = "<script>activity = new TaskActivity(\"1\",\"t\",\"c\",\"n\",\"r\",\"p\",\"01\",null);</script>"
        val p = JwClassicEamsParser(partial)
        assertTrue(p.confidence() in 50..79)
    }

    @Test
    fun `matchedFeatures reports script anchors`() {
        val feats = JwClassicEamsParser(tjuLike).matchedFeatures()
        assertTrue(feats.any { it.contains("TaskActivity") })
        assertTrue(feats.any { it.contains("manualArrangeCourseTable") })
    }


    @Test
    fun `trailing course-code parenthetical is preserved verbatim for uestc`() {
        val uestc = """
            <script>
            var table0 = new CourseTable(2025,1);
            var unitCount = 12;
            var activity=null;
                activity = new TaskActivity("1","王老师","2(02)","大学物理Ⅱ(D1200440.18)","100","教1-101","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =2*unitCount+0;
                table0.activities[index][table0.activities[index].length]=activity;
            table0.marshalTable(2,1,21);
            </script>
        """.trimIndent()
        val courses = JwClassicEamsParser(uestc).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("大学物理Ⅱ(D1200440.18)", courses.single().name)
    }

    @Test
    fun `brackets in TaskActivity name field are preserved verbatim`() {
        val page = """
            <script>
            var table0 = new CourseTable(2025,1);
            var unitCount = 12;
            var activity=null;
                activity = new TaskActivity("1","A","x","市场营销学(理论)","100","R1","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =1*unitCount+0;
                table0.activities[index][table0.activities[index].length]=activity;
                activity = new TaskActivity("1","B","x","数据库实验(上机)","100","R2","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =1*unitCount+1;
                table0.activities[index][table0.activities[index].length]=activity;
                activity = new TaskActivity("1","C","x","《红楼梦》导读","100","R3","00000000100000000000000000000000000000000000000000000",null,"","","","","");
                index =1*unitCount+2;
                table0.activities[index][table0.activities[index].length]=activity;
            table0.marshalTable(2,1,21);
            </script>
        """.trimIndent()
        val courses = JwClassicEamsParser(page).generateCourseList()
        assertEquals(3, courses.size)
        assertEquals("市场营销学(理论)", courses[0].name)
        assertEquals("数据库实验(上机)", courses[1].name)
        assertEquals("《红楼梦》导读", courses[2].name)
    }
}
