package com.imsx3d.classy.util

object AppIdentity {
    const val AUTHOR_NAME = "IMSX3D"
    const val AUTHOR_URL = "https://github.com/IMSX3D"

    const val REPO_URL = "https://github.com/IMSX3D/Classy"
    const val REPO_SLUG = "IMSX3D/Classy"

    const val FEEDBACK_QQ_GROUP = "1108507659"

    const val SLEEPY_URL = "https://github.com/lingion/sleepy"
    const val NEVOIT_URL = "https://github.com/Nevodev"
    const val KYANT_URL = "https://github.com/kyant0"

    val hasRepo: Boolean get() = REPO_URL.isNotBlank() && REPO_SLUG.isNotBlank()

    val hasReleaseUpdates: Boolean get() = hasRepo &&
        com.imsx3d.classy.BuildConfig.APPLICATION_ID == "com.imsx3d.classy.app" &&
        !com.imsx3d.classy.BuildConfig.DEBUG

    fun newIssueUrl(): String = "https://github.com/$REPO_SLUG/issues/new"
}
