package id.kuota.tester

import android.Manifest
import android.app.Activity
import android.app.usage.NetworkStatsManager
import android.content.*
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.widget.*
import java.util.Calendar

class MainActivity : Activity() {
    private lateinit var out: TextView
    private var report = ""

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 40, 40, 40) }
        fun button(t: String, f: () -> Unit) = box.addView(Button(this).apply { text = t; isAllCaps = false; setOnClickListener { f() } })
        button("1. Izin telepon") { requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), 1) }
        button("2. Izin akses penggunaan") { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        button("3. Periksa") { show("") }
        button("4. Mulai uji traffic") { start() }
        button("5. Lihat hasil uji") { result() }
        button("Salin laporan") {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("laporan", report))
        }
        out = TextView(this).apply { textSize = 14f; setTextIsSelectable(true) }
        box.addView(out)
        setContentView(ScrollView(this).apply { addView(box) })
    }

    private fun granted() = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    private fun sims(): List<SubscriptionInfo> =
        if (!granted()) emptyList()
        else (getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList ?: emptyList())

    /** IMSI hanya dipakai di memori, tidak ditampilkan atau disimpan. */
    private fun imsi(sim: SubscriptionInfo): Pair<String?, String> = try {
        val id = getSystemService(TelephonyManager::class.java).createForSubscriptionId(sim.subscriptionId).subscriberId
        if (id == null) Pair(null, "kosong (null)") else Pair(id, "BISA dibaca")
    } catch (e: SecurityException) { Pair(null, "DITOLAK Android") }

    /** Byte (unduh, unggah) data seluler sejak 00.00. id null = semua SIM. */
    private fun today(id: String?): Pair<Long, Long> {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        val b = getSystemService(NetworkStatsManager::class.java)
            .querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, id, c.timeInMillis, System.currentTimeMillis())
        return Pair(b.rxBytes, b.txBytes)
    }

    private fun readings(): Map<String, Pair<Long, Long>> {
        val m = LinkedHashMap<String, Pair<Long, Long>>()
        m["Semua SIM"] = today(null)
        for (sim in sims()) imsi(sim).first?.let { m["SIM ${sim.simSlotIndex + 1}"] = today(it) }
        return m
    }

    private fun mb(b: Long) = String.format("%.2f MB", b / 1048576.0)

    private fun show(extra: String) {
        val t = StringBuilder()
        t.append("${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n")
        t.append("Izin telepon: ${if (granted()) "ya" else "BELUM"}\n")
        val data = SubscriptionManager.getDefaultDataSubscriptionId()
        for (sim in sims()) {
            t.append("\nSIM ${sim.simSlotIndex + 1}: ${sim.carrierName}")
            if (sim.subscriptionId == data) t.append(" (SIM data aktif)")
            t.append("\n  ID pelanggan: ${imsi(sim).second}\n")
        }
        try {
            t.append("\nPemakaian seluler hari ini\n")
            for ((name, v) in readings()) t.append("$name: unduh ${mb(v.first)}, unggah ${mb(v.second)}\n")
        } catch (e: Exception) { t.append("Gagal membaca (${e.javaClass.simpleName}). Cek izin akses penggunaan.\n") }
        report = t.toString() + extra
        out.text = report
    }

    private fun start() {
        try {
            val e = getPreferences(0).edit().clear()
            for ((name, v) in readings()) e.putLong(name, v.first + v.second)
            e.apply()
            show("\nTitik awal tersimpan. Matikan Wi-Fi, unduh sekitar 20 MB lewat SIM 2, tunggu 1 menit, lalu tekan tombol 5.")
        } catch (e: Exception) { show("\nGagal memulai uji.") }
    }

    private fun result() {
        try {
            val p = getPreferences(0)
            val t = StringBuilder("\nTambahan sejak titik awal:\n")
            for ((name, v) in readings())
                if (p.contains(name)) t.append("$name: ${mb(v.first + v.second - p.getLong(name, 0))}\n")
            show(t.toString())
        } catch (e: Exception) { show("\nGagal membaca hasil.") }
    }
}
