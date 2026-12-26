package com.dessalines.thumbkey.updates

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal enum class ReleaseSource { GITHUB, PLAY }

internal sealed interface ReleaseStatus {
    data object Unknown : ReleaseStatus
    data object Current : ReleaseStatus
    data class Available(val versionCode: Int) : ReleaseStatus
}

/** Only the main publishing workflow's public, stable APK releases are eligible. */
internal fun githubReleaseStatus(payload: String, installedCode: Int): ReleaseStatus =
    runCatching {
        val release = Json.parseToJsonElement(payload).jsonObject
        if (release.getValue("draft").jsonPrimitive.boolean || release.getValue("prerelease").jsonPrimitive.boolean) {
            return ReleaseStatus.Unknown
        }
        val run = Regex("""keywi-build-(\d+)""")
            .matchEntire(release.getValue("tag_name").jsonPrimitive.content)
            ?.groupValues?.get(1)?.toIntOrNull() ?: return ReleaseStatus.Unknown
        val code = Regex("""Android version code for this build:\s*`?(\d+)`?\.""")
            .find(release.getValue("body").jsonPrimitive.content)
            ?.groupValues?.get(1)?.toIntOrNull() ?: return ReleaseStatus.Unknown
        if (run <= 0 || run > Int.MAX_VALUE - 300010 || code != 300010 + run) return ReleaseStatus.Unknown
        if (release.getValue("assets").jsonArray.none { it.jsonObject["name"]?.jsonPrimitive?.content == "Keywi-latest.apk" }) {
            return ReleaseStatus.Unknown
        }
        if (code > installedCode) ReleaseStatus.Available(code) else ReleaseStatus.Current
    }.getOrDefault(ReleaseStatus.Unknown)

internal fun ReleaseStatus.visible(dismissedVersion: Int): Boolean =
    this is ReleaseStatus.Available && versionCode != dismissedVersion

internal fun ReleaseStatus.caption(dismissedVersion: Int): String = when (this) {
    ReleaseStatus.Unknown -> "Release status unavailable. Keywi will try again later."
    ReleaseStatus.Current -> "Latest release installed (or newer build)."
    is ReleaseStatus.Available -> if (visible(dismissedVersion)) {
        "New release! Tap again to update; hold to dismiss."
    } else {
        "Release dismissed. A newer release will light the LED again."
    }
}
