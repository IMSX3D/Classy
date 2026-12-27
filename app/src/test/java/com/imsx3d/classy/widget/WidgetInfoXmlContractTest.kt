package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class WidgetInfoXmlContractTest {

    private val resXmlDir: File by lazy {
        sequenceOf(
            File("app/src/main/res/xml"),
            File("src/main/res/xml")
        ).first { it.isDirectory }
    }

    private val manifest: Element by lazy {
        val f = sequenceOf(
            File("app/src/main/AndroidManifest.xml"),
            File("src/main/AndroidManifest.xml")
        ).first { it.isFile }
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement
    }

    private fun toFqcn(androidName: String): String {
        val pkg = "com.imsx3d.classy"
        return if (androidName.startsWith(".")) "$pkg$androidName" else androidName
    }

    private val manifestReceivers: Map<String, String> by lazy {
        val out = mutableMapOf<String, String>()
        val receivers = manifest.getElementsByTagName("receiver")
        for (i in 0 until receivers.length) {
            val receiver = receivers.item(i) as Element
            val nameAttr = receiver.getAttribute("android:name")
            if (nameAttr.isNullOrEmpty()) continue
            val metas = receiver.getElementsByTagName("meta-data")
            for (j in 0 until metas.length) {
                val meta = metas.item(j) as Element
                if (meta.getAttribute("android:name") != "android.appwidget.provider") continue
                val resource = meta.getAttribute("android:resource")
                val key = resource.removePrefix("@xml/")
                if (key.endsWith("_widget_info") || key.endsWith("_widget_info.xml")) {
                    out[toFqcn(nameAttr)] = key.removeSuffix(".xml")
                }
            }
        }
        out
    }

    private val infoXmls: Map<String, Element> by lazy {
        resXmlDir.listFiles { f -> f.name.endsWith("_widget_info.xml") }
            ?.associate { f -> f.name.removeSuffix(".xml") to
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement }
            ?: emptyMap()
    }

    @Test
    fun `manifest registers exactly the variants in ALL_WIDGET_VARIANTS`() {
        val expected = ALL_WIDGET_VARIANTS
            .map { it.receiverClass.name }
            .toSet()
        assertEquals(expected, manifestReceivers.keys)
    }

    @Test
    fun `every manifest widget info resource has a matching xml file`() {
        assertTrue("no widget receivers with meta-data found in manifest", manifestReceivers.isNotEmpty())
        manifestReceivers.values.forEach { key ->
            assertTrue("missing res/xml/$key.xml", key in infoXmls)
        }
    }

    @Test
    fun `every provider uses its localized widget description resource`() {
        val expected = mapOf(
            "today_widget_info" to "widget_today_description",
            "today_small_widget_info" to "widget_today_small_description",
            "twoday_widget_info" to "widget_twoday_description",
        )
        expected.forEach { (xmlName, stringName) ->
            val description = infoXmls.getValue(xmlName).getAttribute("android:description")
            assertEquals("@string/$stringName", description)
        }
    }

    @Test
    fun `all shipped locales define every widget label and description string`() {
        val required = listOf(
            "widget_today_label",
            "widget_today_small_label",
            "widget_twoday_label",
            "widget_today_description",
            "widget_today_small_description",
            "widget_twoday_description",
        )
        val resRoot = resXmlDir.parentFile
            ?: error("res/xml must have a parent resource directory")
        val localeDirs = resRoot.listFiles { file ->
            file.isDirectory && (file.name == "values" || file.name.startsWith("values-"))
        } ?: emptyArray()
        localeDirs.forEach { dir ->
            val strings = File(dir, "strings.xml")
            if (!strings.isFile) return@forEach
            val source = strings.readText()
            required.forEach { key ->
                assertTrue("${dir.name}/strings.xml must define $key", Regex("name=\\\"$key\\\"").containsMatchIn(source))
            }
        }
    }

    @Test
    fun `no widget receiver declares vendor widget metadata`() {
        val banned = listOf(
            "vivo_widget", "vivoWidgetVersion", "vivo.widget.description",
            "miuiWidget", "miuiWidgetRefresh", "miuiWidgetRefreshMinInterval"
        )
        val receivers = manifest.getElementsByTagName("receiver")
        for (i in 0 until receivers.length) {
            val receiver = receivers.item(i) as Element
            val name = receiver.getAttribute("android:name")
            val metas = receiver.getElementsByTagName("meta-data")
            for (j in 0 until metas.length) {
                val metaName = (metas.item(j) as Element).getAttribute("android:name")
                assertTrue(
                    "$name must NOT declare vendor widget metadata \"$metaName\"（会隐藏整个应用的组件）",
                    metaName !in banned
                )
            }
            val actions = receiver.getElementsByTagName("action")
            for (j in 0 until actions.length) {
                val actionName = (actions.item(j) as Element).getAttribute("android:name")
                assertTrue(
                    "$name must NOT declare vendor widget action \"$actionName\"",
                    !actionName.startsWith("miui.appwidget.")
                )
            }
        }
    }

    @Test
    fun `application declares no vendor widget metadata`() {
        val application = manifest.getElementsByTagName("application").item(0) as Element
        val metas = application.getElementsByTagName("meta-data")
        for (i in 0 until metas.length) {
            val name = (metas.item(i) as Element).getAttribute("android:name")
            assertTrue("application must NOT declare \"$name\"", name != "miuiWidgetVersion" && !name.startsWith("miuiWidget"))
        }
    }

    @Test
    fun `bitmap initial layout remains a plain image for ColorOS drag and drop`() {
        val file = sequenceOf(
            File("app/src/main/res/layout/widget_bitmap_container.xml"),
            File("src/main/res/layout/widget_bitmap_container.xml")
        ).first { it.isFile }
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        assertEquals("ImageView", root.tagName)
        assertEquals("@+id/widget_bitmap", root.getAttribute("android:id"))
        assertEquals("@android:color/transparent", root.getAttribute("android:background"))
        assertEquals("match_parent", root.getAttribute("android:layout_width"))
        assertEquals("match_parent", root.getAttribute("android:layout_height"))
    }

    @Test
    fun `week grid collection leaves trailing blank space to the card within a bounded viewport`() {
        val layout = File(resXmlDir.parentFile, "layout/widget_weekgrid_card.xml")
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(layout).documentElement
        val lists = root.getElementsByTagName("ListView")
        val rows = (0 until lists.length).map { lists.item(it) as Element }
            .single { it.getAttribute("android:id") == "@+id/wg_rows" }
        val viewport = rows.parentNode as Element
        val card = viewport.parentNode as Element

        assertEquals("match_parent", rows.getAttribute("android:layout_width"))
        assertEquals("wrap_content", rows.getAttribute("android:layout_height"))
        assertEquals("0dp", viewport.getAttribute("android:layout_height"))
        assertEquals("1", viewport.getAttribute("android:layout_weight"))
        assertEquals("@+id/wg_card", card.getAttribute("android:id"))
        assertEquals("match_parent", card.getAttribute("android:layout_height"))
    }

    @Test
    fun `every registered widget has both static preview fallbacks`() {
        val layouts = mapOf(
            "today_widget_info" to "widget_preview_today",
            "today_small_widget_info" to "widget_preview_today_small",
            "twoday_widget_info" to "widget_preview_twoday",
        )
        assertEquals(manifestReceivers.values.toSet(), layouts.keys)
        layouts.forEach { (name, layout) ->
            val root = infoXmls.getValue(name)
            assertEquals("$name needs a data-free Android 12+ preview", "@layout/$layout",
                root.getAttribute("android:previewLayout"))
            assertTrue("$name needs the older-launcher image fallback",
                root.getAttribute("android:previewImage").startsWith("@drawable/"))
            assertTrue(File(resXmlDir.parentFile, "layout/$layout.xml").isFile)
        }
    }

    @Test
    fun `no info xml declares android configure - add-to-home must be transparent`() {
        infoXmls.forEach { (name, root) ->
            assertEquals(
                "$name must NOT declare android:configure " +
                    "(it pops a white configure activity on add; the in-app " +
                    "WidgetEditScreen handles reconfigure instead)",
                "",
                root.getAttribute("android:configure")
            )
        }
    }

    @Test
    fun `every info xml declares widgetFeatures reconfigurable`() {
        infoXmls.forEach { (name, root) ->
            val features = root.getAttribute("android:widgetFeatures")
            assertTrue(
                "$name must declare android:widgetFeatures containing reconfigurable, got \"$features\"",
                features.split('|', ',', ' ').contains("reconfigurable")
            )
        }
    }

    @Test
    fun `every info xml declares home_screen and never keyguard`() {
        infoXmls.forEach { (name, root) ->
            val category = root.getAttribute("android:widgetCategory")
            val parts = category.split('|', ',', ' ').filter { it.isNotBlank() }
            assertTrue(
                "$name must declare android:widgetCategory containing home_screen, got \"$category\"",
                parts.contains("home_screen")
            )
            assertTrue(
                "$name must NOT declare keyguard in android:widgetCategory（会让 vivo 不列出桌面组件），got \"$category\"",
                !parts.contains("keyguard")
            )
        }
    }

    @Test
    fun `registered info xml count matches ALL_WIDGET_VARIANTS`() {
        assertEquals(ALL_WIDGET_VARIANTS.size, manifestReceivers.size)
        val registered = manifestReceivers.values.toSet()
        assertEquals(
            "注册的 info xml 必须与变体一一对应",
            ALL_WIDGET_VARIANTS.map { it.receiverClass.simpleName }.size,
            registered.size
        )
        assertEquals(registered, infoXmls.keys)
    }


    private val keyByReceiver: Map<String, String> by lazy {
        manifestReceivers.mapKeys { it.key.substringAfterLast('.') }
    }

    private val tierByReceiver = mapOf(
        "TodayWidgetReceiver" to Triple("110dp", "110dp", "2x2"),
        "TodaySmallWidgetReceiver" to Triple("110dp", "40dp", "2x1"),
        "TwoDayWidgetReceiver" to Triple("300dp", "110dp", "4x2"),
    )

    @Test
    fun `every registered receiver has a tier entry and vice versa`() {
        assertEquals(tierByReceiver.keys, keyByReceiver.keys)
    }

    @Test
    fun `placement sizes match registered widget tiers`() {
        tierByReceiver.forEach { (receiver, tier) ->
            val (minW, minH, cell) = tier
            val (cellW, cellH) = cell.split('x')
            val root = infoXmls.getValue(keyByReceiver.getValue(receiver))
            assertEquals("$receiver minWidth", minW, root.getAttribute("android:minWidth"))
            assertEquals("$receiver minHeight", minH, root.getAttribute("android:minHeight"))
            assertEquals("$receiver targetCellWidth", cellW, root.getAttribute("android:targetCellWidth"))
            assertEquals("$receiver targetCellHeight", cellH, root.getAttribute("android:targetCellHeight"))
        }
    }

    @Test
    fun `every registered variant unlocks resize both ends with minResize 40x40`() {
        manifestReceivers.values.forEach { key ->
            val root = infoXmls.getValue(key)
            assertEquals("$key minResizeWidth", "40dp", root.getAttribute("android:minResizeWidth"))
            assertEquals("$key minResizeHeight", "40dp", root.getAttribute("android:minResizeHeight"))
            assertEquals("$key resizeMode", "horizontal|vertical", root.getAttribute("android:resizeMode"))
        }
    }

    @Test
    fun `launcher previews exist for every provider in both languages`() {
        infoXmls.values.forEach { info ->
            val image = info.getAttribute("android:previewImage").removePrefix("@drawable/")
            for (dir in listOf("drawable-nodpi", "drawable-en-nodpi")) {
                val file = File(resXmlDir.parentFile, "$dir/$image.png")
                assertTrue("missing ${file.path}", file.isFile && file.length() > 0)
            }
        }
    }

    @Test
    fun `widget names match the launcher in both languages`() {
        val keys = listOf("today_small", "today", "twoday").map { "widget_${it}_label" }
        for (dir in listOf("values", "values-zh-rCN", "values-en")) {
            val file = File(resXmlDir.parentFile, "$dir/strings.xml")
            val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(file).getElementsByTagName("string")
            val labels = (0 until strings.length).map { strings.item(it) as Element }
                .associate { it.getAttribute("name") to it.textContent }
            val expected = if (dir == "values-en") listOf("Next Class", "Today", "Today & Tomorrow")
                else listOf("最近一课", "今日", "今明")
            assertEquals(dir, expected, keys.map { labels.getValue(it) })
        }
    }

    @Test
    fun `localized launcher images have transparent corners and distinct content`() {
        for (name in listOf("widget_preview_today_small", "widget_preview_today", "widget_preview_twoday")) {
            val images = listOf("drawable-nodpi", "drawable-en-nodpi").map { dir ->
                val file = File(resXmlDir.parentFile, "$dir/$name.png")
                val image = javax.imageio.ImageIO.read(file)
                val w = image.width
                val h = image.height
                for (x in listOf(0, w - 1)) for (y in listOf(0, h - 1)) {
                    assertEquals(file.path, 0, image.getRGB(x, y) ushr 24)
                }
                assertTrue(file.path, image.getRGB(w / 2, h / 2) ushr 24 > 0)
                image.getRGB(0, 0, w, h, null, 0, w)
            }
            assertTrue("$name needs localized artwork", !images.first().contentEquals(images.last()))
        }
    }
}
