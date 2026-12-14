package io.github.brennergpcosta.stremiocontroller.tv

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    private val base = "https://github.com/brennergpcosta/Stremio-Controller/releases/download"

    private fun json(tag: String, vararg assets: Pair<String, String>) = JSONObject()
        .put("tag_name", tag)
        .put("assets", JSONArray(assets.map { (n, u) -> JSONObject().put("name", n).put("browser_download_url", u) }))

    @Test fun comparaVersoes() {
        assertTrue(Updater.newer("1.10.0", "1.9.9"))
        assertTrue(Updater.newer("2.0.0", "1.9.9"))
        assertTrue(Updater.newer("1.7.0", "1.6.0-dev"))
        assertFalse(Updater.newer("1.6.0", "1.6.0-dev"))
        assertFalse(Updater.newer("1.6.0", "1.6.0"))
        assertFalse(Updater.newer("1.5.9", "1.6.0"))
        assertFalse(Updater.newer("1.6.0", "0.0.0-dev"))
        assertFalse(Updater.newer("x", "1.6.0"))
        assertFalse(Updater.newer("", "1.6.0"))
    }

    @Test fun achaApkEHash() {
        val r = Updater.release(json("v1.7.0",
            "StremioController.exe" to "$base/v1.7.0/StremioController.exe",
            "StremioControllerTV.apk" to "$base/v1.7.0/StremioControllerTV.apk",
            "StremioControllerTV.apk.sha256" to "$base/v1.7.0/StremioControllerTV.apk.sha256"), "1.6.0")!!
        assertEquals("1.7.0", r.version)
        assertEquals("$base/v1.7.0/StremioControllerTV.apk", r.apk)
        assertEquals("$base/v1.7.0/StremioControllerTV.apk.sha256", r.sha)
    }

    @Test fun semApkOuDeOutroLugarNaoServe() {
        assertNull(Updater.release(json("v1.7.0", "StremioControllerTV.apk" to "$base/v1.7.0/StremioControllerTV.apk"), "1.6.0"))
        assertNull(Updater.release(json("v1.7.0",
            "StremioControllerTV.apk" to "https://outro.example/StremioControllerTV.apk",
            "StremioControllerTV.apk.sha256" to "$base/v1.7.0/StremioControllerTV.apk.sha256"), "1.6.0"))
    }
}
