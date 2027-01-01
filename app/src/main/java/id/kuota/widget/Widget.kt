package id.kuota.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.*

private const val REFRESH = "id.kuota.widget.REFRESH"

class Widget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c)

    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action == REFRESH) update(c)
    }

    companion object {
        fun update(c: Context) {
            val repo = Repo(c)
            val v = RemoteViews(c.packageName, R.layout.widget)
            val id = Locale("in", "ID")
            var badge = "Atur paket"
            var l1 = "Sisa"; var v1 = "-"; var v2 = "-"; var l3 = "s/d"; var v3 = "-"; var pct = 0
            if (repo.p.contains("startDay")) try {
                val s = repo.refresh()
                pct = s.percent.toInt()
                l1 = "Sisa ($pct%)"
                v1 = String.format(Locale.US, "%.2f GB", s.left / GB)
                v2 = String.format(Locale.US, "%.0f MB", s.today / 1048576.0)
                l3 = "s/d " + SimpleDateFormat("d MMM", id).format(Date(repo.p.getLong("end", 0)))
                v3 = if (s.days < 0) "Berakhir" else "${s.days} hari"
                badge = if (s.left == 0L || s.days < 0) "Habis" else if (s.percent <= 20 || s.days <= 3) "Menipis" else "Aman"
            } catch (e: Exception) { badge = "Cek aplikasi" }
            v.setTextViewText(R.id.status, badge)
            v.setTextViewText(R.id.time, SimpleDateFormat("HH:mm", Locale.US).format(Date()))
            v.setTextViewText(R.id.l1, l1); v.setTextViewText(R.id.v1, v1)
            v.setTextViewText(R.id.l2, "Hari ini"); v.setTextViewText(R.id.v2, v2)
            v.setTextViewText(R.id.l3, l3); v.setTextViewText(R.id.v3, v3)
            v.setProgressBar(R.id.bar, 100, pct, false)
            val f = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), f))
            v.setOnClickPendingIntent(R.id.refresh,
                PendingIntent.getBroadcast(c, 1, Intent(c, Widget::class.java).setAction(REFRESH), f))
            AppWidgetManager.getInstance(c).updateAppWidget(ComponentName(c, Widget::class.java), v)
        }
    }
}
