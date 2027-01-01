package id.kuota.widget

import android.Manifest
import android.app.*
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.*
import java.util.*

class MainActivity : Activity() {
    private lateinit var repo: Repo
    private lateinit var info: TextView
    private lateinit var name: EditText
    private lateinit var total: EditText
    private lateinit var initial: EditText
    private lateinit var date: Button
    private lateinit var sim: Spinner
    private lateinit var box: LinearLayout
    private val end: Calendar = Calendar.getInstance()

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        repo = Repo(this)
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 40, 40, 40) }
        box.addView(ImageView(this).apply { setImageResource(R.drawable.logo); layoutParams = LinearLayout.LayoutParams(144, 144) })
        info = text("")
        button("Perbarui") { show(); Widget.update(this) }
        button("Izin telepon") { requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), 1) }
        button("Izin akses penggunaan") { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        name = field("Nama paket (opsional)", "name", false)
        total = field("Total kuota (GB)", "total", true)
        initial = field("Sisa kuota awal (GB)", "initial", true)
        text("Tanggal kedaluwarsa")
        end.timeInMillis = repo.p.getLong("end", end.timeInMillis)
        date = button("") {
            DatePickerDialog(this, { _, y, m, d -> end.set(y, m, d); showDate() },
                end.get(Calendar.YEAR), end.get(Calendar.MONTH), end.get(Calendar.DAY_OF_MONTH)).show()
        }
        showDate()
        text("SIM by.U")
        sim = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("SIM 1", "SIM 2"))
            setSelection(repo.p.getInt("slot", 1))
        }
        box.addView(sim)
        button("Simpan perubahan") { save(false) }
        button("Paket baru / mulai ulang pencatatan") {
            AlertDialog.Builder(this).setMessage("Riwayat dihapus dan pencatatan dimulai dari sekarang. Pastikan sisa kuota awal sudah diisi angka terbaru.")
                .setPositiveButton("Mulai ulang") { _, _ -> save(true) }.setNegativeButton("Batal", null).show()
        }
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.rgb(28, 30, 34)); addView(box) })
    }

    override fun onResume() { super.onResume(); show(); Widget.update(this) }

    private fun save(reset: Boolean) {
        val t = total.text.toString().replace(',', '.').toFloatOrNull()
        val i = initial.text.toString().replace(',', '.').toFloatOrNull()
        if (t == null || i == null || t <= 0 || i < 0 || i > t) { toast("Periksa angka total dan sisa awal"); return }
        val old = repo.p
        val mustRestart = reset || !old.contains("startDay") ||
            old.getInt("slot", 1) != sim.selectedItemPosition || old.getFloat("initial", -1f) != i
        fun write() = old.edit().putString("name", name.text.toString()).putFloat("total", t).putFloat("initial", i)
            .putLong("end", end.timeInMillis).putInt("slot", sim.selectedItemPosition).apply()
        if (mustRestart && !reset && old.contains("startDay")) {
            toast("Sisa awal atau SIM berubah: gunakan tombol mulai ulang"); return
        }
        try {
            write()
            if (mustRestart) repo.restart()
            toast("Tersimpan"); show(); Widget.update(this)
        } catch (e: Exception) { toast("Beri izin akses penggunaan dulu") }
    }

    private fun show() {
        if (!repo.p.contains("startDay")) { info.text = "Belum ada paket. Beri kedua izin, lalu isi data di bawah."; return }
        info.text = try {
            val s = repo.refresh()
            val slot = repo.p.getInt("slot", 1)
            val mode = if (repo.p.getBoolean("perSim", false)) "Hanya SIM ${slot + 1}"
                else "SEMUA SIM (Android tidak memberi filter per SIM)"
            val warn = if (!repo.p.getBoolean("perSim", false) && repo.activeDataSlot().let { it != null && it != slot })
                "\nPERINGATAN: data aktif bukan SIM ${slot + 1}, pemakaiannya ikut terhitung." else ""
            val days = if (s.days < 0) "sudah berakhir" else "${s.days} hari lagi"
            val list = repo.history.all.toSortedMap(reverseOrder()).entries
                .joinToString("\n") { "${it.key}: ${mb(it.value as Long)}" }
            "${repo.p.getString("name", "")}\nSisa ${gb(s.left)} (${"%.1f".format(s.percent)}%)\nHari ini ${mb(s.today)}\n" +
                "Terpakai sejak mulai ${gb(s.used)}\nBerlaku: $days\nSumber: $mode$warn\n\nRiwayat (total per hari)\n$list"
        } catch (e: IllegalStateException) { e.message } catch (e: Exception) { "Gagal membaca. Cek izin akses penggunaan." }
    }

    private fun gb(b: Long) = "%.2f GB".format(b / GB)
    private fun mb(b: Long) = "%.0f MB".format(b / 1048576.0)
    private fun showDate() { date.text = java.text.DateFormat.getDateInstance().format(end.time) }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun text(s: String) = TextView(this).apply { text = s; textSize = 14f; setTextColor(Color.WHITE); box.addView(this) }
    private fun button(s: String, f: () -> Unit) = Button(this).apply { text = s; isAllCaps = false; setOnClickListener { f() }; box.addView(this) }
    private fun field(label: String, key: String, number: Boolean): EditText {
        text(label)
        return EditText(this).apply {
            setTextColor(Color.WHITE)
            if (number) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            repo.p.all[key]?.let { setText(it.toString()) }
            box.addView(this)
        }
    }
}
