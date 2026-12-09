package moe.shizuku.manager.home

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.adb.AdbInvalidPairingCodeException
import moe.shizuku.manager.adb.AdbKey
import moe.shizuku.manager.adb.AdbPairingClient
import moe.shizuku.manager.adb.PreferenceAdbKeyStore
import moe.shizuku.manager.databinding.AdbPairDialogBinding
import java.net.ConnectException

class AdbPairDialogFragment : DialogFragment() {
    private var working = false

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = AdbPairDialogBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.nonroot_pair_manual)
            .setView(binding.root)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.development_settings, null)
            .create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                try {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                        .putExtra(":settings:fragment_args_key", "toggle_adb_wireless"))
                } catch (_: ActivityNotFoundException) {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
            val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positive.setOnClickListener {
                if (working) return@setOnClickListener
                val portInput = binding.port.editText
                val codeInput = binding.pairingCode.editText
                val port = portInput?.text?.toString()?.toIntOrNull()
                val code = codeInput?.text?.toString().orEmpty()
                binding.port.error = null
                binding.pairingCode.error = null
                if (port == null || port !in 1..65535) {
                    binding.port.error = getString(R.string.dialog_adb_invalid_port)
                    return@setOnClickListener
                }
                if (!code.matches(Regex("[0-9]{6}"))) {
                    binding.pairingCode.error = getString(R.string.nonroot_pair_code_required)
                    return@setOnClickListener
                }
                codeInput?.text?.clear()
                working = true
                positive.isEnabled = false
                binding.status.setText(R.string.nonroot_pair_working)
                lifecycleScope.launch {
                    try {
                        val paired = withContext(Dispatchers.IO) {
                            val key = AdbKey(PreferenceAdbKeyStore(ShizukuSettings.getPreferences()), "nonroot-bridge")
                            AdbPairingClient("127.0.0.1", port, code, key).use { it.start() }
                        }
                        if (paired && isAdded && !parentFragmentManager.isStateSaved) {
                            val manager = parentFragmentManager
                            dismiss()
                            AdbDialogFragment().show(manager)
                        } else {
                            binding.status.setText(R.string.nonroot_pair_retry)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        binding.status.setText(when (e) {
                            is ConnectException -> R.string.cannot_connect_port
                            is AdbInvalidPairingCodeException -> R.string.paring_code_is_wrong
                            else -> R.string.nonroot_pair_retry
                        })
                    } finally {
                        working = false
                        positive.isEnabled = true
                    }
                }
            }
        }
        return dialog
    }

    fun show(manager: FragmentManager) {
        if (!manager.isStateSaved && manager.findFragmentByTag(javaClass.simpleName) == null) {
            show(manager, javaClass.simpleName)
        }
    }
}
