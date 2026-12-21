package com.imsx3d.classy.ui.classy.glass

import org.junit.Assert.*
import org.junit.Test

class ClassyMaterialChoiceTest {
    @Test fun automaticUsesBackgroundAndNeverRequestsLiquidAcrossCapabilityFallbacks() {
        assertEquals(ClassyMaterial.Solid,ClassyMaterialChoice.Auto.requested(false))
        assertEquals(ClassyMaterial.Frosted,ClassyMaterialChoice.Auto.requested(true))
        for(background in listOf(false,true)) for(sdk in 26..37) for(power in listOf(false,true)) {
            assertNotEquals(ClassyMaterial.Liquid,ClassyMaterialPolicy.resolve(
                ClassyMaterialChoice.Auto.requested(background),sdk,true,power))
        }
    }
    @Test fun automaticPinsWhiteFogWithoutOverwritingManualFinish() {
        for(finish in FrostedFinish.entries) assertEquals(FrostedFinish.WhiteFog,ClassyMaterialChoice.Auto.finish(finish))
        for(choice in ClassyMaterialChoice.entries.filter { it!=ClassyMaterialChoice.Auto }) {
            for(background in listOf(false,true)) assertEquals(choice.manual,choice.requested(background))
            assertEquals(FrostedFinish.Enhanced,choice.finish(FrostedFinish.Enhanced))
        }
        assertEquals(ClassyMaterialChoice.Auto,ClassyMaterialChoice.fromKey(null))
        assertEquals(ClassyMaterialChoice.Auto,ClassyMaterialChoice.fromKey("unknown"))
    }

    @Test fun publicLiquidDefaultIsHalf() {
        assertEquals(.5f, ClassyMaterialChoice.DEFAULT_LIQUID_CLARITY, 0f)
    }
}
