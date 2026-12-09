package moe.shizuku.manager.starter

import android.os.Bundle
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.shizuku.manager.AppConstants.EXTRA
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.adb.AdbClient
import moe.shizuku.manager.adb.AdbKey
import moe.shizuku.manager.adb.PreferenceAdbKeyStore
import moe.shizuku.manager.app.AppBarActivity
import moe.shizuku.manager.databinding.StarterActivityBinding
import moe.shizuku.manager.model.ServiceStatus
import rikka.lifecycle.viewModels
import rikka.shizuku.Shizuku
import java.net.ConnectException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException

class StarterActivity : AppBarActivity() {
    private val starterModel by viewModels { StarterViewModel(intent.getIntExtra(EXTRA_PORT, 0)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setHomeAsUpIndicator(R.drawable.ic_close_24)
        val binding = StarterActivityBinding.inflate(layoutInflater)
        setContentView(binding.root)

        var waitJob: kotlinx.coroutines.Job? = null
        starterModel.output.observe(this) { result ->
            waitJob?.cancel()
            binding.text1.text = listOf(
                getString(result.message), result.details,
            ).filter { it.isNotBlank() }.joinToString("\n\n")
            if (result.message == R.string.nonroot_start_waiting) {
                waitJob = lifecycleScope.launch {
                    repeat(20) {
                        if (runCatching { Shizuku.pingBinder() && Shizuku.getUid() == ServiceStatus.ADB_SHELL_UID }.getOrDefault(false)) {
                            binding.text1.setText(R.string.nonroot_start_success)
                            return@launch
                        }
                        delay(500)
                    }
                    binding.text1.text = getString(R.string.nonroot_start_timeout) + "\n\n" + result.details
                }
            }
        }
    }

    companion object {
        const val EXTRA_PORT = "$EXTRA.PORT"
    }
}

private data class StartOutput(val message: Int, val details: String = "")

private class StarterViewModel(port: Int) : androidx.lifecycle.ViewModel() {
    private val mutableOutput = MutableLiveData(StartOutput(R.string.nonroot_start_connecting))
    val output: LiveData<StartOutput> = mutableOutput

    init {
        if (port !in 1..65535) {
            mutableOutput.value = StartOutput(R.string.nonroot_port_hint)
        } else {
            viewModelScope.launch(Dispatchers.IO) { start(port) }
        }
    }

    private fun start(port: Int) {
        val key = try {
            AdbKey(PreferenceAdbKeyStore(ShizukuSettings.getPreferences()), "nonroot-bridge")
        } catch (_: Exception) {
            mutableOutput.postValue(StartOutput(R.string.adb_error_key_store))
            return
        }
        val log = StringBuilder()
        try {
            AdbClient("127.0.0.1", port, key).use {
                it.connect()
                it.shellCommand(Starter.internalCommand) { bytes ->
                    log.append(bytes.decodeToString())
                }
            }
            val result = if (log.lineSequence().any { it.trim() == "info: shizuku_starter exit with 0" }) {
                R.string.nonroot_start_waiting
            } else {
                R.string.nonroot_start_failed
            }
            mutableOutput.postValue(StartOutput(result, log.toString().trim()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = when (e) {
                is SSLException -> R.string.adb_pair_required
                is ConnectException, is SocketTimeoutException -> R.string.nonroot_start_unreachable
                else -> R.string.nonroot_start_failed
            }
            mutableOutput.postValue(StartOutput(message, log.toString().trim()))
        }
    }
}
