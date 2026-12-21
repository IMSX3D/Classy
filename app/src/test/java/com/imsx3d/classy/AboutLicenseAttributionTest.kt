package com.imsx3d.classy

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AboutLicenseAttributionTest {

    private val basePath: File = sequenceOf(
        File("app/src/main/res"),
        File("src/main/res")
    ).first { it.isDirectory }

    private fun readString(locale: String, key: String): String {
        val f = File(basePath, "$locale/strings.xml")
        val text = f.readText()
        val regex = Regex("""<string\s+name="$key"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        return regex.find(text)?.groupValues?.get(1)?.trim().orEmpty()
    }

    private data class Attribution(val project: String, val licenseOrAuthor: String)


    private val FOUNDATIONAL_ATTRIBUTIONS = listOf(
        Attribution("WakeUp", "Apache-2.0"),
        Attribution("WakeupSchedule_BUPT", "Apache-2.0"),
        Attribution("WakeupSchedule_Kotlin", "Apache-2.0"),
        Attribution("cqu.js", ""),
        Attribution("shiguang_warehouse", "MIT"),
        Attribution("zfn_api", "MPL-2.0"),
        Attribution("FlowCourse", "GPL-3.0"),
        Attribution("iwut", "AGPL-3.0"),
        Attribution("shangkeschedule", "Apache-2.0"),
    )


    private val PER_SCHOOL_ATTRIBUTIONS = listOf(
        Attribution("HFUT-Schedule", "MIT"),
        Attribution("HfutOpenApi", "BoynChan"),
        Attribution("hfut_schedule_hacker", "Aoi-cn"),
        Attribution("django-hfut-auth", "elonzh"),
        Attribution("hfut-api", "hfut-soft-ware"),
        Attribution("hfut_api_service", "onlineG2"),
        Attribution("HFUTer", "BrikerMan"),
        Attribution("HFUTICS", "ssyu0808"),
        Attribution("AiSchedule-for-hfut", "imnuke"),
        Attribution("AISchedule", "HualiNox"),
        Attribution("classduck", "luyishui"),
        Attribution("SEUTimetable", "Apache-2.0"),
        Attribution("Aetik-yue/hormone", ""),
        Attribution("luzy99/SEUAutoLogin", ""),
        Attribution("zju-ical-py", "LGPL-2.1"),
        Attribution("USTC-timetable-to-ics", ""),
        Attribution("ustc-course-timetable", "HowardZorn"),
        Attribution("ustc-timetable", "kirsh1"),
        Attribution("ScuTimetable", ""),
        Attribution("neu_wisedu2wakeup", "CreamPig233"),
        Attribution("PopulusYang/NeuTimetable", ""),
        Attribution("neucn/elise", ""),
        Attribution("RekaYOO/NEU-JWXT-Toolkit", ""),
        Attribution("PeterPtroc/neu-jwxt-to-wakeup", ""),
        Attribution("leavesvv-source/NEU-Timetable", ""),
        Attribution("321CQU/pymycqu", ""),
        Attribution("BillYang2016/CQU-class2ics", ""),
        Attribution("haowang02/CourseMonitor", ""),
        Attribution("LengerHu/CQU_classtabletoics", ""),
        Attribution("Hagb/cqu_timetable_new", ""),
        Attribution("VayneDuan/CQU-Grade-Monitor", ""),
        Attribution("weearc/cm-http-api", ""),
        Attribution("barryZZJ/course_to_calander_converter", ""),
        Attribution("courseTable", "acm910"),
        Attribution("MilLoong/UESTC-EAMS-Helper-App", ""),
        Attribution("MilLoong/UESTC-EAMS-Helper-Python", ""),
        Attribution("KaranocaVe/UESTCJWCWatchdog", ""),
        Attribution("whtsky/uestc-eams-cleartimeout-userscript", ""),
        Attribution("Sunmxt/UESTC-EAMS", ""),
        Attribution("N0tExpectErr0r/GDUT-ClassTimeTable", ""),
        Attribution("Richard-Zheng/GDUT-Schedule-ng", ""),
        Attribution("StarArchive/gdut-course-frontend", ""),
        Attribution("StarArchive/gdut-course-backend", ""),
        Attribution("HoneQ7/GDUT_iOS_Timetable", ""),
        Attribution("jkgeekJack/Android-GDUFE-JWC-SDK", ""),
        Attribution("Kiteio/GDUFE-wrapper", ""),
        Attribution("Kiteio/Punica", ""),
        Attribution("gduf-finmind", ""),
        Attribution("yongjianzheng/Gdufszhushou", ""),
        Attribution("Crazioker/agency", ""),
        Attribution("GDMU", ""),
        Attribution("zHElEARN/CSUSTKit", ""),
        Attribution("CreaMakers/EduSpider", ""),
        Attribution("timeisthe/CSUSTDataGet", ""),
        Attribution("Julius-lq/EduAdminSystem", ""),
        Attribution("JS-CAUTION/csust-course-schedule", ""),
        Attribution("helium777/bupt-course-grab", ""),
        Attribution("JmPotato/BUPT-Grader", ""),
        Attribution("Seizzzz/Auto-Login-BUPT", ""),
        Attribution("zhongxinghong/PKUAutoElective", ""),
        Attribution("thezzisu/pku-elective", ""),
        Attribution("Hovennnnn/PKUAutoElective2023", ""),
        Attribution("Lihhan/AutoElective_4_PKU", ""),
        Attribution("AuYang261/PKU_Elective_Toolset", ""),
        Attribution("MarkYangKp/ZhengFangJY", ""),
        Attribution("APassbyDreg/BUAA_JW_Utils", ""),
        Attribution("SE2020-TopUnderstanding/BUAA-Campus-Tools-Backend", ""),
        Attribution("fondoger/buaa-teacher-evaluation", "MIT"),
        Attribution("Cauchy1412/BUAAGetCourse", ""),
        Attribution("KKRainbow/JWOneShotEval", ""),
        Attribution("ldiex/UCAS_Course_Schedule_Convertor", ""),
        Attribution("Hurray0/UCAS_GET_Course", ""),
        Attribution("cld378632668/ucas_course_tool", ""),
        Attribution("GentleCP/UCAS-Helper", ""),
        Attribution("wirsbf/TraintimePda-UCAS", ""),
        Attribution("tbjuechen/sep-api", ""),
        Attribution("Bloomberg2000/bjfu_course_ics_generator", ""),
        Attribution("Bloomberg2000/bjfu_util.py", ""),
        Attribution("Tonyseth/AHU_JW_GPA_Calculator", ""),
        Attribution("Ahu_Plus", "abydym"),
        Attribution("bboy-xp/nefu-crawler", ""),
        Attribution("heyMahalo/crouse_select", ""),
        Attribution("tk.dcmmcc", ""),
        Attribution("Bad-086/DHU_CourseMonitor", ""),
        Attribution("NINIYOYYO/ynufe-campus-app", ""),
        Attribution("MiaoWuNYA/ynufeRealLogin", ""),
        Attribution("BIT-Login", "BIT101-dev"),
        Attribution("iBistu", "ProjektMing"),
        Attribution("JdaAssist", "CH4019"),
        Attribution("CQYTZFCheckScores", "xM3GAN"),
        Attribution("ScheduleXParser_SCAU", "greyovo"),
        Attribution("JW-spider", "Zhy423310825"),
        Attribution("BohaiServiceDome", "joun233"),
        Attribution("WeNEPU", "cutiechi"),
        Attribution("HeraldStudentCurriculum", "idailylife"),
        Attribution("bjtu_mis_Android", "wan300"),
        Attribution("BJTU-MIS-HarmonyOS", "Anyes666"),
        Attribution("BJTUselfService", "HFDLYS"),
        Attribution("bjtu-cli", "fish2lab"),
        Attribution("BJTUselfService-macOS", "fish2lab"),
        Attribution("BJTU-course-assistant", "s1y4x1"),
        Attribution("ZiuChen/userscript", "MIT"),
        Attribution("BJTU-iCalendar-Generator", "ymzhang-cs"),
        Attribution("bjtu-timetable", "Moliseeee"),
        Attribution("BJTU-course-autoget-program", "hyskr"),
        Attribution("BjtuCoursePlatform", "57Darling02"),
        Attribution("bjtuDean", "jlytwhx"),
        Attribution("bjtubox_python", "jlytwhx"),
        Attribution("Campus-Mate", "Orien233"),
        Attribution("BJTU-STU-MCP", "ymzhang-cs"),
        Attribution("CourseRobber", "xschur"),
        Attribution("Futuremind-BJTU", ""),
        Attribution("BJTU_ezRate", "Yukikasu"),
        Attribution("bjtu_teaching_assessment", "xxxand"),
        Attribution("BJTU-script", "Coconut00"),
        Attribution("BJTU-CC", "aooxin"),
        Attribution("CourseTable", "etherealviator"),
        Attribution("ZF-Assistant", "mcdona1d"),
        Attribution("jianghaidai", "sunjingquan"),
        Attribution("JOU-Campus-Guide", "sunjingquan"),
        Attribution("jou_course_bot", "brodamndamn"),
        Attribution("Wehhit-server", "dengjj"),
        Attribution("Wehhit", "zqy1"),
        Attribution("Grain", "LeeReindeer"),
        Attribution("finance", "GeorgeLeoo"),
        Attribution("finance-server", "GeorgeLeoo"),
        Attribution("JStore", "GeorgeLeoo"),
        Attribution("RSSHub jou", "MIT"),
        Attribution("北交大iCalender课表生成", "Greasy Fork"),
        Attribution("LzBsA", "github.com/LzBsA"),
        Attribution("qnxg/hnu_query", "AGPL-3.0"),
        Attribution("qnxg/weihuda_backend", "qnxg"),
        Attribution("heriec/suda-yjs-shedule", "heriec"),
        Attribution("dlutor/chaoxingbook", "MIT"),
        Attribution("AmaneSuzuha000/SWJTU_Login", ""),
        Attribution("1-nuo/swjtu-course-grabber", ""),
        Attribution("Arex-lbb/auto-course-grabber", ""),
        Attribution("1837634311/SWJTU-Course-Management-Script", "GPL-3.0"),
        Attribution("HackSwjtu/Postime", "MIT"),
        Attribution("lpzams/swjtu-course-crawler", ""),
        Attribution("949144093/SWJTU-JiaoWuAutoLogin", ""),
        Attribution("kakasearch/course_download", ""),
        Attribution("zx1411057234/VatuuSpider", ""),
        Attribution("kashaku/no-vatuu-evaluation", ""),
        Attribution("Joe-create-star/swjtu-dektx-reminder", "MIT"),
        Attribution("Dawn-Course", "GPL-3.0"),
        Attribution("WakeUp_SHU", "ershiyidian"),
        Attribution("CourseHelper", "jiangyiqi99"),
        Attribution("aischedule-lit-kingosoft", "MIT"),
        Attribution("XiaoAISchedule_hebust", "web1n"),
        Attribution("ai-schedule-chaoxing", "MIT"),
        Attribution("tzvcst-schedule-chaoxing", "AGPL-3.0"),
        Attribution("xiaoai-shuwei-course", "ZKJJaker"),
        Attribution("jxufe-auto-evaluate", "wzj1122"),
        Attribution("KINGOSOFT-LOGIN", "52funny"),
        Attribution("xiaoaiSchedule", "xiaxiaoyu8"),
        Attribution("mi-schedule", "Kou-JunHao"),
        Attribution("AISchedule-xjsf", "ltxhhz"),
        Attribution("AIScheduleSCAU", "greyovo"),
        Attribution("MI_AI_Course_Schedule", "ceresOPA"),
        Attribution("AISchedule-QiangZhi", "MyLikeGirl"),
        Attribution("classpush", "sungithub270"),
        Attribution("XiaoAiScheduleOfSUOT", "trueWangSyutung"),
        Attribution("XiaoAiCurriculumSchedule", "LukeJean"),
        Attribution("getICS", "Konata09"),
        Attribution("WITClassScheduleToCalendar", "DOROMOLLL"),
        Attribution("CrawlerCourseTable", "canliture"),
        Attribution("SYU_KINGGOClassSel", "XTAI9"),
        Attribution("hait_AICourseTable", "zzzsq1"),
        Attribution("AIShedule_cqwu", "cqwu-ehall"),
        Attribution("WakeUpSchedule", "Daydream357"),
        Attribution("shike-android", "sw7943604-del"),
        Attribution("shiguang_Tester", "XingHeYuZhuan"),
        Attribution("dutsso", "yuanyuanzijin"),
        Attribution("pub-docs", "zfman"),
        Attribution("eduData-GoBack", "huhu415"),
        Attribution("NUISTTable", "zyc-816"),
        Attribution("fontlos/buaa-api", "MIT"),
        Attribution("BUAASubnet/UBAA", "MIT"),
        Attribution("CoolwindHF/buaa2wakeup", "MIT"),
        Attribution("awesome-buaa-cs/buaa-curriculum", ""),
        Attribution("cantBeFoundGroup/OpenBUAA", ""),
        Attribution("el-ev/BUAA-ics-gen", "MIT"),
        Attribution("Krignd/KAgenda", ""),
        Attribution("Yiki21/iclass_buaa_tui", "GPL-3.0"),
        Attribution("Lidozs55/BUAAer-Smart-Schedule-on-electron", ""),
        Attribution("WhXcjm/buaa-byxt-aischedule", "GPL-3.0"),
        Attribution("MeanZhang/buaa-ai-schedule", "MIT"),
        Attribution("Alyssumira/BUAA-Schedule", "MIT"),
        Attribution("lyy1119/BuaaScheduleRender", "MIT"),
        Attribution("zjafb/BUAA-Hangzhou-Schedule", "MIT"),
        Attribution("dream2333/NWUPL-Pure-EMS", ""),
        Attribution("linling-zy/kust-schedule", "Apache-2.0"),
        Attribution("3056810551/nuit-class-schedule", ""),
        Attribution("SCAU-Grad-Automatically-Fill-Evaluation-Form-JS", "jiefing"),
    )


    private val CONTRIBUTOR_ATTRIBUTIONS = listOf(
        Attribution("jim139129", "github.com/jim139129"),
        Attribution("YYiChen", "github.com/YYiChen"),
        Attribution("LzBsA", "github.com/LzBsA"),
    )

    private fun readContributorHeader(locale: String): String =
        readString(locale, "license_contributor_section")

    private fun checkAll(locale: String, atts: List<Attribution>) {
        val body = readString(locale, "about_license_body")
        assertTrue("locale=$locale 缺少 about_license_body 字符串", body.isNotBlank())
        for (a in atts) {
            assertTrue("locale=$locale 致谢漏写 ${a.project} (body=\"$body\")",
                body.contains(a.project))
            if (a.licenseOrAuthor.isNotEmpty()) {
                assertTrue("locale=$locale 致谢漏写 ${a.project} 的 license/author 标记 ${a.licenseOrAuthor}",
                    body.contains(a.licenseOrAuthor))
            }
        }
    }

    private val ALL_RELEASED_LOCALES = listOf(
        "values", "values-zh-rCN", "values-en"
    )

    @Test
    fun `all released locales list foundational attributions`() {
        for (locale in ALL_RELEASED_LOCALES) {
            checkAll(locale, FOUNDATIONAL_ATTRIBUTIONS)
        }
    }

    @Test
    fun `all released locales list per-school attributions`() {
        for (locale in ALL_RELEASED_LOCALES) {
            checkAll(locale, PER_SCHOOL_ATTRIBUTIONS)
        }
    }


    @Test
    fun `contributor section header present in all released locales`() {
        for (locale in ALL_RELEASED_LOCALES) {
            val header = readContributorHeader(locale)
            assertTrue("locale=$locale 缺少 license_contributor_section header", header.isNotBlank())
        }
    }

    @Test
    fun `license screen lists code contributors with pr tokens`() {
        val src = File(basePath.parentFile, "java/com/imsx3d/classy/ui/screen/mine/LicenseScreen.kt")
            .readText()
        assertTrue("LicenseScreen.kt 未引用贡献者区块标题 license_contributor_section",
            src.contains("R.string.license_contributor_section"))
        for (c in CONTRIBUTOR_ATTRIBUTIONS) {
            assertTrue("LicenseScreen.kt 致谢贡献者漏写 ${c.project}",
                src.contains(c.project))
            if (c.licenseOrAuthor.isNotEmpty()) {
                assertTrue("LicenseScreen.kt 漏写 ${c.project} 的 PR 标记 ${c.licenseOrAuthor}",
                    src.contains(c.licenseOrAuthor))
            }
        }
    }
}
