package moe.shizuku.manager.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import moe.shizuku.manager.R
import moe.shizuku.manager.databinding.HomeItemContainerBinding
import moe.shizuku.manager.databinding.HomeStartAdbBinding
import moe.shizuku.manager.starter.Starter
import rikka.core.util.ClipboardUtils
import rikka.recyclerview.BaseViewHolder
import rikka.recyclerview.BaseViewHolder.Creator

class StartAdbViewHolder(binding: HomeStartAdbBinding, root: View) : BaseViewHolder<Any?>(root) {

    companion object {
        val CREATOR = Creator<Any> { inflater: LayoutInflater, parent: ViewGroup? ->
            val outer = HomeItemContainerBinding.inflate(inflater, parent, false)
            val inner = HomeStartAdbBinding.inflate(inflater, outer.root, true)
            StartAdbViewHolder(inner, outer.root)
        }
    }

    init {
        binding.button1.setText(R.string.nonroot_copy_usb)
        binding.button1.setOnClickListener { v ->
            if (ClipboardUtils.put(v.context, Starter.adbCommand)) {
                Toast.makeText(v.context, R.string.nonroot_command_copied, Toast.LENGTH_SHORT).show()
            }
        }
        binding.text1.setText(R.string.nonroot_usb_summary)
    }
}
