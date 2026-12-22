package com.blik.mmenu.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.content.FileProvider
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.LinkedBlockingQueue

class PyIoHandler(
    private val onPrint: (String) -> Unit,
    private val onReadLine: (String) -> String?
) {
    fun write(s: String) = onPrint(s)
    fun read(prompt: String): String? = onReadLine(prompt)
}

object PythonRunner {
    fun runBuiltIn(
        context: Context,
        code: String,
        inputQueue: LinkedBlockingQueue<String>,
        onWaitingInput: (Boolean) -> Unit,
        onOutput: (String) -> Unit
    ) {
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(context.applicationContext))
        }
        val py = Python.getInstance()
        val workDir = File(context.filesDir, "py_work").apply { mkdirs() }.absolutePath
        val mod = py.getModule("bl_runner")

        val handler = PyIoHandler(
            onPrint = { txt -> onOutput(txt) },
            onReadLine = {
                onWaitingInput(true)
                val line = try {
                    inputQueue.take()
                } catch (_: InterruptedException) {
                    null
                } finally {
                    onWaitingInput(false)
                }
                if (line == "__CANCEL__") null else line
            }
        )
        mod.callAttr("execute_with_handler", code, workDir, handler)
    }

    fun runTermuxHttp(
        code: String,
        onOutput: (String) -> Unit
    ) {
        try {
            val conn = (URL("http://127.0.0.1:8765/run").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 30000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val payload = JSONObject().put("code", code).toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val status = conn.responseCode
            val body = (if (status in 200..399) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            conn.disconnect()
            val outText = runCatching { JSONObject(body).optString("out", body) }.getOrDefault(body)
            onOutput(outText.ifBlank { "[Выполнено без вывода]\n" })
        } catch (e: Throwable) {
            onOutput(
                "❌ Локальный сервер Python в Termux (127.0.0.1:8765) не запущен.\n\n" +
                    "Запустите его в Termux кнопкой «📋 Команда для Termux» сверху " +
                    "или переключите блок на режим «Встроенный Python» / «Termux (терминал)».\n\n" +
                    "Детали: ${e.message}\n"
            )
        }
    }

    fun openInTermuxTerminal(context: Context, title: String, code: String): Result<String> {
        return runCatching {
            val safe = title.lowercase().replace(Regex("[^a-zа-я0-9_-]+"), "_").ifBlank { "script" }
            val dlDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "blLauncher_py")
            val targetDir = if (dlDir.exists() || dlDir.mkdirs()) dlDir else File(context.filesDir, "py_scripts").apply { mkdirs() }
            val scriptFile = File(targetDir, "$safe.py")
            scriptFile.writeText(code, Charsets.UTF_8)

            val intent = Intent("com.termux.RUN_COMMAND").apply {
                setClassName("com.termux", "com.termux.app.RunCommandService")
                putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/python3")
                putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf(scriptFile.absolutePath))
                putExtra("com.termux.RUN_COMMAND_WORKDIR", targetDir.absolutePath)
                putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            scriptFile.absolutePath
        }
    }

    fun openInPydroid3(context: Context, title: String, code: String): Result<String> {
        return runCatching {
            val safe = title.lowercase().replace(Regex("[^a-zа-я0-9_-]+"), "_").ifBlank { "script" }
            val dir = File(context.cacheDir, "py_scripts").apply { mkdirs() }
            val file = File(dir, "$safe.py")
            file.writeText(code, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/x-python")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("ru.iiec.pydroid3")
            }
            try {
                context.startActivity(intent)
            } catch (_: Throwable) {
                val fallback = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "text/plain")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(fallback, "Открыть .py в Pydroid 3").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            file.name
        }
    }
}
