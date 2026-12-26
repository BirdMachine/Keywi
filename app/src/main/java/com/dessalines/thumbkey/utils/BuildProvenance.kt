package com.dessalines.thumbkey.utils

import com.dessalines.thumbkey.BuildConfig

/**
 * Build provenance comes from generated BuildConfig, never the install date or
 * the device clock. The commit identifies the checked-out source revision.
 */
fun buildInfoCaption(
    versionCode: Int,
    utcBuildDate: String = BuildConfig.KEYWI_BUILD_DATE,
    sourceCommit: String = BuildConfig.KEYWI_SOURCE_COMMIT,
): String {
    val date = if (utcBuildDate.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) "$utcBuildDate UTC" else "build date unavailable"
    val commit = if (sourceCommit.matches(Regex("[0-9a-f]{40}"))) "commit ${sourceCommit.take(8)}" else "commit unavailable"
    return "Build $versionCode · $date · $commit"
}
