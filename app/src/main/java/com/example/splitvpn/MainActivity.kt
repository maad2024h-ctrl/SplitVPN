package com.example.splitvpn

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import com.wireguard.android.backend.GoBackend
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("vpn", MODE_PRIVATE) }
    private lateinit var confInput: EditText
    private lateinit var list: ListView
    private lateinit var button: Button
    private var apps = listOf<Pair<String, String>>()
    private val selected = mutableSetOf<String>()
    private var up = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        confInput = EditText(this).apply {
            hint = "الصق إعداد WireGuard (.conf) هنا"
            setLines(6)
            gravity = Gravity.TOP
            textDirection = EditText.TEXT_DIRECTION_LTR
            setText(prefs.getString("conf", ""))
        }
        list = ListView(this).apply { choiceMode = ListView.CHOICE_MODE_MULTIPLE }
        button = Button(this).apply { setOnClickListener { toggle() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(24, 24, 24, 24)
            addView(confInput, -1, -2)
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(button, -1, -2)
        })
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onPause() {
        super.onPause()
        prefs.edit().putString("conf", confInput.text.toString()).apply()
    }

    private fun loadApps() {
        selected.addAll(prefs.getStringSet("apps", emptySet())!!)
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(intent, 0)
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .filter { it.second != packageName }
            .distinctBy { it.second }
            .sortedWith(compareBy({ it.second !in selected }, { it.first.lowercase() }))
        selected.retainAll(apps.map { it.second }.toSet())

        list.adapter = ArrayAdapter(this,
            android.R.layout.simple_list_item_multiple_choice, apps.map { it.first })
        apps.forEachIndexed { i, app -> list.setItemChecked(i, app.second in selected) }
        list.setOnItemClickListener { _, _, i, _ ->
            val pkg = apps[i].second
            if (list.isItemChecked(i)) selected.add(pkg) else selected.remove(pkg)
            prefs.edit().putStringSet("apps", HashSet(selected)).apply()
        }
    }

    private fun toggle() {
        if (!up) {
            val permission = GoBackend.VpnService.prepare(this)
            if (permission != null) {
                startActivityForResult(permission, 1)
                return
            }
        }
        val conf = confInput.text.toString()
        val chosen = selected.toSet()
        val stopping = up
        button.isEnabled = false
        thread {
            val error = runCatching {
                if (stopping) Vpn.stop(this) else Vpn.start(this, conf, chosen)
            }.exceptionOrNull()
            runOnUiThread {
                if (error != null) Toast.makeText(
                    this, "خطأ: ${error.message ?: error.toString()}", Toast.LENGTH_LONG
                ).show()
                refresh()
            }
        }
    }

    private fun refresh() {
        up = Vpn.isUp(this)
        button.text = if (up) "إيقاف VPN" else "تشغيل VPN"
        button.isEnabled = true
        confInput.isEnabled = !up
        list.isEnabled = !up
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) toggle()
    }
}
