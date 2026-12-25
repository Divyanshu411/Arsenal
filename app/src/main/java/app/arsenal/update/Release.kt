package app.arsenal.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class Release(val code: Int, val apkUrl: String) {
    /** The version name the release workflow gives this code. */
    val version get() = "2.${code - 100}"
}

/** Reads GitHub's "latest release" answer; tags are "v<versionCode>". */
fun newerRelease(json: String, installed: Int): Release? {
    val release = Json.parseToJsonElement(json).jsonObject
    val code = release["tag_name"]?.jsonPrimitive?.content?.removePrefix("v")?.toIntOrNull() ?: return null
    if (code <= installed) return null
    val apk = release["assets"]?.jsonArray.orEmpty()
        .map { it.jsonObject }
        .firstOrNull { it["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true }
        ?.get("browser_download_url")?.jsonPrimitive?.content ?: return null
    return Release(code, apk)
}
