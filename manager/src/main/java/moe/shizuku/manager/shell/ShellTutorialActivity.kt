package moe.shizuku.manager.shell

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import moe.shizuku.manager.Helps
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppBarActivity
import moe.shizuku.manager.databinding.TerminalTutorialActivityBinding
import moe.shizuku.manager.home.ConnectionGuide
import moe.shizuku.manager.utils.CustomTabsHelper
import rikka.core.util.ClipboardUtils

class ShellTutorialActivity : AppBarActivity() {
    private lateinit var binding: TerminalTutorialActivityBinding
    private var exportedSetup: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = TerminalTutorialActivityBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = getString(R.string.nonroot_nroot_terminal)
        exportedSetup = savedInstanceState?.getString("setup_name")
        showCommand()
        binding.exportSetup.setOnClickListener { export(setup = true) }
        binding.exportFiles.setOnClickListener { export(setup = false) }
        binding.copySetup.setOnClickListener { exportedSetup?.let { copy(TerminalExport.setupCommand(it)) } }
        binding.copyFullSetup.setOnClickListener { exportedSetup?.let { copy(TerminalExport.setupCommand(it, withAdb = true)) } }
        binding.copyCheck.setOnClickListener { copy("nroot -c 'id -u'") }
        binding.userlandGuide.setOnClickListener { ConnectionGuide.showTerminalOptions(this, initialChoice = 1) }
        binding.openGuide.setOnClickListener { CustomTabsHelper.launchUrlOrCopy(this, Helps.NROOT.get()) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("setup_name", exportedSetup)
        super.onSaveInstanceState(outState)
    }

    private fun showCommand() {
        binding.copySetup.isVisible = exportedSetup != null
        binding.copyFullSetup.isVisible = exportedSetup != null
        binding.setupCommand.isVisible = exportedSetup != null
        binding.setupCommand.text = exportedSetup?.let { TerminalExport.setupCommand(it) }.orEmpty()
    }

    private fun copy(command: String) {
        if (ClipboardUtils.put(this, command)) {
            Toast.makeText(this, R.string.nonroot_command_copied, Toast.LENGTH_SHORT).show()
        }
    }

    private fun export(setup: Boolean) {
        binding.exportSetup.isEnabled = false
        binding.exportFiles.isEnabled = false
        binding.exportProgress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val name = TerminalExport.export(applicationContext, setup)
                binding.exportResult.text = getString(R.string.nonroot_export_saved, name)
                if (setup) {
                    exportedSetup = name
                    showCommand()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                binding.exportResult.text = getString(R.string.nonroot_export_failed)
            } finally {
                binding.exportSetup.isEnabled = true
                binding.exportFiles.isEnabled = true
                binding.exportProgress.visibility = View.GONE
            }
        }
    }
}
