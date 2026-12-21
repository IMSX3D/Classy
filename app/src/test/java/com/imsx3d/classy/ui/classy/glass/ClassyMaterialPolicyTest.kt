package com.imsx3d.classy.ui.classy.glass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassyMaterialPolicyTest {
    @Test fun allHistoricalKeysAndNullMigrateWithoutChangingCurrentChoices() {
        val expected = mapOf("solid" to "solid", "frosted" to "frosted", "liquid" to "liquid",
            "clear" to "liquid", "tinted" to "frosted", null to null)
        for ((old, key) in expected) {
            val first = ClassyMaterialPolicy.migrate(old, null)
            assertEquals(key, first.key)
            assertEquals(if (old == "clear") 1f else null, first.clarityOverride)
            assertNull(ClassyMaterialPolicy.migrate(first.key, null).clarityOverride)
        }
        assertEquals(ClassyMaterialPolicy.Migration("liquid", 1f), ClassyMaterialPolicy.migrate("clear", false))
        assertEquals(ClassyMaterialPolicy.Migration("frosted"), ClassyMaterialPolicy.migrate("tinted", true))
    }

    @Test fun onlyLiquidRefractsAndOnlyGlassSamples() {
        assertEquals(listOf(ClassyMaterial.Liquid), ClassyMaterial.entries.filter { it.refracts })
        assertEquals(listOf(ClassyMaterial.Frosted, ClassyMaterial.Liquid), ClassyMaterial.entries.filter { it.samples })
        assertNull(ClassyMaterial.fromKey("clear")); assertNull(ClassyMaterial.fromKey("tinted"))
    }

    private val refractive = listOf(ClassyMaterial.Liquid)

    @Test fun refractiveTiersKeepThemselvesOnAndroid13() {
        refractive.forEach { m ->
            for (sdk in 33..37) assertEquals(m, ClassyMaterialPolicy.resolve(m, sdk, true, false))
        }
    }

    @Test fun refractiveTiersFallBackToFrostedOnAndroid12() {
        refractive.forEach { m ->
            for (sdk in 31..32) assertEquals(ClassyMaterial.Frosted, ClassyMaterialPolicy.resolve(m, sdk, true, false))
        }
    }

    @Test fun everythingIsSolidBelowAndroid12() {
        ClassyMaterial.entries.forEach { m ->
            for (sdk in 26..30) assertEquals(ClassyMaterial.Solid, ClassyMaterialPolicy.resolve(m, sdk, true, false))
        }
    }

    @Test fun frostedNeedsOnlyAndroid12() {
        for (sdk in 31..37) assertEquals(ClassyMaterial.Frosted, ClassyMaterialPolicy.resolve(ClassyMaterial.Frosted, sdk, true, false))
    }

    @Test fun powerSaveAndSoftwareRenderingAlwaysSolid() {
        ClassyMaterial.entries.forEach { m ->
            assertEquals(ClassyMaterial.Solid, ClassyMaterialPolicy.resolve(m, 36, true, true))
            assertEquals(ClassyMaterial.Solid, ClassyMaterialPolicy.resolve(m, 36, false, false))
        }
    }

    @Test fun solidStaysSolid() {
        for (sdk in 26..37) assertEquals(ClassyMaterial.Solid, ClassyMaterialPolicy.resolve(ClassyMaterial.Solid, sdk, true, false))
    }

    @Test fun defaultStaysSolidUntilAllFrameMetricsGatesPass() {
        for (sdk in 26..37) assertEquals(ClassyMaterial.Solid, ClassyMaterialPolicy.defaultFor(sdk))
        ClassyMaterial.entries.forEach {
            assertEquals(it.key, ClassyMaterialPolicy.migrate(it.key, null).key)
        }
    }

    @Test fun migrationCoversAllFourCombinations() {
        assertEquals("liquid", ClassyMaterialPolicy.migrate(null, true).key)
        assertEquals("solid",ClassyMaterialPolicy.migrate(null, false).key)
        assertNull(ClassyMaterialPolicy.migrate(null, null).key)
        assertEquals("frosted", ClassyMaterialPolicy.migrate("frosted", true).key)
        assertEquals("solid", ClassyMaterialPolicy.migrate("solid", false).key)
        assertNull(ClassyMaterialPolicy.migrate("bogus", null).key)
    }

    @Test fun keysAreStable() {
        assertEquals(listOf("solid", "frosted", "liquid"), ClassyMaterial.entries.map { it.key })
        ClassyMaterial.entries.forEach { assertEquals(it, ClassyMaterial.fromKey(it.key)) }
    }

    @Test fun solidTokensNeverSampleOrRefract() {
        GlassThickness.entries.forEach { t ->
            listOf(false, true).forEach { dark ->
                val s = ClassyGlassTokens.spec(ClassyMaterial.Solid, t, dark)
                assertEquals(1f, s.tintAlpha, 0f)
                assertEquals(0f, s.refractionHeight.value, 0f)
                assertEquals(0f, s.blur.value, 0f)
            }
        }
    }

    @Test fun clarityEndpointsAndOtherTiers() {
        GlassThickness.entries.forEach { t ->
            listOf(false, true).forEach { dark ->
                assertEquals(ClassyGlassTokens.spec(ClassyMaterial.Liquid, t, dark), ClassyGlassTokens.spec(ClassyMaterial.Liquid, t, dark, 0f))
                val clear = ClassyGlassTokens.spec(ClassyMaterial.Liquid, t, dark, 1f)
                val dense = ClassyGlassTokens.spec(ClassyMaterial.Liquid, t, dark, 0f)
                assertEquals(0f, clear.innerShadowAlpha, 0f)
                assert(clear.tintAlpha < dense.tintAlpha)
                assertEquals(clear, ClassyGlassTokens.spec(ClassyMaterial.Liquid, t, dark, 5f))
                listOf(ClassyMaterial.Solid, ClassyMaterial.Frosted).forEach { m ->
                    assertEquals(ClassyGlassTokens.spec(m, t, dark), ClassyGlassTokens.spec(m, t, dark, 1f))
                }
            }
        }
    }

    @Test fun publicLiquidClarityMapsContinuouslyToSharedTint() {
        val dense = ClassyGlassTokens.spec(ClassyMaterial.Liquid, GlassThickness.Medium, false, 0f)
        val midpoint = ClassyGlassTokens.spec(ClassyMaterial.Liquid, GlassThickness.Medium, false, .5f)
        val clear = ClassyGlassTokens.spec(ClassyMaterial.Liquid, GlassThickness.Medium, false, 1f)
        assertTrue(dense.tintAlpha > midpoint.tintAlpha)
        assertTrue(midpoint.tintAlpha > clear.tintAlpha)
        assertTrue(dense.refractionHeight >= midpoint.refractionHeight)
        assertTrue(midpoint.refractionHeight >= clear.refractionHeight)
    }

    @Test fun clarityIsMonotonic() {
        var prev = Float.MAX_VALUE
        for (i in 0..10) {
            val tint = ClassyGlassTokens.spec(ClassyMaterial.Liquid, GlassThickness.Medium, false, i / 10f).tintAlpha
            assert(tint <= prev)
            prev = tint
        }
    }

    @Test fun thickerGlassIsThicker() {
        listOf(ClassyMaterial.Liquid, ClassyMaterial.Frosted).forEach { m ->
            val small = ClassyGlassTokens.spec(m, GlassThickness.Small, false)
            val medium = ClassyGlassTokens.spec(m, GlassThickness.Medium, false)
            val large = ClassyGlassTokens.spec(m, GlassThickness.Large, false)
            assert(small.shadowRadius < medium.shadowRadius && medium.shadowRadius < large.shadowRadius)
            assert(small.blur <= medium.blur && medium.blur <= large.blur)
        }
    }
}
