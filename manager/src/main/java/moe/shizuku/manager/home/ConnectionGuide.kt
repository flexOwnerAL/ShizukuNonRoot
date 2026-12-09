package moe.shizuku.manager.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import moe.shizuku.manager.R
import moe.shizuku.manager.model.ServiceStatus
import moe.shizuku.manager.shell.ShellTutorialActivity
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

    fun showTerminalOptions(context: Context, running: Boolean) {
        val choices = arrayOf(context.getString(R.string.nonroot_termux), context.getString(R.string.nonroot_userland))
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.nonroot_terminal_title)
            .setItems(choices) { _, index ->
                val help = if (index == 0) R.string.nonroot_termux_install else R.string.nonroot_userland_install
                val instructions = listOf(
                    context.getString(help),
                    context.getString(R.string.nonroot_terminal_steps, Starter.userCommand),
                ).joinToString("\n\n")
                MaterialAlertDialogBuilder(context)
                    .setTitle(choices[index])
                    .setMessage(instructions)
                    .setPositiveButton(android.R.string.ok, null)
                    .apply {
                        if (index == 0 && running) setNeutralButton(R.string.nonroot_termux_rish) { _, _ ->
                            context.startActivity(Intent(context, ShellTutorialActivity::class.java))
                        }
                    }
                    .show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
