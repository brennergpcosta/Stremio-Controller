package io.github.brennergpcosta.stremiocontroller.tv

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Atualização: ao abrir e a cada 3 horas, olha a última release no GitHub. Se for mais nova, baixa o APK e
 * confere o .sha256. O Android só instala com a confirmação da pessoa na TV, e só um APK assinado com a
 * mesma chave. O instalador do sistema mostra "Abrir" no fim, que religa o app nas TVs que bloqueiam o
 * início automático.
 */
@SuppressLint("StaticFieldLeak") // só o contexto do aplicativo
object Updater {
    class Release(val version: String, val apk: String, val sha: String)
    class Ready(val version: String, val file: File)

    private const val API = "https://api.github.com/repos/brennergpcosta/Stremio-Controller/releases/latest"
    private const val DOWNLOADS = "https://github.com/brennergpcosta/Stremio-Controller/releases/download/"
    private const val APK = "StremioControllerTV.apk"
    const val EVERY = 3 * 3600_000L
    private const val RETRY = 15 * 60_000L
    private const val MAX_APK = 100 shl 20

    private val thread = Executors.newSingleThreadExecutor { r -> Thread(r, "updater").apply { isDaemon = true } }
    private lateinit var app: Context
    private var onReady: () -> Unit = {}
    @Volatile private var checkedAt = 0L
    @Volatile private var failed = false

    /** Baixada e conferida: só falta a pessoa confirmar na TV. */
    @Volatile var ready: Ready? = null
        get() = field?.takeIf { it.file.exists() }
        private set

    fun start(context: Context, onReady: () -> Unit) {
        app = context
        this.onReady = onReady
    }

    /** Chamado de tempos em tempos e ao abrir a tela: só pergunta ao GitHub se já passou o intervalo. */
    fun check(every: Long = EVERY) {
        val now = System.currentTimeMillis()
        val wait = if (failed) minOf(every, RETRY) else every // falhou: sem internet, por exemplo
        if (checkedAt != 0L && now - checkedAt in 0 until wait) return
        checkedAt = now
        thread.execute {
            try {
                find()
                failed = false
            } catch (e: IOException) {
                failed = true
                Log.w("Updater", "atualização: ${e.message}")
            } catch (e: RuntimeException) {
                Log.w("Updater", "atualização: ${e.javaClass.simpleName}")
            }
        }
    }

    private fun find() {
        val dir = File(app.cacheDir, "update")
        val r = release(Http.json(API, null, 20_000), BuildConfig.VERSION_NAME)
        if (r == null) {
            dir.deleteRecursively() // já é a última: o APK baixado para chegar nela não serve mais
            return
        }
        if (ready?.version == r.version) return
        val want = Http.open(r.sha, null, 20_000) { c -> c.inputStream.use { String(it.readBytes()) } }.trim().lowercase()
        dir.deleteRecursively()
        dir.mkdirs()
        val file = File(dir, APK)
        if (download(r.apk, file) != want) {
            file.delete()
            throw IOException("o .sha256 não confere: ignorada")
        }
        ready = Ready(r.version, file)
        onReady()
    }

    /** Baixa para o arquivo e devolve o SHA-256 do que chegou. */
    private fun download(url: String, file: File): String = Http.open(url, null, 30_000) { c ->
        val sha = MessageDigest.getInstance("SHA-256")
        var size = 0L
        c.inputStream.use { input ->
            file.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    size += n
                    if (size > MAX_APK) throw IOException("grande demais")
                    sha.update(buf, 0, n)
                    out.write(buf, 0, n)
                }
            }
        }
        sha.digest().joinToString("") { "%02x".format(it) }
    }

    /** Abre o instalador do Android. Devolve false se não há o que instalar ou a TV não deixou abrir. */
    fun install(context: Context): Boolean {
        if (ready == null) return false
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("content://${context.packageName}.update/$APK"), ApkProvider.TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /** A release, se for mais nova que esta versão e tiver o APK e o .sha256 no nosso repositório. */
    fun release(json: JSONObject, current: String): Release? {
        val version = json.text("tag_name").removePrefix("v")
        if (!newer(version, current)) return null
        val urls = json.optJSONArray("assets").objects().associate { it.text("name") to it.text("browser_download_url") }
        val apk = urls[APK].orEmpty()
        val sha = urls["$APK.sha256"].orEmpty()
        // A release sai antes de o APK ficar pronto: sem os arquivos, fica para a próxima conferida
        if (!apk.startsWith(DOWNLOADS) || !sha.startsWith(DOWNLOADS)) return null
        return Release(version, apk, sha)
    }

    /** a > b. Uma versão de teste (1.2.3-dev) vale como a 1.2.3; a 0.0.0 é cópia local e não se atualiza. */
    fun newer(a: String, b: String): Boolean {
        fun parts(v: String) = v.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        val x = parts(a)
        val y = parts(b)
        if (x.size != 3 || y.size != 3 || y.all { it == 0 }) return false
        for (i in 0 until 3) if (x[i] != y[i]) return x[i] > y[i]
        return false
    }
}
