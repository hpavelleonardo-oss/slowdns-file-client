package com.slowdns.client

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.Base64
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.io.StringWriter
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private val requestImportFile = 1001
    private val requestExportFile = 1002
    private var isConnected = false

    private lateinit var etAccountUrl: EditText
    private lateinit var etHost: EditText
    private lateinit var etPort: EditText
    private lateinit var etNs: EditText
    private lateinit var etKey: EditText
    private lateinit var etDns: EditText
    private lateinit var etUser: EditText
    private lateinit var etPass: EditText
    private lateinit var etDpiMode: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val trace = sw.toString()
            runOnUiThread {
                try {
                    val errScroll = ScrollView(this)
                    val errTv = TextView(this).apply {
                        text = "ERROR CAPTURADO:\n\n$trace"
                        textSize = 12f
                        setPadding(24, 24, 24, 24)
                    }
                    errScroll.addView(errTv)
                    setContentView(errScroll)
                } catch (_: Exception) {
                    defaultHandler?.uncaughtException(thread, throwable)
                }
            }
        }

        try {
            initUi()
        } catch (e: Exception) {
            val sw = StringWriter()
            e.printStackTrace(PrintWriter(sw))
            val errScroll = ScrollView(this)
            val errTv = TextView(this).apply {
                text = "ERROR EN onCreate:\n\n${sw}"
                textSize = 12f
                setPadding(24, 24, 24, 24)
            }
            errScroll.addView(errTv)
            setContentView(errScroll)
        }
    }

    private fun initUi() {
        val prefs = getSharedPreferences("slowdns_v2_prefs", Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(32, 32, 32, 32)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        fun label(text: String) {
            root.addView(TextView(this).apply {
                this.text = text
                textSize = 14f
                setPadding(0, 16, 0, 6)
            })
        }

        fun field(
            hint: String,
            key: String,
            def: String = "",
            pass: Boolean = false,
            numberOnly: Boolean = false
        ): EditText {
            return EditText(this).apply {
                this.hint = hint
                setText(prefs.all[key]?.toString() ?: def)
                maxLines = 1
                inputType = when {
                    pass -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    numberOnly -> InputType.TYPE_CLASS_NUMBER
                    else -> InputType.TYPE_CLASS_TEXT
                }
                setPadding(20, 18, 20, 18)
                root.addView(this)
            }
        }

        tvStatus = TextView(this).apply {
            text = "Estado: Sin servidores fijos | Listo"
            textSize = 15f
            setPadding(0, 0, 0, 12)
        }
        root.addView(tvStatus)

        label("Enlace / Cuenta en sitio web (JSON o .file)")
        etAccountUrl = field("https://tu-sitio.ejemplo/cuenta.json", "account_url")

        val btnSyncAccount = Button(this).apply {
            text = "Cargar cuenta desde sitio web"
        }
        root.addView(btnSyncAccount)

        val btnImportFile = Button(this).apply {
            text = "Importar archivo (.file)"
        }
        root.addView(btnImportFile)

        val btnExportFile = Button(this).apply {
            text = "Exportar archivo (.file)"
        }
        root.addView(btnExportFile)

        label("Servidor / IP")
        etHost = field("Ej: servidor.ejemplo.com", "host")

        label("Puerto")
        etPort = field("Ej: 22 o 443", "port", "22", numberOnly = true)

        label("Nameserver (NS)")
        etNs = field("Ej: ns.tudominio.com", "ns")

        label("Public Key (SlowDNS)")
        etKey = field("Clave pública del servidor DNS", "key")

        label("Resolver DNS")
        etDns = field("Ej: 1.1.1.1:53", "dns", "1.1.1.1:53")

        label("Usuario")
        etUser = field("Usuario", "user")

        label("Contraseña")
        etPass = field("Contraseña", "pass", pass = true)

        label("Perfil anti-DPI / Fragmentación")
        etDpiMode = field("Ej: dns-udp-frag / custom", "dpi_mode", "dns-udp-frag")

        val btnConnect = Button(this).apply {
            text = "Conectar"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 24
            }
        }
        root.addView(btnConnect)

        tvLog = TextView(this).apply {
            text = ""
            textSize = 13f
            setPadding(0, 20, 0, 24)
        }
        root.addView(tvLog)

        btnSyncAccount.setOnClickListener {
            val urlStr = etAccountUrl.text.toString().trim()
            if (urlStr.isEmpty()) {
                tvStatus.text = "Estado: Escribe la URL de tu cuenta o perfil"
                return@setOnClickListener
            }
            prefs.edit().putString("account_url", urlStr).apply()
            fetchConfigFromUrl(urlStr)
        }

        btnImportFile.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(intent, requestImportFile)
        }

        btnExportFile.setOnClickListener {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_TITLE, "slowdns_perfil.file")
            }
            startActivityForResult(intent, requestExportFile)
        }

        btnConnect.setOnClickListener {
            if (!isConnected) {
                val host = etHost.text.toString().trim()
                val port = etPort.text.toString().trim().ifEmpty { "22" }
                val ns = etNs.text.toString().trim()
                val key = etKey.text.toString().trim()
                val dns = etDns.text.toString().trim()
                if (host.isEmpty() || ns.isEmpty() || key.isEmpty() || dns.isEmpty()) {
                    tvStatus.text = "Estado: Completa Servidor, NS, Key y DNS"
                    return@setOnClickListener
                }
                saveCurrentFields(prefs)
                isConnected = true
                btnConnect.text = "Desconectar"
                tvStatus.text = "Estado: Perfil activo ($host:$port)"
                tvLog.text = "Puerto: $port | NS: $ns | DNS: $dns | Anti-DPI: ${etDpiMode.text.toString().trim()}"
            } else {
                isConnected = false
                btnConnect.text = "Conectar"
                tvStatus.text = "Estado: Desconectado"
            }
        }

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun saveCurrentFields(prefs: android.content.SharedPreferences) {
        prefs.edit()
            .putString("account_url", etAccountUrl.text.toString().trim())
            .putString("host", etHost.text.toString().trim())
            .putString("port", etPort.text.toString().trim().ifEmpty { "22" })
            .putString("ns", etNs.text.toString().trim())
            .putString("key", etKey.text.toString().trim())
            .putString("dns", etDns.text.toString().trim())
            .putString("user", etUser.text.toString().trim())
            .putString("pass", etPass.text.toString())
            .putString("dpi_mode", etDpiMode.text.toString().trim())
            .apply()
    }

    private fun buildEncodedFilePayload(): String {
        val obj = JSONObject().apply {
            put("host", etHost.text.toString().trim())
            put("port", etPort.text.toString().trim().ifEmpty { "22" })
            put("ns", etNs.text.toString().trim())
            put("key", etKey.text.toString().trim())
            put("dns", etDns.text.toString().trim())
            put("user", etUser.text.toString().trim())
            put("pass", etPass.text.toString())
            put("dpi_mode", etDpiMode.text.toString().trim())
        }
        val b64 = Base64.encodeToString(obj.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "SLOWDNS_FILE_V1:$b64"
    }

    private fun applyPayloadString(raw: String) {
        val clean = raw.trim()
        val jsonText = if (clean.startsWith("SLOWDNS_FILE_V1:")) {
            val b64 = clean.removePrefix("SLOWDNS_FILE_V1:").trim()
            String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
        } else {
            clean
        }
        val obj = JSONObject(jsonText)
        etHost.setText(obj.optString("host", ""))
        etPort.setText(obj.optString("port", "22"))
        etNs.setText(obj.optString("ns", ""))
        etKey.setText(obj.optString("key", ""))
        etDns.setText(obj.optString("dns", "1.1.1.1:53"))
        etUser.setText(obj.optString("user", ""))
        etPass.setText(obj.optString("pass", ""))
        etDpiMode.setText(obj.optString("dpi_mode", "dns-udp-frag"))
        saveCurrentFields(getSharedPreferences("slowdns_v2_prefs", Context.MODE_PRIVATE))
        tvStatus.text = "Estado: Configuración importada"
    }

    private fun fetchConfigFromUrl(urlStr: String) {
        tvStatus.text = "Estado: Consultando cuenta en sitio web..."
        Thread {
            try {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 10000
                }
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                conn.disconnect()
                runOnUiThread {
                    try {
                        applyPayloadString(body)
                    } catch (e: Exception) {
                        tvStatus.text = "Estado: Formato inválido en sitio (${e.message})"
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = "Estado: Error al cargar cuenta (${e.javaClass.simpleName})"
                }
            }
        }.start()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri: Uri = data.data!!

        try {
            if (requestCode == requestImportFile) {
                val text = contentResolver.openInputStream(uri)?.use { input ->
                    BufferedReader(InputStreamReader(input)).readText()
                } ?: ""
                applyPayloadString(text)
            } else if (requestCode == requestExportFile) {
                val payload = buildEncodedFilePayload()
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
                tvStatus.text = "Estado: Exportado como .file"
            }
        } catch (e: Exception) {
            tvStatus.text = "Estado: Error de archivo (${e.javaClass.simpleName})"
        }
    }
}
