package com.imsx3d.classy.ui.component

internal class WeekPagerCommitGate {
    private var userScroll = false
    fun observe(page: Int, moving: Boolean, fromState: Boolean): Int? {
        if (fromState) { userScroll = false; return null }
        if (moving) { userScroll = true; return null }
        if (!userScroll) return null
        userScroll = false
        return page
    }
}
