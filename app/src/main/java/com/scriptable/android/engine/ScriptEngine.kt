package com.scriptable.android.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

data class RunRequest(
    val scriptName: String,
    val code: String,
    val parameter: String,
    val family: String,
    val runsInApp: Boolean,
    val familyLocked: Boolean,
    val filesDir: String
)

data class RunResult(
    val ok: Boolean,
    val widget: JSONObject?,
    val refreshAfterDate: Long?,
    val logs: List<String>,
    val error: String?
)

/**
 * Runs scripts in an off-screen WebView (full modern JavaScript, async/await)
 * and receives the widget description as JSON through a JavaScript bridge.
 */
object ScriptEngine {
    private const val TAG = "ScriptableJS"
    private const val SCRIPT_TIMEOUT_MS = 20_000L

    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var webView: WebView? = null
    private var pageReady = false
    private var loadFailure: String? = null

    private class Job(val request: RunRequest, val callback: (RunResult) -> Unit) {
        val token: String = System.nanoTime().toString()
    }

    private val queue = ArrayDeque<Job>()
    private var active: Job? = null
    private var timeoutRunnable: Runnable? = null
    private val bridge = JsBridge()

    @Volatile
    private var activeRequest: RunRequest? = null

    fun run(context: Context, request: RunRequest, callback: (RunResult) -> Unit) {
        val app = context.applicationContext
        main.post {
            appContext = app
            queue.addLast(Job(request, callback))
            startNext()
        }
    }

    private fun startNext() {
        if (active != null) return
        val job = queue.removeFirstOrNull() ?: return
        active = job
        activeRequest = job.request
        val context = appContext ?: run {
            complete(errorResult("Контекст приложения недоступен"))
            return
        }

        if (loadFailure != null) {
            complete(errorResult(loadFailure ?: "Движок JavaScript недоступен"))
            return
        }

        if (webView == null) {
            createWebView(context)
        }
        if (!pageReady) return

        execute(job)
    }

    private fun createWebView(context: Context) {
        try {
            @Suppress("SetJavaScriptEnabled")
            val wv = WebView(context)
            wv.settings.javaScriptEnabled = true
            wv.settings.domStorageEnabled = true
            wv.settings.allowFileAccess = true
            wv.settings.allowContentAccess = true
            wv.settings.allowFileAccessFromFileURLs = false
            wv.settings.allowUniversalAccessFromFileURLs = false
            wv.settings.cacheMode = WebSettings.LOAD_DEFAULT
            wv.settings.javaScriptCanOpenWindowsAutomatically = false
            wv.isVerticalScrollBarEnabled = false
            wv.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            wv.addJavascriptInterface(bridge, "Bridge")
            wv.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean = true
                override fun onPageFinished(view: WebView?, url: String?) {
                    main.post {
                        pageReady = true
                        val job = active
                        if (job != null) execute(job)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        main.post {
                            loadFailure = "Не удалось загрузить движок JavaScript"
                            active?.let { complete(errorResult(loadFailure!!)) }
                        }
                    }
                }
            }
            wv.loadUrl("file:///android_asset/engine.html")
            webView = wv
        } catch (t: Throwable) {
            loadFailure = t.message ?: "WebView недоступен на этом устройстве"
            active?.let { complete(errorResult(loadFailure!!)) }
        }
    }

    private fun execute(job: Job) {
        val wv = webView
        if (wv == null) {
            complete(errorResult(loadFailure ?: "Движок JavaScript недоступен"))
            return
        }
        val contextJson = JSONObject()
            .put("scriptName", job.request.scriptName)
            .put("parameter", job.request.parameter)
            .put("family", job.request.family)
            .put("runsInApp", job.request.runsInApp)
            .put("familyLocked", job.request.familyLocked)
            .put("filesDir", job.request.filesDir)
            .put("token", job.token)

        try {
            val js = "window.__run(" + JSONObject.quote(job.request.code) + "," +
                JSONObject.quote(contextJson.toString()) + ");"
            wv.evaluateJavascript(js, null)
            timeoutRunnable = Runnable {
                if (active === job) {
                    resetWebView()
                    complete(errorResult("Скрипт выполнялся слишком долго"))
                }
            }.also { main.postDelayed(it, SCRIPT_TIMEOUT_MS) }
        } catch (t: Throwable) {
            complete(errorResult("Ошибка выполнения: ${t.message}"))
        }
    }

    private fun complete(result: RunResult) {
        val job = active ?: return
        active = null
        activeRequest = null
        timeoutRunnable?.let { main.removeCallbacks(it) }
        timeoutRunnable = null
        try {
            job.callback(result)
        } catch (t: Throwable) {
            Log.e(TAG, "Callback failed", t)
        }
        startNext()
    }

    private fun resetWebView() {
        try {
            webView?.destroy()
        } catch (_: Throwable) {
        }
        webView = null
        pageReady = false
    }

    private fun errorResult(message: String) = RunResult(
        ok = false,
        widget = null,
        refreshAfterDate = null,
        logs = emptyList(),
        error = message
    )

    private fun parseResult(raw: String): RunResult {
        return try {
            val json = JSONObject(raw)
            val logs = ArrayList<String>()
            json.optJSONArray("logs")?.let {
                for (i in 0 until it.length()) logs.add(it.optString(i))
            }
            if (!json.optBoolean("ok", false)) {
                RunResult(false, null, null, logs, json.optString("error", "Неизвестная ошибка"))
            } else {
                val refresh = if (json.isNull("refreshAfterDate")) null else json.optLong("refreshAfterDate")
                RunResult(true, json.optJSONObject("widget"), refresh, logs, null)
            }
        } catch (t: Throwable) {
            RunResult(false, null, null, emptyList(), "Некорректный ответ движка: ${t.message}")
        }
    }

    private fun filesDir(): File =
        File(activeRequest?.filesDir ?: appContext?.filesDir?.path ?: "/")

    private fun safeFile(path: String): File {
        val base = (appContext?.filesDir ?: return File(path)).canonicalFile
        val target = File(path).canonicalFile
        if (target != base && !target.path.startsWith(base.path + File.separator)) {
            throw SecurityException("Доступ разрешён только к файлам приложения")
        }
        return target
    }

    private class JsBridge {

        @JavascriptInterface
        fun finish(token: String, raw: String) {
            val expected = ScriptEngine.active?.token
            if (expected == null || expected != token) return
            val parsed = ScriptEngine.parseResult(raw)
            ScriptEngine.main.post {
                if (ScriptEngine.active?.token == token) ScriptEngine.complete(parsed)
            }
        }

        @JavascriptInterface
        fun http(payload: String): String = HttpBridge.exec(payload, false)

        @JavascriptInterface
        fun httpBase64(payload: String): String = HttpBridge.exec(payload, true)

        @JavascriptInterface
        fun readString(path: String): String = ScriptEngine.safeFile(path).readText()

        @JavascriptInterface
        fun writeString(path: String, content: String) {
            val file = ScriptEngine.safeFile(path)
            file.parentFile?.mkdirs()
            file.writeText(content)
        }

        @JavascriptInterface
        fun fileExists(path: String): Boolean = ScriptEngine.safeFile(path).exists()

        @JavascriptInterface
        fun delete(path: String) {
            val file = ScriptEngine.safeFile(path)
            if (file.isDirectory) file.deleteRecursively() else file.delete()
        }

        @JavascriptInterface
        fun mkdir(path: String) {
            ScriptEngine.safeFile(path).mkdirs()
        }

        @JavascriptInterface
        fun list(path: String): String {
            val names = ScriptEngine.safeFile(path).list()?.sorted() ?: emptyList()
            val array = JSONArray()
            names.forEach { array.put(it) }
            return array.toString()
        }

        @JavascriptInterface
        fun isFile(path: String): Boolean = ScriptEngine.safeFile(path).isFile

        @JavascriptInterface
        fun isDirectory(path: String): Boolean = ScriptEngine.safeFile(path).isDirectory

        @JavascriptInterface
        fun readBase64(path: String): String {
            val bytes = ScriptEngine.safeFile(path).readBytes()
            return Base64.encodeToString(bytes, Base64.NO_WRAP)
        }

        @JavascriptInterface
        fun device(): String {
            val context = ScriptEngine.appContext ?: return "{}"
            val configuration = context.resources.configuration
            return try {
                JSONObject()
                    .put("model", Build.MODEL)
                    .put("sdk", Build.VERSION.SDK_INT.toString())
                    .put("dark", (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                        Configuration.UI_MODE_NIGHT_YES)
                    .put("width", configuration.screenWidthDp)
                    .put("height", configuration.screenHeightDp)
                    .put("locale", java.util.Locale.getDefault().toString())
                    .toString()
            } catch (t: Throwable) {
                "{}"
            }
        }

        @JavascriptInterface
        fun notify(message: String) {
            ScriptEngine.main.post {
                try {
                    Toast.makeText(ScriptEngine.appContext, message, Toast.LENGTH_LONG).show()
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun openUrl(url: String) {
            ScriptEngine.main.post {
                try {
                    val uri = Uri.parse(url)
                    if (uri.scheme != "http" && uri.scheme != "https") return@post
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ScriptEngine.appContext?.startActivity(intent)
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun copyText(text: String) {
            ScriptEngine.main.post {
                try {
                    val manager = ScriptEngine.appContext
                        ?.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    manager.setPrimaryClip(ClipData.newPlainText("Scriptable", text))
                } catch (_: Throwable) {
                }
            }
        }

        @JavascriptInterface
        fun pasteText(): String = ""

        @JavascriptInterface
        fun log(message: String) {
            Log.d(TAG, message.take(4000))
        }
    }
}

private object HttpBridge {
    fun exec(payload: String, binary: Boolean): String {
        var connection: HttpURLConnection? = null
        return try {
            val json = JSONObject(payload)
            val url = URL(json.getString("url"))
            if (url.protocol != "http" && url.protocol != "https") {
                throw IllegalArgumentException("Разрешены только http и https")
            }
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                requestMethod = json.optString("method", "GET").ifEmpty { "GET" }
                setRequestProperty("User-Agent", "Scriptable/1.0 (Android)")
                setRequestProperty("Accept-Encoding", "identity")
            }
            val headers = json.optJSONObject("headers")
            if (headers != null) {
                for (key in headers.keys()) {
                    connection.setRequestProperty(key, headers.optString(key))
                }
            }
            val body = if (json.isNull("body")) null else json.optString("body", "")
            if (body != null && connection.requestMethod != "GET" && connection.requestMethod != "HEAD") {
                val bytes = body.toByteArray(Charsets.UTF_8)
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val status = connection.responseCode
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            val bytes = stream?.readBytes() ?: ByteArray(0)
            val result = JSONObject().put("status", status)
            if (status in 200..399) {
                result.put("ok", true)
                if (binary) {
                    result.put("base64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                } else {
                    result.put("body", decode(bytes, connection.contentType))
                }
                result.put("contentType", connection.contentType ?: "")
            } else {
                result.put("ok", false)
                result.put("error", "HTTP $status: " + decode(bytes, connection.contentType).take(300))
            }
            result.toString()
        } catch (t: Throwable) {
            JSONObject().put("ok", false).put("error", t.message ?: t.toString()).toString()
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    private fun decode(bytes: ByteArray, contentType: String?): String {
        val charsetName = Regex("charset=([^;]+)", RegexOption.IGNORE_CASE)
            .find(contentType ?: "")
            ?.groupValues?.get(1)?.trim()?.trim('"')
        return try {
            String(bytes, Charset.forName(charsetName ?: "UTF-8"))
        } catch (t: Throwable) {
            String(bytes, Charsets.UTF_8)
        }
    }
}
