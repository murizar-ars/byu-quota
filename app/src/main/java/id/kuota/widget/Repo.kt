package id.kuota.widget

import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import java.text.SimpleDateFormat
import java.util.*

const val GB = 1073741824.0

data class Status(val left: Long, val percent: Double, val today: Long, val used: Long, val days: Long)

class Repo(private val c: Context) {
    val p = c.getSharedPreferences("paket", Context.MODE_PRIVATE)
    val history = c.getSharedPreferences("riwayat", Context.MODE_PRIVATE)
    private val key = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun startOfDay(t: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    /** IMSI SIM pada slot (0/1), atau null jika Android tidak mengizinkan. Tidak disimpan. */
    fun imsi(slot: Int): String? = try {
        val sim = c.getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList
            ?.firstOrNull { it.simSlotIndex == slot }
        sim?.let { c.getSystemService(TelephonyManager::class.java).createForSubscriptionId(it.subscriptionId).subscriberId }
    } catch (e: SecurityException) { null }

    fun activeDataSlot(): Int? = try {
        c.getSystemService(SubscriptionManager::class.java)
            .getActiveSubscriptionInfo(SubscriptionManager.getDefaultDataSubscriptionId())?.simSlotIndex
    } catch (e: SecurityException) { null }

    private fun query(id: String?, from: Long, to: Long): Long {
        val b = c.getSystemService(NetworkStatsManager::class.java)
            .querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, id, from, to)
        return b.rxBytes + b.txBytes
    }

    /** Memulai pencatatan dari saat ini. Melempar error jika izin akses penggunaan belum ada. */
    fun restart() {
        val now = System.currentTimeMillis()
        val id = imsi(p.getInt("slot", 1))
        val day = startOfDay(now).timeInMillis
        val base = query(id, day, now)
        history.edit().clear().apply()
        p.edit().putLong("startDay", day).putLong("base", base).putBoolean("perSim", id != null).apply()
    }

    /** Memperbarui riwayat. Nilai per hari diganti, bukan ditambah, sehingga tidak dobel. */
    fun refresh(): Status {
        val now = System.currentTimeMillis()
        val id = if (p.getBoolean("perSim", false))
            imsi(p.getInt("slot", 1)) ?: throw IllegalStateException("Filter SIM tidak lagi tersedia. Mulai ulang pencatatan.")
        else null
        val day = startOfDay(p.getLong("startDay", now))
        val today = startOfDay(now).timeInMillis
        val edit = history.edit()
        var sum = 0L
        var todayUse = 0L
        while (day.timeInMillis <= today) {
            val from = day.timeInMillis
            val k = key.format(day.time)
            day.add(Calendar.DAY_OF_MONTH, 1)
            // Statistik lama bisa dihapus Android, jadi pertahankan nilai terbesar.
            val v = maxOf(query(id, from, minOf(day.timeInMillis, now)), history.getLong(k, 0))
            edit.putLong(k, v)
            sum += v
            if (from == today) todayUse = v
        }
        edit.apply()
        val used = maxOf(0, sum - p.getLong("base", 0))
        val left = maxOf(0, (p.getFloat("initial", 0f) * GB).toLong() - used)
        val days = Math.round((startOfDay(p.getLong("end", now)).timeInMillis - today) / 86400000.0)
        return Status(left, minOf(100.0, left * 100.0 / (p.getFloat("total", 1f) * GB)), todayUse, used, days)
    }
}
