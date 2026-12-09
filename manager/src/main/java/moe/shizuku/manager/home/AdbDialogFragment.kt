package moe.shizuku.manager.home

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.MutableLiveData
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import moe.shizuku.manager.R
import moe.shizuku.manager.adb.AdbMdns
import moe.shizuku.manager.databinding.AdbDialogBinding
import moe.shizuku.manager.starter.StarterActivity

@RequiresApi(Build.VERSION_CODES.R)
class AdbDialogFragment : DialogFragment() {

    private lateinit var binding: AdbDialogBinding
    private lateinit var adbMdns: AdbMdns
    private val port = MutableLiveData<Int>()
    private var manualPortDialog: AlertDialog? = null
    private var starting = false

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context = requireContext()
        binding = AdbDialogBinding.inflate(layoutInflater)
        adbMdns = AdbMdns(context, AdbMdns.TLS_CONNECT) {
            port.postValue(it)
        }

        val builder = MaterialAlertDialogBuilder(context).apply {
            setTitle(R.string.dialog_adb_discovery)
            setView(binding.root)
            setNegativeButton(android.R.string.cancel, null)
            setPositiveButton(R.string.development_settings, null)
            setNeutralButton(R.string.nonroot_enter_port, null)
        }
        val dialog = builder.create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnShowListener { onDialogShow(dialog) }
        return dialog
    }

    override fun onDismiss(dialog: DialogInterface) {
        manualPortDialog?.dismiss()
        manualPortDialog = null
        super.onDismiss(dialog)
        adbMdns.stop()
    }

    private fun onDialogShow(dialog: AlertDialog) {
        adbMdns.start()
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            val hostDialog = dialog
            val field = android.widget.EditText(hostDialog.context).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                setSingleLine()
                hint = getString(R.string.nonroot_port_hint)
            }
            val manual = MaterialAlertDialogBuilder(hostDialog.context)
                .setTitle(R.string.nonroot_enter_port)
                .setMessage(R.string.nonroot_port_help)
                .setView(field)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create()
            manual.setOnShowListener {
                manual.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val entered = field.text.toString().toIntOrNull()
                    if (entered == null || entered !in 1..65535) {
                        field.error = getString(R.string.nonroot_port_hint)
                    } else {
                        manual.dismiss()
                        startAndDismiss(entered)
                    }
                }
            }
            manualPortDialog = manual
            manual.show()
        }

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            try {
                it.context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
            }
        }

        port.observe(this) {
            if (it !in 1..65535 || manualPortDialog?.isShowing == true) return@observe
            startAndDismiss(it)
        }
    }

    private fun startAndDismiss(port: Int) {
        if (starting || !isAdded) return
        starting = true
        val intent = Intent(context, StarterActivity::class.java).apply {
            putExtra(StarterActivity.EXTRA_PORT, port)
        }
        requireContext().startActivity(intent)

        dismissAllowingStateLoss()
    }

    fun show(fragmentManager: FragmentManager) {
        if (fragmentManager.isStateSaved) return
        show(fragmentManager, javaClass.simpleName)
    }
}
