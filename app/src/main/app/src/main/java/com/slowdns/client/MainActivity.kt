package com.slowdns.client

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.PrintWriter
import java.io.StringWriter

class MainActivity : Activity() {

    private val pickJsonRequestCode = 1001
    private val createJsonRequestCode = 1002

    private lateinit var etServer: EditText
    private lateinit var etDns: EditText
    private lateinit var etPubKey: EditText
    private lateinit var etPort: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvErrorLog: TextView
    private lateinit var scrollView: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashHandler()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etServer = findViewById(R.id.etServer)
        etDns = findViewById(R.id.etDns)
        etPubKey = findViewById(R.id.etPubKey)
        etPort = findViewById(R.id.etPort)
        tvStatus = findViewById(R.id.tvStatus)
        tvErrorLog = findViewById(R.id.tvErrorLog)
        scrollView = findViewById(R.id.scrollView)

        val btnLoadJson = findViewById<Button>(R.id.btnLoadJson)
        val btnSaveJson = findViewById<Button>(R.id.btnSaveJson)
        val btnTestConfig = findViewById<Button>(R.id.btnTestConfig)

        btnLoadJson.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
            }
            startActivityForResult(intent, pickJsonRequestCode)
        }

        btnSaveJson.setOnClickListener {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "slowdns_config.json")
            }
            startActivityForResult(intent, createJsonRequestCode)
        }

        btnTestConfig.setOnClickListener {
            val portText = etPort.text.toString().trim()
            val portNum = portText.toIntOrNull()
            if (portNum == null || portNum !in 1..65535) {
                tvStatus.text = "Estado: Puerto inválido (usa un número entre 1 y 65535)"
                return@setOnClickListener
            }
            val jsonPreview = buildConfigJson().toString(2)
            tvStatus.text = "Estado: Configuración válida (Puerto $portNum)\n$jsonPreview"
        }
    }

    private fun buildConfigJson(): JSONObject {
        return JSONObject().apply {
            put("server", etServer.text.toString().trim())
            put("dns", etDns.text.toString().trim())
            put("pubkey", etPubKey.text.toString().trim())
            put("port", etPort.text.toString().trim().toIntOrNull() ?: 53)
        }
    }

    private fun applyConfigJson(jsonText: String) {
        val obj = JSONObject(jsonText)
        etServer.setText(obj.optString("server", ""))
        etDns.setText(obj.optString("dns", ""))
        etPubKey.setText(obj.optString("pubkey", ""))
        val portValue = if (obj.has("port")) obj.optInt("port", 53).toString() else "53"
        etPort.setText(portValue)
        tvStatus.text = "Estado: Archivo JSON cargado correctamente"
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return

        try {
            when (requestCode) {
                pickJsonRequestCode -> {
                    val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (!content.isNullOrBlank()) {
                        applyConfigJson(content)
                    }
                }
                createJsonRequestCode -> {
                    val jsonString = buildConfigJson().toString(2)
                    contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(jsonString) }
                    tvStatus.text = "Estado: Archivo JSON guardado"
                    Toast.makeText(this, "Guardado", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            showCrashText(e)
        }
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra("CRASH_STACKTRACE", stackTraceToString(throwable))
                }
                startActivity(intent)
                android.os.Process.killProcess(android.os.Process.myPid())
                System.exit(10)
            } catch (_: Exception) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val crashTrace = intent?.getStringExtra("CRASH_STACKTRACE")
        if (!crashTrace.isNullOrBlank()) {
            tvErrorLog.text = crashTrace
            scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    private fun showCrashText(throwable: Throwable) {
        tvErrorLog.text = stackTraceToString(throwable)
    }

    private fun stackTraceToString(throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return sw.toString()
    }
}
