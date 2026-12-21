package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.data.jw.JwCellGridParser
import com.imsx3d.classy.data.jw.JwParseDiagnostics
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

enum class FrameCaptureStatus {
    OK,
    EMPTY_SEMESTER,
    WRONG_PAGE,
    CROSS_DOMAIN_IFRAME_BLOCKED,
    CONTAINER_EMPTY_AFTER_DELAY,
    SESSION_EXPIRED,
    IFRAME_NAV_PENDING,
    UNKNOWN
}

data class FrameCaptureResult(
    val selectedFramePath: List<String>?,
    val html: String,
    val matchedAnchors: List<String>,
    val courseCount: Int = 0,
    val status: FrameCaptureStatus,
    val blockedFrames: List<String> = emptyList(),
    val retryCount: Int = 0,
    val maxDepthReached: Int = 0,
    val skippedFrames: List<String> = emptyList(),
    /** 用户可读诊断片段(不含学号/Cookie/HTML 原文 — 隐私红线) */
    val diagnosticHint: String = "",
    val allFrames: List<Pair<String, String>> = emptyList()
)

data class FrameSnapshot(
    val frameName: String?,
    val frameSrc: String?,
    val depth: Int,
    val parentPath: List<String>,
    val outerHTML: String?,
    val blockedDomain: String?
) {
    companion object {
        fun fromJson(json: String): FrameSnapshotList = FrameSnapshotList.fromJson(json)
    }
}

data class FrameSnapshotList(
    val url: String,
    val declaredMaxDepth: Int,
    val frames: List<FrameSnapshot>
) {
    companion object {
        fun fromJson(json: String): FrameSnapshotList {
            if (json.isBlank()) return FrameSnapshotList("", 0, emptyList())
            return try {
                val obj = JSONObject(json)
                val url = obj.optString("url", "")
                val depth = obj.optInt("depth", 0)
                val frames = mutableListOf<FrameSnapshot>()
                val arr = obj.optJSONArray("frames") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val f = arr.optJSONObject(i) ?: continue
                    val htmlStr = f.optString("html", "")
                    val blockedStr = f.optString("blocked", "")
                    frames += FrameSnapshot(
                        frameName = f.optString("name", "").ifBlank { null },
                        frameSrc = f.optString("src", "").ifBlank { null },
                        depth = f.optInt("depth", 0),
                        parentPath = (0 until f.optJSONArray("path")?.length().let { len -> len ?: 0 })
                            .map { j -> f.optJSONArray("path")!!.getString(j) },
                        outerHTML = htmlStr.ifBlank { null },
                        blockedDomain = blockedStr.ifBlank { null }
                    )
                }
                FrameSnapshotList(url, depth, frames)
            } catch (e: Exception) {
                FrameSnapshotList("", 0, emptyList())
            }
        }
    }
}

object FrameTraversalTree {
    val ANCHORS: List<String> = listOf(
        "Table1", "blacktab", "kbtable", "kbgrid_table_0", "kblist_table", "kbList", "kbxx", "timetable", "_dgdata"
    )

    private fun anchorNeedle(anchor: String): List<String> =
        if (anchor.startsWith("_")) {
            listOf("$anchor\"", "$anchor'")
        } else {
            listOf("id=\"$anchor\"", "id='$anchor'", "class=\"$anchor\"", "class='$anchor'")
        }

    fun findAnchors(html: String): List<String> {
        if (html.isEmpty()) return emptyList()
        val lower = html.lowercase()
        if (JwCellGridParser.matches(html)) return listOf("td.cell[sid]")
        return ANCHORS.filter { anchor ->
            anchorNeedle(anchor).any { needle -> lower.contains(needle.lowercase()) }
        }
    }

    fun findBlockedFrames(snapshots: FrameSnapshotList): List<String> {
        return snapshots.frames.mapNotNull { f ->
            val domain = f.blockedDomain ?: return@mapNotNull null
            val name = f.frameName ?: f.frameSrc?.trim()?.takeLastWhile { it != '/' } ?: "unknown"
            "$name@${shortDomain(domain)}"
        }
    }

    private fun shortDomain(src: String): String = try {
        URI(src).host ?: src.take(80)
    } catch (e: Exception) {
        src.take(80)
    }

    val LOGIN_FINGERPRINTS: List<Pair<String, String>> = listOf(
        "__viewstate" to "zf/ASP.NET",
        "type=\"password\"" to "zf/ASP.NET",
        "checkcode.aspx" to "zf",
        "logon.do" to "qz",
        "verifycode.servlet" to "qz",
        "logintoxk" to "qz",
        "login_slogin.html" to "zf_new",
        "/authserver/login" to "cf",
        "/iaaa/oauth.jsp" to "pku",
        "appid=syllabus" to "pku",
        "action=\"default.aspx\"" to "bnuz",
        "j_spring_security_check" to "urp_new",
        "cas/login" to "sso-cas",
        "请输入密码" to "通用",
        "会话已超时" to "通用",
        "请重新登录" to "通用",
        "您的账号在其它地方登录" to "qz-顶号"
    )

    fun looksLikeLoginPage(html: String): Boolean {
        if (html.isEmpty()) return false
        if (JwParseDiagnostics.LOGOUT_REDIRECT.containsMatchIn(html)) return true
        val lower = html.lowercase()
        var score = 0
        for ((kw, _) in LOGIN_FINGERPRINTS) {
            if (lower.contains(kw)) score++
        }
        return score >= 2
    }

    internal fun findLogoutRedirectFrame(snapshots: FrameSnapshotList, maxDepth: Int): FrameSnapshot? {
        return snapshots.frames
            .filter { it.outerHTML != null && it.depth <= maxDepth }
            .filter { JwParseDiagnostics.LOGOUT_REDIRECT.containsMatchIn(it.outerHTML!!) }
            .maxByOrNull { it.depth }
    }

    internal data class Candidate(
        val snapshot: FrameSnapshot,
        val anchors: List<String>,
        val order: Int
    )

    internal fun computeSkipped(
        snapshots: FrameSnapshotList,
        maxDepth: Int,
        candidates: List<Candidate>
    ): List<String> {
        val candidateFrames = candidates.map { it.snapshot }.toSet()
        val ancestorSet = HashSet<FrameSnapshot>()
        for (c in candidates) {
            val names = c.snapshot.parentPath.toSet()
            snapshots.frames.filterTo(ancestorSet) { it.frameName != null && it.frameName in names }
            ancestorSet.add(c.snapshot)
        }
        return snapshots.frames
            .filter { it.outerHTML != null && it.depth <= maxDepth }
            .filter { findAnchors(it.outerHTML!!).isEmpty() }
            .filter { it !in ancestorSet }
            .mapNotNull { it.frameName }
    }

    internal fun rankedCandidates(snapshots: FrameSnapshotList, maxDepth: Int = 8): List<Candidate> {
        return snapshots.frames
            .withIndex()
            .filter { (_, f) -> f.outerHTML != null && f.depth <= maxDepth }
            .map { (i, f) -> Candidate(f, findAnchors(f.outerHTML!!), i) }
            .filter { it.anchors.isNotEmpty() }
            .sortedWith(
                compareByDescending<Candidate> { it.anchors.size }
                    .thenByDescending { it.snapshot.depth }
                    .thenBy { it.order }
            )
    }

    fun selectBestFrame(snapshots: FrameSnapshotList, maxDepth: Int = 8): FrameCaptureResult {
        val blocked = findBlockedFrames(snapshots)
        val reachable = snapshots.frames.filter { it.outerHTML != null && it.depth <= maxDepth }
        val maxDepthReached = snapshots.frames.maxOfOrNull { it.depth } ?: 0
        val allFrames = reachable.map { f ->
            (f.parentPath + (f.frameName ?: "(top)")).joinToString("_") to (f.outerHTML ?: "")
        }
        val logoutFrame = findLogoutRedirectFrame(snapshots, maxDepth)
        if (logoutFrame != null) {
            return FrameCaptureResult(
                selectedFramePath = logoutFrame.parentPath + (logoutFrame.frameName ?: ""),
                html = logoutFrame.outerHTML ?: "",
                matchedAnchors = emptyList(),
                status = FrameCaptureStatus.SESSION_EXPIRED,
                blockedFrames = blocked,
                maxDepthReached = maxDepthReached,
                skippedFrames = emptyList(),
                diagnosticHint = "检测到登录页/会话过期特征(${logoutFrame.frameName ?: "(top)"} 含 logout.aspx 跳转脚本)，请重新登录后再点「导入此页」",
                allFrames = allFrames
            )
        }
        val candidates = rankedCandidates(snapshots, maxDepth)
        val best = candidates.firstOrNull()
        val skipped = computeSkipped(snapshots, maxDepth, candidates)
        if (best != null) {
            return FrameCaptureResult(
                selectedFramePath = best.snapshot.parentPath + (best.snapshot.frameName ?: ""),
                html = best.snapshot.outerHTML ?: "",
                matchedAnchors = best.anchors,
                status = FrameCaptureStatus.OK,
                blockedFrames = blocked,
                maxDepthReached = maxDepthReached,
                skippedFrames = skipped,
                allFrames = allFrames
            )
        }

        val ucasFrame = reachable
            .filter { f ->
                val html = f.outerHTML ?: return@filter false
                val lower = html.lowercase()
                lower.contains("<title>个人课表</title>") &&
                    lower.contains("/course/coursetime/")
            }
            .maxByOrNull { it.depth }
        if (ucasFrame != null) {
            return FrameCaptureResult(
                selectedFramePath = ucasFrame.parentPath + (ucasFrame.frameName ?: ""),
                html = ucasFrame.outerHTML ?: "",
                matchedAnchors = listOf("ucas-personSchedule"),
                status = FrameCaptureStatus.OK,
                blockedFrames = blocked,
                maxDepthReached = maxDepthReached,
                skippedFrames = skipped,
                allFrames = allFrames
            )
        }

        val loginFrame = reachable.filter { looksLikeLoginPage(it.outerHTML!!) }
            .maxByOrNull { it.depth }
        if (loginFrame != null) {
            return FrameCaptureResult(
                selectedFramePath = loginFrame.parentPath + (loginFrame.frameName ?: ""),
                html = loginFrame.outerHTML ?: "",
                matchedAnchors = emptyList(),
                status = FrameCaptureStatus.SESSION_EXPIRED,
                blockedFrames = blocked,
                maxDepthReached = maxDepthReached,
                skippedFrames = skipped,
                diagnosticHint = "检测到登录页/会话过期特征(frame=${loginFrame.frameName ?: "(top)"})，请重新登录后再点「导入此页」",
                allFrames = allFrames
            )
        }
        if (blocked.isNotEmpty()) {
            return FrameCaptureResult(
                selectedFramePath = null,
                html = "",
                matchedAnchors = emptyList(),
                status = FrameCaptureStatus.CROSS_DOMAIN_IFRAME_BLOCKED,
                blockedFrames = blocked,
                maxDepthReached = maxDepthReached,
                skippedFrames = skipped,
                diagnosticHint = blocked.joinToString("、"),
                allFrames = allFrames
            )
        }
        return FrameCaptureResult(
            selectedFramePath = reachable.firstOrNull()?.let { it.parentPath + (it.frameName ?: "") },
            html = reachable.firstOrNull()?.outerHTML ?: "",
            matchedAnchors = emptyList(),
            status = FrameCaptureStatus.WRONG_PAGE,
            blockedFrames = blocked,
            maxDepthReached = maxDepthReached,
            skippedFrames = skipped,
            diagnosticHint = if (reachable.isEmpty()) "页面无可读 frame" else "当前页面未检测到课表容器",
            allFrames = allFrames
        )
    }

    fun rankAll(
        snapshots: FrameSnapshotList,
        maxDepth: Int = 8,
        parse: (String) -> List<*>
    ): FrameCaptureResult {
        val blocked = findBlockedFrames(snapshots)
        val maxDepthReached = snapshots.frames.maxOfOrNull { it.depth } ?: 0
        val logoutFrame = findLogoutRedirectFrame(snapshots, maxDepth)
        if (logoutFrame != null) {
            return FrameCaptureResult(
                selectedFramePath = logoutFrame.parentPath + (logoutFrame.frameName ?: ""),
                html = logoutFrame.outerHTML ?: "",
                matchedAnchors = emptyList(),
                status = FrameCaptureStatus.SESSION_EXPIRED,
                blockedFrames = blocked,
                maxDepthReached = maxDepthReached,
                skippedFrames = emptyList(),
                diagnosticHint = "检测到登录页/会话过期特征(${logoutFrame.frameName ?: "(top)"} 含 logout.aspx 跳转脚本)，请重新登录后再点「导入此页」"
            )
        }
        val candidates = rankedCandidates(snapshots, maxDepth)
        val skipped = computeSkipped(snapshots, maxDepth, candidates)

        var bestCount = 0
        var bestCandidate: Candidate? = null
        for (c in candidates) {
            val count = try {
                parse(c.snapshot.outerHTML!!).size
            } catch (t: Throwable) {
                0
            }
            if (count > bestCount) {
                bestCount = count
                bestCandidate = c
            }
        }

        val first = candidates.firstOrNull()
        if (bestCandidate != null && bestCount > 0) {
            return FrameCaptureResult(
                selectedFramePath = bestCandidate.snapshot.parentPath + (bestCandidate.snapshot.frameName ?: ""),
                html = bestCandidate.snapshot.outerHTML ?: "",
                matchedAnchors = bestCandidate.anchors,
                courseCount = bestCount,
                status = FrameCaptureStatus.OK,
                blockedFrames = blocked,
                maxDepthReached = maxDepthReached,
                skippedFrames = skipped
            )
        }

        if (first != null) {
            return FrameCaptureResult(
                selectedFramePath = first.snapshot.parentPath + (first.snapshot.frameName ?: ""),
                html = first.snapshot.outerHTML ?: "",
                matchedAnchors = first.anchors,
                courseCount = 0,
                status = FrameCaptureStatus.EMPTY_SEMESTER,
                blockedFrames = blocked,
                maxDepthReached = maxDepthReached,
                skippedFrames = skipped,
                diagnosticHint = "已尝试 ${candidates.size} 个含课表容器的 frame, 均未解析出课程"
            )
        }

        return selectBestFrame(snapshots, maxDepth)
    }
}

object RenderReadinessChecker {
    val DELAYED_CONTAINER_ANCHORS: List<String> =
        listOf("Table1Wrap", "kbgrid_table_0", "kblist_table", "kbcontent", "timetable_con")

    enum class Readiness { READY, DELAY, GIVE_UP }

    fun check(html: String, retryCount: Int): Readiness {
        if (retryCount >= 3) return Readiness.GIVE_UP
        if (html.isBlank()) return Readiness.DELAY
        val lower = html.lowercase()
        val hasDelayed = DELAYED_CONTAINER_ANCHORS.any { lower.contains(it.lowercase()) }
        if (hasDelayed) {
            val loadingText = lower.contains("加载中") || lower.contains("loading")
                || lower.contains("数据加载") || lower.contains("暂无数据")
            val gridEmpty = lower.contains("kbgrid_table_0") && !lower.contains("kbcontent")
            val listEmpty = lower.contains("kblist_table") && !lower.contains(".title ")
            if (loadingText || gridEmpty || listEmpty) return Readiness.DELAY
        }
        return Readiness.READY
    }

    fun checkBlankShell(html: String): Boolean {
        val stripped = html.replace(Regex("""\s"""), "")
        if (stripped.length >= 60) return false
        val lower = html.lowercase()
        if (!(lower.contains("<html") || lower.contains("<body"))) return false
        if (lower.contains("<table") || lower.contains("<div") || lower.contains("<form")) return false
        return true
    }

    fun delayedStatus(retryCount: Int): FrameCaptureStatus =
        if (retryCount >= 3) FrameCaptureStatus.CONTAINER_EMPTY_AFTER_DELAY else FrameCaptureStatus.OK
}
