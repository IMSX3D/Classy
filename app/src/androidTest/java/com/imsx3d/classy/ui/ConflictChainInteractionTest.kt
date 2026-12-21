package com.imsx3d.classy.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.ConflictClusterCard
import com.imsx3d.classy.ui.component.TimeSlot
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.util.ConflictCluster
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ConflictChainInteractionTest {
    private lateinit var cardShape: androidx.compose.ui.graphics.Shape
    private val rounds = mutableMapOf<String, Int>()
    private val compose = createComposeRule()
    @get:Rule val rules: org.junit.rules.TestRule = org.junit.rules.RuleChain.outerRule(ClassyForegroundRule()).around(compose)
    @Test fun everyChainMemberFoldSwitchesAndReturnsWithoutOpeningDetails() {
        val rows = listOf(course(1, 1, 3), course(2, 4, 3), course(3, 1, 4))
        var top by mutableStateOf<Long?>(2L)
        var opens = 0
        var writes = 0
        val slots = (1..6).map { n ->
            val start = LocalTime.of(7 + n, 0)
            TimeSlot("$n", start, start.plusMinutes(45), start.toString(), start.plusMinutes(45).toString(), n, n)
        }
        compose.setContent { SleepyThemeProvider {
            cardShape = com.imsx3d.classy.ui.theme.SleepyTheme.shapes.medium
            Box(Modifier.padding(16.dp)) {
                ConflictClusterCard(ConflictCluster(1, rows), "fold", top,
                    onPickTop = { top = it; writes++ }, onCourseClick = { opens++ },
                    colW = 120.dp, rowH = 52.dp, maxNode = 6, timeW = 0.dp,
                    gapW = 0.dp, gapH = 4.dp, timeSlots = slots, isGrey = false,
                    modifier = Modifier.testTag("chain"))
            }
        } }
        val node = compose.onNodeWithTag("chain")
        val initial = node.captureToImage().asAndroidBitmap()
        val initialState = layerState("chain-initial", node)
        for (startDp in listOf(156f, 0f, 156f)) {
            node.performTouchInput { down(Offset(width - 8f, height * (startDp + 6f) / 308f)) }
            compose.waitForIdle()
            assertTrue("Held feedback must expose a captured true state",
                layerState("chain-held", node).any { (key, value) -> key.endsWith("/stateValue") && value == "true" })
            node.performTouchInput { cancel() }
            compose.runOnIdle { assertEquals(2L, top); assertEquals(0, opens) }
            node.performTouchInput { click(Offset(width - 8f, height * (startDp + 6f) / 308f)) }
            compose.runOnIdle { assertEquals("each folded corner must switch", 3L, top); assertEquals(0, opens) }
            node.performTouchInput { click(Offset(width - 8f, height * 6f / 308f)) }
            compose.runOnIdle { assertEquals(2L, top); assertEquals(0, opens) }
            assertEquals("Round-trip draw/layer/press state", initialState, layerState("chain-return", node))
            checkImage("chain", initial, node.captureToImage().asAndroidBitmap(), emptyList())
        }
        compose.runOnIdle { assertEquals(6, writes) }
        node.performTouchInput { click(Offset(width / 2f, height * 0.7f)) }
        compose.runOnIdle { assertEquals(1, opens) }
    }
    @Test fun unequalStackRoundTrip() = unequal("stack")
    @Test fun unequalRailRoundTrip() = unequal("rail")
    @Test fun unequalFoldRoundTrip() = unequal("fold")

    private fun unequal(style: String) {
        val rows = listOf(course(1, 1, 4), course(2, 2, 1))
        var top by mutableStateOf<Long?>(2L)
        var opens = 0
        var writes = 0
        val slots = (1..6).map { n ->
            val start = LocalTime.of(7 + n, 0)
            TimeSlot("$n", start, start.plusMinutes(45), start.toString(), start.plusMinutes(45).toString(), n, n)
        }
        compose.setContent { SleepyThemeProvider {
            cardShape = com.imsx3d.classy.ui.theme.SleepyTheme.shapes.medium
            Box(Modifier.padding(16.dp)) {
                ConflictClusterCard(ConflictCluster(1, rows), style, top,
                    onPickTop = { top = it; writes++ }, onCourseClick = { opens++ },
                    colW = 120.dp, rowH = 52.dp, maxNode = 6, timeW = 0.dp,
                    gapW = 0.dp, gapH = 4.dp, timeSlots = slots, isGrey = false,
                    modifier = Modifier.testTag("unequal"))
            }
        } }
        val node = compose.onNodeWithTag("unequal")
        val initial = node.captureToImage().asAndroidBitmap()
        val initialContours = if (style in listOf("rail", "stack")) cardContours(node) else emptyList()
        val initialState = layerState("$style-initial", node)
        repeat(3) {
            node.performTouchInput {
                val point = if (style == "fold") Offset(width - 8f, height * 58f / 204f)
                    else Offset(width / 2f, height * .8f)
                down(point)
            }
            compose.waitForIdle()
            assertTrue("Held feedback must expose a captured true state",
                layerState("$style-held", node).any { (key, value) -> key.endsWith("/stateValue") && value == "true" })
            node.performTouchInput { cancel() }
            compose.runOnIdle { assertEquals(2L, top); assertEquals(0, opens) }
            node.performTouchInput {
                click(if (style == "fold") Offset(width - 8f, height * 58f / 204f)
                    else Offset(width / 2f, height * .8f))
            }
            compose.runOnIdle { assertEquals(1L, top); assertEquals(0, opens) }
            node.performTouchInput {
                click(Offset(width - 8f, height * (if (style == "fold") 6f else 90f) / 204f))
            }
            compose.runOnIdle { assertEquals(2L, top); assertEquals(0, opens) }
            assertEquals("Round-trip draw/layer/press state", initialState, layerState("$style-return", node))
            checkImage("unequal-$style", initial, node.captureToImage().asAndroidBitmap(),
                if (style in listOf("rail","stack")) initialContours else emptyList())
        }
        compose.runOnIdle { assertEquals(6, writes) }
    }
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    private fun layerState(name: String, node: SemanticsNodeInteraction): Map<String, String> {
        val result = sortedMapOf<String, String>()
        val visited = java.util.IdentityHashMap<Any, Boolean>()
        fun inspect(value: Any?, path: String, depth: Int) {
            if (value == null || depth > 9 || visited.put(value, true) != null) return
            val cls = value.javaClass
            if (cls.name == "android.graphics.RenderNode" || cls.name.startsWith("androidx.compose.")) {
                for (method in cls.methods.filter { it.parameterCount == 0 && it.name in setOf("getScaleX", "getScaleY", "getAlpha", "getTranslationX", "getTranslationY") }) {
                    runCatching { result[path + "/" + method.name] = method.invoke(value).toString() }
                }
            }
            if (!cls.name.startsWith("androidx.compose.") && !cls.name.startsWith("com.imsx3d.classy.")) return
            generateSequence<Class<*>>(cls) { it.superclass }.takeWhile { it != Any::class.java }.forEach { type ->
                for (field in type.declaredFields) {
                    if (java.lang.reflect.Modifier.isStatic(field.modifiers)) continue
                    runCatching {
                        field.isAccessible = true
                        val child = field.get(value)
                        val key = path + "/" + field.name
                        if (child is androidx.compose.runtime.State<*>) {
                            val scalar = child.value
                            if (scalar is Boolean || scalar is Number) result["$key/stateValue"] = scalar.toString()
                        }
                        val lower = field.name.lowercase()
                        if (listOf("scalex", "scaley", "alpha", "translationx", "translationy", "press", "focus").any { it in lower }) {
                            val scalar = if (child is androidx.compose.runtime.State<*>) child.value else child
                            if (scalar is Number || scalar is Boolean) result[key] = scalar.toString()
                        }
                        if (child != null && (field.name.contains("layer", true) || field.name.contains("scope", true) || field.name.contains("renderNode", true) ||
                            field.name.contains("coordinator", true) || field.name.contains("wrapped", true) ||
                            child.javaClass.name.contains("DrawWithContent") || child.javaClass.name.contains("$"))) inspect(child, key, depth + 1)
                    }
                }
            }
        }
        fun visit(n: androidx.compose.ui.semantics.SemanticsNode, path: String) {
            inspect(n.layoutInfo, "$path/layout", 0)
            n.layoutInfo.getModifierInfo().forEachIndexed { i, info ->
                val p = "$path/modifier$i:${info.modifier.javaClass.simpleName}"
                inspect(info.modifier, p, 0)
                inspect(info.extra, "$p/extra", 0)
            }
            n.children.forEachIndexed { i, child -> visit(child, "$path/child$i") }
        }
        compose.runOnIdle { visit(node.fetchSemanticsNode(), "root") }
        val dir = evidenceDirectory()
        java.io.File(dir, "$name-layer-state.json").writeText(org.json.JSONObject(result as Map<*, *>).toString(2))
        assertTrue("Layer/press probe must read actual state, never an empty identity assumption", result.isNotEmpty())
        return result
    }

    private fun cardContours(node: SemanticsNodeInteraction): List<android.graphics.Path> {
        val root=node.fetchSemanticsNode()
        val origin=root.boundsInRoot.topLeft
        val density=androidx.compose.ui.unit.Density(androidx.test.platform.app.InstrumentationRegistry
            .getInstrumentation().targetContext.resources.displayMetrics.density)
        val result=mutableListOf<android.graphics.Path>()
        fun texts(n:androidx.compose.ui.semantics.SemanticsNode):List<String> =
            (if(n.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Text))
                n.config[androidx.compose.ui.semantics.SemanticsProperties.Text].map {it.text} else emptyList()) + n.children.flatMap(::texts)
        fun visit(n:androidx.compose.ui.semantics.SemanticsNode) {
            if(n.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick) && texts(n).any {it.startsWith("Chain ")}) {
                val b=n.boundsInRoot
                val outline=cardShape.createOutline(androidx.compose.ui.geometry.Size(b.width,b.height),
                    androidx.compose.ui.unit.LayoutDirection.Ltr,density)
                val path=when(outline) {
                    is androidx.compose.ui.graphics.Outline.Generic->outline.path
                    is androidx.compose.ui.graphics.Outline.Rounded->androidx.compose.ui.graphics.Path().apply {addRoundRect(outline.roundRect)}
                    is androidx.compose.ui.graphics.Outline.Rectangle->androidx.compose.ui.graphics.Path().apply {addRect(outline.rect)}
                }
                result+=android.graphics.Path(path.asAndroidPath()).apply {offset(b.left-origin.x,b.top-origin.y)}
            } else n.children.forEach(::visit)
        }
        visit(root)
        assertTrue("Read the actual two or three painted course cards", result.size in 2..3)
        return result
    }

    private fun checkImage(name: String, before: android.graphics.Bitmap, after: android.graphics.Bitmap,
        contours:List<android.graphics.Path>) {
        val round = (rounds[name] ?: 0) + 1
        rounds[name] = round
        val dir = evidenceDirectory()
        for ((suffix, bitmap) in listOf("before" to before, "after" to after)) {
            java.io.File(dir, "$name-round$round-$suffix.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        assertEquals(before.width, after.width)
        assertEquals(before.height, after.height)
        val w = before.width; val h = before.height
        val transparent = (0 until w).any { android.graphics.Color.alpha(before.getPixel(it, 0)) < 255 } ||
            (0 until h).any { android.graphics.Color.alpha(before.getPixel(0, it)) < 255 }
        val bg = before.getPixel(0, 0)
        fun background(x: Int, y: Int): Boolean {
            val pixel = before.getPixel(x, y)
            return if (transparent) android.graphics.Color.alpha(pixel) == 0 else
                listOf(0, 8, 16, 24).all { shift -> kotlin.math.abs(((pixel ushr shift) and 255) - ((bg ushr shift) and 255)) <= 1 }
        }
        val outside = BooleanArray(w * h)
        val queue = java.util.ArrayDeque<Int>()
        fun visit(x: Int, y: Int) {
            if (x !in 0 until w || y !in 0 until h) return
            val i = y * w + x
            if (!outside[i] && background(x,y)) { outside[i] = true; queue.add(i) }
        }
        for (x in 0 until w) { visit(x,0); visit(x,h-1) }
        for (y in 0 until h) { visit(0,y); visit(w-1,y) }
        while (queue.isNotEmpty()) {
            val i=queue.removeFirst(); val x=i%w; val y=i/w
            visit(x-1,y); visit(x+1,y); visit(x,y-1); visit(x,y+1)
        }
        val contourMask = if(contours.isEmpty()) null else android.graphics.Bitmap.createBitmap(w,h,
            android.graphics.Bitmap.Config.ARGB_8888).also {mask->
            val canvas=android.graphics.Canvas(mask)
            val clear=android.graphics.Paint().apply {xfermode=android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)}
            val stroke=android.graphics.Paint().apply {color=android.graphics.Color.WHITE;style=android.graphics.Paint.Style.STROKE;strokeWidth=4f;isAntiAlias=false}
            contours.forEach {path->canvas.drawPath(path,clear);canvas.drawPath(path,stroke)}
            java.io.File(dir,"$name-round$round-contour-mask.png").outputStream().use {
                mask.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
            }
        }
        fun edge(x: Int, y: Int): Boolean {
            if(contourMask!=null) return android.graphics.Color.alpha(contourMask.getPixel(x,y))>0
            for (dy in -2..2) for (dx in -2..2) {
                if (dx*dx+dy*dy > 4) continue
                val nx=x+dx; val ny=y+dy
                val neighborOutside = nx !in 0 until w || ny !in 0 until h || outside[ny*w+nx]
                if (neighborOutside != outside[y*w+x]) return true
            }
            return false
        }
        var strictPixels=0; var edgePixels=0; var maximum=0; var strictMaximum=0
        for (x in 0 until before.width) for (y in 0 until before.height) {
            val a = before.getPixel(x, y)
            val b = after.getPixel(x, y)
            val excluded=edge(x,y)
            if (excluded) edgePixels++ else strictPixels++
            for (shift in listOf(0, 8, 16, 24)) {
                val delta=kotlin.math.abs(((a ushr shift) and 255) - ((b ushr shift) and 255))
                maximum=maxOf(maximum,delta)
                if (!excluded) {
                    strictMaximum=maxOf(strictMaximum,delta)
                    assertTrue("$name round $round changed strict pixel ($x,$y): $delta", delta <= 1)
                }
            }
        }
        assertTrue("An edge mask cannot exclude the card interior", strictPixels > w*h/2)
        java.io.File(dir,"round-results.jsonl").appendText(org.json.JSONObject()
            .put("name",name).put("round",round).put("strictPixels",strictPixels).put("edgePixels",edgePixels)
            .put("maximumChannelDelta",maximum).put("strictMaximum",strictMaximum).toString()+"\n")
    }
    private fun evidenceDirectory(): java.io.File {
        val run = androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("runId", "manual")!!
        require(run.matches(Regex("[A-Za-z0-9_.-]+")))
        return java.io.File(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .targetContext.getExternalFilesDir(null), "boundary/767-$run").apply { mkdirs() }
    }

    private fun course(id: Long, start: Int, count: Int) = CourseEntity(id = id, tableId = 98000,
        groupId = "chain-$id", courseName = "Chain $id", day = 1, startNode = start,
        step = count, startWeek = 1, endWeek = 16, color = "#AACCEE")
}
