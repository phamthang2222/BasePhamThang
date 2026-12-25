package com.phamthang.base.ads

/** Declares whether an Activity allows AppOpen Resume ads when returning from background. */
interface AppOpenResumePolicy {
    val allowAppOpenResume: Boolean get() = true
}
