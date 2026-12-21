package com.imsx3d.classy.ui.screen.mine

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.imsx3d.classy.widget.notification.BeforeClassNotificationPolicy
import org.junit.Test

class ReminderExperimentalTagContractTest {

    @Test
    fun `live setting is hidden on all supported systems below Android 16`() {
        for (sdk in 26..35) assertFalse("sdk=$sdk", BeforeClassNotificationPolicy.showLiveCardSetting(sdk))
        for (sdk in 36..37) assertTrue("sdk=$sdk", BeforeClassNotificationPolicy.showLiveCardSetting(sdk))
    }
}
