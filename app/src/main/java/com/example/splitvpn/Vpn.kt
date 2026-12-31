package com.example.splitvpn

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config

object Vpn : Tunnel {
    private var backend: GoBackend? = null

    override fun getName() = "wg0"
    override fun onStateChange(newState: Tunnel.State) {}

    private fun backend(context: Context) =
        backend ?: GoBackend(context.applicationContext).also { backend = it }

    fun isUp(context: Context) = backend(context).getState(this) == Tunnel.State.UP

    fun start(context: Context, conf: String, apps: Set<String>) {
        require(apps.isNotEmpty()) { "اختر تطبيقاً واحداً على الأقل" }
        val lines = conf.lines().map { it.trim() }.filterNot {
            it.startsWith("IncludedApplications", true) ||
                it.startsWith("ExcludedApplications", true)
        }.toMutableList()
        val i = lines.indexOfFirst { it.equals("[Interface]", true) }
        require(i >= 0) { "الإعداد لا يحتوي على [Interface]" }
        lines.add(i + 1, "IncludedApplications = " + apps.joinToString(", "))
        val config = Config.parse(lines.joinToString("\n").byteInputStream())
        backend(context).setState(this, Tunnel.State.UP, config)
    }

    fun stop(context: Context) {
        backend(context).setState(this, Tunnel.State.DOWN, null)
    }
}
