package com.imsx3d.classy.ui.screen.mine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.component.sleepyExpandEnter
import com.imsx3d.classy.ui.component.sleepyExpandExit
import com.imsx3d.classy.ui.component.SectionHeader
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenseScreen(onBack: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    fun toggle(key: String) {
        expanded = ArrayList(if (key in expanded) expanded - key else expanded + key)
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val documents = noticeDocuments()
    androidx.activity.compose.BackHandler(selected != null) { selected = null }
    androidx.compose.animation.AnimatedContent(selected, label = "notice") { path ->
        if (path != null) {
            NoticeReader(documents.first { it.path == path }) { selected = null }
        } else {
            LicenseIndex(listState, documents, expanded, ::toggle, onBack) { selected = it }
        }
    }
}

@Composable
private fun LicenseIndex(
    listState: androidx.compose.foundation.lazy.LazyListState,
    documents: List<NoticeDocument>,
    expanded: List<String>,
    toggle: (String) -> Unit,
    onBack: () -> Unit,
    open: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ClassyScrollingPage(
        listState = listState,
        title = stringResource(R.string.license_page_title),
        onBack = onBack,
        groupedSpacing = true,
        containerColor = rememberDefaultUiPalette(forScheduleDisplay = true)?.surfaces?.base ?: colors.background
    ) {
        item {
            LicenseBlock {
                Text(
                    text = stringResource(R.string.license_gpl_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.license_gpl_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }

        item {
            NoticeLinks(documents, open)
        }
        item {
            SectionHeader(stringResource(R.string.license_contributor_section))
        }
        items(
            items = contributorEntries,
            key = { it.id }
        ) { entry ->
            AttributionCard(
                title = entry.title,
                subtitle = entry.meta,
                description = stringResource(entry.usageRes),
                expanded = false,
                onToggle = {},
                linkUrl = "https://${entry.profileUrl}"
            )
        }

        item {
            val bodyExpanded = "__body__" in expanded
            LicenseBlock {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .noRippleClickable(onClick = { toggle("__body__") })
                        .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.license_attribution_section),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.license_attribution_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.license_attribution_origin_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    ExpansionIndicator(bodyExpanded)
                }
                AnimatedVisibility(
                    visible = bodyExpanded,
                    enter = sleepyExpandEnter(),
                    exit = sleepyExpandExit()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = stringResource(R.string.about_license_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.license_foundational_section))
        }
        items(
            items = attributionEntries,
            key = { it.id }
        ) { entry ->
            AttributionCard(
                title = entry.title,
                subtitle = entry.meta,
                description = entry.usage,
                expanded = false,
                onToggle = {}
            )
        }

        item {
            SectionHeader(stringResource(R.string.license_perschool_section))
        }
        items(
            items = perSchoolEntries,
            key = { it.id }
        ) { entry ->
            AttributionCard(
                title = entry.title,
                subtitle = null,
                description = null,
                expanded = entry.id in expanded,
                onToggle = { toggle(entry.id) },
                expandedContent = {
                    Column {
                        entry.usage.split("\n").forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun AttributionCard(
    title: String,
    subtitle: String?,
    description: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    expandedContent: (@Composable () -> Unit)? = null,
    linkUrl: String? = null
) {
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val isAction = expandedContent != null || linkUrl != null
    LicenseBlock {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isAction) Modifier.noRippleClickable(onClick = {
                    if (linkUrl != null) {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(linkUrl)
                                )
                            )
                        }
                    } else onToggle()
                }).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp) else Modifier),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                if (!description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            if (expandedContent != null) {
                ExpansionIndicator(expanded)
            }
        }
        AnimatedVisibility(
            visible = expanded && expandedContent != null,
            enter = sleepyExpandEnter(),
            exit = sleepyExpandExit()
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { expandedContent?.invoke() }
        }
    }
}

@Composable
private fun ExpansionIndicator(expanded: Boolean) {
    Icon(
        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
        contentDescription = stringResource(if (expanded) R.string.collapse else R.string.expand),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp)
    )
}

@Composable
private fun LicenseBlock(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { content() }
}

private data class AttributionEntry(
    val id: String,
    val title: String,
    val meta: String,
    val usage: String
)

private val attributionEntries: List<AttributionEntry> = listOf(
    AttributionEntry(
        "foundational-wakeup", "WakeUp 课程表 (YZune)", "Apache-2.0",
        "JwCourse / JwParser 中间结构语义与强智系 HTML 解析的参考实现"
    ),
    AttributionEntry(
        "foundational-wakeup-bupt", "WakeupSchedule_BUPT (dIT8Zv)", "Apache-2.0",
        "十二个教务解析器的上游: 强智全家族 (qz/qz_with_node/qz_br/qz_crazy/qz_old)、老版正方、URP、青果、新正方、HNUST 与 Parser 设计"
    ),
    AttributionEntry(
        "foundational-wakeup-kotlin", "WakeupSchedule_Kotlin (YZune)", "Apache-2.0",
        "经典金智 EAMS 导入实现 (TaskActivity 位图解析) 的参考"
    ),
    AttributionEntry(
        "foundational-cqu-js", "时光课程表 cqu.js", "",
        "重庆大学门户 REST 协议 (session / 课表 / 作息三接口) 的分析依据"
    ),
    AttributionEntry(
        "foundational-shiguang", "shiguang_warehouse (XingHeYuZhuan)", "MIT",
        "武汉理工大学 whut_01.js 节次映射表来源。kcbcxby 协议、经典金智 EAMS (hunnu/uestc/hpu) 与新正方网格视图 (zhengfang_01) 的协议形态参考"
    ),
    AttributionEntry(
        "foundational-zfn", "zfn_api (openschoolcn)", "MPL-2.0",
        "新正方 jwglxt kbList 接口形态交叉验证"
    ),
    AttributionEntry(
        "foundational-flow", "FlowCourse (jiaweiyaya)", "GPL-3.0",
        "新正方 kbList 主流形态与 jc 多形态交叉验证"
    ),
    AttributionEntry(
        "foundational-iwut", "iwut (TokenTeam)", "AGPL-3.0 · 仅参考协议形态",
        "武汉理工大学节次 DM 映射的协议佐证 (未引用代码)"
    ),
    AttributionEntry(
        "foundational-shangkeschedule", "「上课」shangkeschedule (qiqqqqq517)", "Apache-2.0",
        "1776 校学校登记表在名单交叉复核中的对照数据源"
    )
)

private data class PerSchoolEntry(val id: String, val title: String, val usage: String)

private val perSchoolEntries: List<PerSchoolEntry> = listOf(
    PerSchoolEntry(
        "school-hfut", "合肥工业大学 HFUT",
        "HFUT-Schedule (Chiu-xaH, MIT)\nHfutOpenApi (BoynChan, MIT)\nhfut_schedule_hacker (Aoi-cn)\ndjango-hfut-auth (elonzh, MIT)\nhfut-api (hfut-soft-ware)\nhfut-api (SnowingFox)\nhfut_api_service (onlineG2)\nHFUTer (BrikerMan)\nHFUTICS (ssyu0808)\nAiSchedule-for-hfut (imnuke, GPL-3.0)\nAISchedule (HualiNox)\nclassduck (luyishui)"
    ),
    PerSchoolEntry(
        "school-seu", "东南大学 SEU",
        "SEUTimetable (sakimidare, Apache-2.0)\nAetik-yue/hormone (SEU SSO 入口)\nluzy99/SEUAutoLogin"
    ),
    PerSchoolEntry(
        "school-zju", "浙江大学 ZJU",
        "zju-ical-py (Xecades, LGPL-2.1)"
    ),
    PerSchoolEntry(
        "school-ustc", "中国科学技术大学 USTC",
        "USTC-timetable-to-ics (1970633640)\nustc-course-timetable (HowardZorn, GPL-3.0)\nustc-timetable (kirsh1, AGPL-3.0)"
    ),
    PerSchoolEntry(
        "school-scu", "四川大学 SCU",
        "ScuTimetable (Z-P-J)"
    ),
    PerSchoolEntry(
        "school-neu", "东北大学 NEU",
        "neu_wisedu2wakeup (CreamPig233)\nPopulusYang/NeuTimetable\nneucn/elise\nRekaYOO/NEU-JWXT-Toolkit\nPeterPtroc/neu-jwxt-to-wakeup\nleavesvv-source/NEU-Timetable"
    ),
    PerSchoolEntry(
        "school-cqu", "重庆大学 CQU",
        "时光课程表 cqu.js (茵符草)\n321CQU/pymycqu\nBillYang2016/CQU-class2ics\nhaowang02/CourseMonitor\nLengerHu/CQU_classtabletoics\nHagb/cqu_timetable_new\nVayneDuan/CQU-Grade-Monitor\nweearc/cm-http-api\nbarryZZJ/course_to_calander_converter"
    ),
    PerSchoolEntry(
        "school-whut", "武汉理工大学 WHUT",
        "courseTable (acm910)"
    ),
    PerSchoolEntry(
        "school-uestc", "电子科技大学 UESTC",
        "MilLoong/UESTC-EAMS-Helper-App\nMilLoong/UESTC-EAMS-Helper-Python\nKaranocaVe/UESTCJWCWatchdog\nwhtsky/uestc-eams-cleartimeout-userscript\nSunmxt/UESTC-EAMS"
    ),
    PerSchoolEntry(
        "school-gdut", "广东工业大学 GDUT",
        "N0tExpectErr0r/GDUT-ClassTimeTable\nRichard-Zheng/GDUT-Schedule-ng\nStarArchive/gdut-course-frontend\nStarArchive/gdut-course-backend\nHoneQ7/GDUT_iOS_Timetable"
    ),
    PerSchoolEntry(
        "school-gdufe", "广东财经大学 GDUFE",
        "jkgeekJack/Android-GDUFE-JWC-SDK-1.0.0\nKiteio/GDUFE-wrapper"
    ),
    PerSchoolEntry(
        "school-gduf", "广东金融学院 GDUf",
        "Kiteio/Punica\ngduf-finmind"
    ),
    PerSchoolEntry(
        "school-gdufs", "广东外语外贸大学 GDUFS",
        "yongjianzheng/Gdufszhushou\nCrazioker/agency"
    ),
    PerSchoolEntry(
        "school-gdmu", "广东医科大学 GDMU",
        "感谢用户协助确认新正方 zf_new 教务协议"
    ),
    PerSchoolEntry(
        "school-csust", "长沙理工大学 CSUST",
        "zHElEARN/CSUSTKit\nCreaMakers/EduSpider\ntimeisthe/CSUSTDataGet\nJulius-lq/EduAdminSystem\nJS-CAUTION/csust-course-schedule"
    ),
    PerSchoolEntry(
        "school-bupt", "北京邮电大学 BUPT",
        "helium777/bupt-course-grab\nJmPotato/BUPT-Grader\nSeizzzz/Auto-Login-BUPT"
    ),
    PerSchoolEntry(
        "school-pku", "北京大学 PKU",
        "zhongxinghong/PKUAutoElective\nthezzisu/pku-elective\nHovennnnn/PKUAutoElective2023\nLihhan/AutoElective_4_PKU\nAuYang261/PKU_Elective_Toolset"
    ),
    PerSchoolEntry(
        "school-buct", "北京化工大学 BUCT",
        "MarkYangKp/ZhengFangJY"
    ),
    PerSchoolEntry(
        "school-ucas", "中国科学院大学 UCAS",
        "ldiex/UCAS_Course_Schedule_Convertor\nHurray0/UCAS_GET_Course\ncld378632668/ucas_course_tool\nGentleCP/UCAS-Helper\nwirsbf/TraintimePda-UCAS\ntbjuechen/sep-api"
    ),
    PerSchoolEntry(
        "school-bjfu", "北京林业大学 BJFU",
        "Bloomberg2000/bjfu_course_ics_generator\nBloomberg2000/bjfu_util.py"
    ),
    PerSchoolEntry(
        "school-ahu", "安徽大学 AHU",
        "Tonyseth/AHU_JW_GPA_Calculator\nAhu_Plus (abydym, GPL-3.0)"
    ),
    PerSchoolEntry(
        "school-nefu", "东北林业大学 NEFU",
        "bboy-xp/nefu-crawler\nheyMahalo/crouse_select"
    ),
    PerSchoolEntry(
        "school-dhu", "东华大学 DHU",
        "tk.dcmmcc\nBad-086/DHU_CourseMonitor"
    ),
    PerSchoolEntry(
        "school-ynufe", "云南财经大学 YNUFE",
        "NINIYOYYO/ynufe-campus-app\nMiaoWuNYA/ynufeRealLogin"
    ),
    PerSchoolEntry(
        "school-bit", "北京理工大学 BIT",
        "BIT-Login (BIT101-dev)"
    ),
    PerSchoolEntry(
        "school-bistu", "北京信息科技大学 BISTU",
        "iBistu (ProjektMing)"
    ),
    PerSchoolEntry(
        "school-ahujz", "安徽建筑大学 AHU-JZ",
        "JdaAssist (CH4019, MIT)"
    ),
    PerSchoolEntry(
        "school-cqytu", "重庆邮电大学移通学院 CQYTU",
        "CQYTZFCheckScores (xM3GAN, Apache-2.0)"
    ),
    PerSchoolEntry(
        "school-scau", "华南农业大学 SCAU",
        "ScheduleXParser_SCAU (greyovo)"
    ),
    PerSchoolEntry(
        "school-qlu", "齐鲁工业大学 QLU",
        "JW-spider (Zhy423310825)"
    ),
    PerSchoolEntry(
        "school-bhu", "渤海大学 BHU",
        "BohaiServiceDome (joun233)"
    ),
    PerSchoolEntry(
        "school-nepu", "东北石油大学 NEPU",
        "WeNEPU (cutiechi)"
    ),
    PerSchoolEntry(
        "school-nust", "南京理工大学 NUST",
        "HeraldStudentCurriculum (idailylife)"
    ),
    PerSchoolEntry(
        "school-buaa-byxt", "北京航空航天大学 byxt (2026-09)",
        "fontlos/buaa-api (Rust, MIT)\nBUAASubnet/UBAA (Kotlin, MIT)\nCoolwindHF/buaa2wakeup (Python, MIT)\n" +
            "awesome-buaa-cs/buaa-curriculum (API.md 旁证)\ncantBeFoundGroup/OpenBUAA (Python)\n" +
            "el-ev/BUAA-ics-gen (Python, MIT)\nKrignd/KAgenda (Kotlin)\nYiki21/iclass_buaa_tui (Rust, GPL-3.0)\n" +
            "Lidozs55/BUAAer-Smart-Schedule-on-electron (Vue)\nWhXcjm/buaa-byxt-aischedule (JS, GPL-3.0)\n" +
            "MeanZhang/buaa-ai-schedule (JS, MIT, archived)\nAlyssumira/BUAA-Schedule (Kotlin, MIT)\n" +
            "lyy1119/BuaaScheduleRender (Go, MIT, GSMIS 研究生形态参考)\n" +
            "zjafb/BUAA-Hangzhou-Schedule (MIT, UBAA fork, 杭州校区旁证)"
    ),
    PerSchoolEntry(
        "school-bjtu", "北京交通大学 BJTU",
        "bjtu_mis_Android (wan300, MIT)\nBJTU-MIS-HarmonyOS (Anyes666, MIT)\nBJTUselfService (HFDLYS, MIT)\n" +
            "bjtu-cli (fish2lab)\nBJTUselfService-macOS (fish2lab)\nBJTU-course-assistant (s1y4x1)\n" +
            "ZiuChen/userscript (MIT)\nBJTU-iCalendar-Generator (ymzhang-cs, MIT)\nbjtu-timetable (Moliseeee)\n" +
            "BJTU-course-autoget-program (hyskr)\nBjtuCoursePlatform (57Darling02)\nbjtuDean (jlytwhx, MIT)\n" +
            "bjtubox_python (jlytwhx)\nCampus-Mate (Orien233)\nBJTU-STU-MCP (ymzhang-cs)\n" +
            "CourseRobber (xschur)\nFuturemind-BJTU\nBJTU_ezRate (Yukikasu, MIT)\n" +
            "bjtu_teaching_assessment (xxxand, MIT)\nBJTU-script (Coconut00)\nBJTU-CC (aooxin)\n" +
            "CourseTable (etherealviator, MIT)\nZF-Assistant (mcdona1d)\n" +
            "Greasy Fork 430918 北交大iCalender课表生成"
    ),
    PerSchoolEntry(
        "school-jou", "江苏海洋大学 JOU",
        "酱海带 jianghaidai (sunjingquan, 闭源参考, 仅协议分析未复用)\nJOU-Campus-Guide (sunjingquan)\njou_course_bot (brodamndamn)\nWehhit-server (dengjj)\nWehhit (zqy1)\nGrain (LeeReindeer, 浙江海洋大学, GPL-3.0)\n家庭记账系统 finance (GeorgeLeoo)\nfinance-server (GeorgeLeoo)\nJStore (GeorgeLeoo)\nRSSHub jou 路由 (RSSHub, MIT)"
    ),
    PerSchoolEntry(
        "school-ysu", "燕山大学 YSU",
        "LzBsA (github.com/LzBsA, boya_pp 协议适配原始提交, PR 复活)\nqnxg/hnu_query (qnxg, AGPL-3.0)\nqnxg/weihuda_backend (qnxg)\nheriec/suda-yjs-shedule (heriec)\ndlutor/chaoxingbook (dlutor, MIT)"
    ),
    PerSchoolEntry(
        "school-swjtu", "西南交通大学 SWJTU",
        "AmaneSuzuha000/SWJTU_Login (YHXT CAS + ytoken cookie + common API 直接证据)\n1-nuo/swjtu-course-grabber (ytoken 请求头 + JWT sub 学号 + SM2 选课加密)\nArex-lbb/auto-course-grabber (JWT + SM2 + A0422 失效码)\n1837634311/SWJTU-Course-Management-Script (GPL-3.0, TMS/vatuu 反向证据)\nHackSwjtu/Postime (MIT, 老教务网反向证据)\nlpzams/swjtu-course-crawler (旧 vatuu 反向证据)\n949144093/SWJTU-JiaoWuAutoLogin (旧 vatuu 反向证据)\nkakasearch/course_download (旧 vatuu 反向证据)\nzx1411057234/VatuuSpider (旧 vatuu 反向证据)\nkashaku/no-vatuu-evaluation (旧 vatuu 反向证据)\nJoe-create-star/swjtu-dektx-reminder (MIT, OCW/YETHAN 多租户旁证)"
    ),
    PerSchoolEntry(
        "school-wakeup-family", "WakeUp 兼容协议族调研",
        "Dawn-Course (HF-CYGG, GPL-3.0)\nWakeUp_SHU (ershiyidian)\nCourseHelper (jiangyiqi99, GPL-3.0)\naischedule-lit-kingosoft (icepie, MIT)\nXiaoAISchedule_hebust (web1n)\nai-schedule-chaoxing (moeshin, MIT)\ntzvcst-schedule-chaoxing (Sittymin, AGPL-3.0)\nxiaoai-shuwei-course (ZKJJaker, 反向证据)\njxufe-auto-evaluate (wzj1122, MIT)\nKINGOSOFT-LOGIN (52funny)\nxiaoaiSchedule (xiaxiaoyu8)\nmi-schedule (Kou-JunHao, MIT)\nAISchedule-xjsf (ltxhhz, MIT)\nAIScheduleSCAU (greyovo)\nMI_AI_Course_Schedule (ceresOPA)\nAISchedule-QiangZhi (MyLikeGirl)\nclasspush (sungithub270, GPL-3.0)\nXiaoAiScheduleOfSUOT (trueWangSyutung)\nXiaoAiCurriculumSchedule (LukeJean)\ngetICS (Konata09)\nWITClassScheduleToCalendar (DOROMOLLL, MIT)\nCrawlerCourseTable (canliture)\nSYU_KINGGOClassSel (XTAI9)\nhait_AICourseTable (zzzsq1)\nAIShedule_cqwu (cqwu-ehall, AGPL-3.0)\nWakeUpSchedule (Daydream357, MIT)\nshike-android (sw7943604-del)\nshiguang_Tester (XingHeYuZhuan, MIT)\ndutsso (yuanyuanzijin)\npub-docs (zfman, 青果接口文档)\neduData-GoBack (huhu415)\nNUISTTable (zyc-816)\nSCAU-Grad-Automatically-Fill-Evaluation-Form-JS (jiefing, Gwork 族控件命名旁证)"
    ),
    PerSchoolEntry(
        "school-four-school-jw", "四校教务协议交叉验证（2026-09）",
        "NWUPL: dream2333/NWUPL-Pure-EMS (间接协议旁证)\nLIXIN: classic EAMS 采集形态（未复制代码）\nKMUST: linling-zy/kust-schedule (间接协议旁证, Apache-2.0)\nNUIT: 3056810551/nuit-class-schedule (直接字段旁证, 未复制代码)"
    )
)

private data class ContributorEntry(
    val id: String,
    val title: String,
    val meta: String,
    val profileUrl: String,
    @androidx.annotation.StringRes val usageRes: Int
)

private val contributorEntries: List<ContributorEntry> = listOf(
    ContributorEntry(
        "contributor-jim139129", "jim139129", "GitHub @jim139129", "github.com/jim139129",
        R.string.license_contributor_jim139129
    ),
    ContributorEntry(
        "contributor-YYiChen", "YYiChen", "GitHub @YYiChen", "github.com/YYiChen",
        R.string.license_contributor_YYiChen
    ),
    ContributorEntry(
        "contributor-LzBsA", "LzBsA", "GitHub @LzBsA", "github.com/LzBsA",
        R.string.license_contributor_LzBsA
    )
)
