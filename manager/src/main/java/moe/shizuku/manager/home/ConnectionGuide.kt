package moe.shizuku.manager.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import moe.shizuku.manager.R
import moe.shizuku.manager.model.ServiceStatus
import android.widget.Toast
import rikka.core.util.ClipboardUtils
import moe.shizuku.manager.starter.Starter

internal object ConnectionGuide {
    private fun openSettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    fun showWirelessGuide(context: Context) {
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.home_wireless_adb_title)
            .setMessage(R.string.nonroot_wireless_steps)
            .setPositiveButton(R.string.development_settings) { _, _ -> openSettings(context) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    fun showDiagnostics(context: Context, status: ServiceStatus, onRefresh: (() -> Unit)?) {
        val running = status.isRunning
        val message = buildString {
            appendLine(context.getString(R.string.nonroot_diag_android, Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
            appendLine(context.getString(R.string.nonroot_diag_usb, enabled(context, Settings.Global.ADB_ENABLED)))
            appendLine(context.getString(R.string.nonroot_diag_wifi, enabled(context, "adb_wifi_enabled")))
            appendLine()
            if (running) {
                appendLine(context.getString(R.string.nonroot_diag_running, status.uid))
                appendLine(context.getString(R.string.nonroot_diag_permissions, flag(context, status.permission)))
                append(context.getString(R.string.nonroot_diag_api, status.apiVersion, status.patchVersion))
            } else {
                appendLine(context.getString(R.string.nonroot_diag_offline))
                append(context.getString(R.string.nonroot_wireless_steps))
            }
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.nonroot_diagnostics)
            .setMessage(message)
            .setPositiveButton(R.string.development_settings) { _, _ -> openSettings(context) }
            .setNegativeButton(android.R.string.cancel, null)
            .apply {
                if (onRefresh != null) setNeutralButton(R.string.nonroot_refresh) { _, _ -> onRefresh() }
            }
            .show()
    }

    private fun flag(context: Context, on: Boolean): String =
        context.getString(if (on) R.string.nonroot_on else R.string.nonroot_off)

    private fun enabled(context: Context, key: String): String {
        val value = try {
            Settings.Global.getInt(context.contentResolver, key, -1)
        } catch (_: SecurityException) {
            -1
        }
        return if (value == -1) context.getString(R.string.nonroot_unknown) else flag(context, value == 1)
    }

    fun showTerminalOptions(context: Context, initialChoice: Int) {
        val termux = initialChoice == 0
        val help = if (termux) R.string.nonroot_termux_install else R.string.nonroot_userland_install
        // UserLAnd uses its own distro package manager; don't suggest Android root or sudo.
        val adbCommands = "adb pair IP:PAIR_PORT\nadb connect IP:PORT\nadb -s IP:PORT shell id -u\nadb -s IP:PORT shell ${Starter.userCommand}"
        MaterialAlertDialogBuilder(context)
            .setTitle(if (termux) R.string.nonroot_termux else R.string.nonroot_userland)
            .setMessage(context.getString(help) + "\n\n" + context.getString(R.string.nonroot_terminal_steps, Starter.userCommand))
            .setPositiveButton(R.string.nonroot_copy_adb) { _, _ ->
                if (ClipboardUtils.put(context, adbCommands))
                    Toast.makeText(context, R.string.nonroot_command_copied, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
