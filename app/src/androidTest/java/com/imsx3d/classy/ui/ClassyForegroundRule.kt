package com.imsx3d.classy.ui

import android.content.ComponentName
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.MainActivity
import org.junit.rules.ExternalResource

class ClassyForegroundRule : ExternalResource() {
    private val textIdle=object : androidx.test.espresso.IdlingResource {
        private var callback: androidx.test.espresso.IdlingResource.ResourceCallback?=null
        override fun getName()="Classy background grid paragraphs"
        override fun isIdleNow()=com.imsx3d.classy.ui.component.GridPageTextWork.pending.get()==0
        override fun registerIdleTransitionCallback(value: androidx.test.espresso.IdlingResource.ResourceCallback) {
            callback=value
            com.imsx3d.classy.ui.component.GridPageTextWork.onIdle={callback?.onTransitionToIdle()}
        }
    }
    override fun before() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val component = ComponentName(instrumentation.targetContext, MainActivity::class.java).flattenToShortString()
        val result = instrumentation.uiAutomation.executeShellCommand("am start -W -n $component")
            .use { ParcelFileDescriptor.AutoCloseInputStream(it).bufferedReader().readText() }
        check(result.lineSequence().any { it.trim() == "Status: ok" }) {
            "Could not foreground the instrumentation target $component: $result"
        }
        androidx.test.espresso.IdlingRegistry.getInstance().register(textIdle)
    }
    override fun after() {
        androidx.test.espresso.IdlingRegistry.getInstance().unregister(textIdle)
        com.imsx3d.classy.ui.component.GridPageTextWork.onIdle=null
    }
}
