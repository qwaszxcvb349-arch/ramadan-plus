package com.ramadanplus.core.model

/** Build facts shown on the account screen so the build on the phone is identifiable. */
data class AppInfo(
    val versionName: String,
    val versionCode: Int,
    val buildType: String,
)
