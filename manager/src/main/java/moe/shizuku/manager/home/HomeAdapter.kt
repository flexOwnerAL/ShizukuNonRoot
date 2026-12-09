package moe.shizuku.manager.home

import moe.shizuku.manager.management.AppsViewModel
import moe.shizuku.manager.model.ServiceStatus
import moe.shizuku.manager.utils.UserHandleCompat
import rikka.recyclerview.IdBasedRecyclerViewAdapter
import rikka.recyclerview.IndexCreatorPool

class HomeAdapter(private val homeModel: HomeViewModel, private val appsModel: AppsViewModel) :
    IdBasedRecyclerViewAdapter(ArrayList()) {

    var section: Int = 0

    init {
        updateData()
        setHasStableIds(true)
    }

    companion object {

        private const val ID_STATUS = 0L
        private const val ID_APPS = 1L
        private const val ID_TERMINAL = 2L
        private const val ID_START_WADB = 4L
        private const val ID_START_ADB = 5L
        private const val ID_LEARN_MORE = 6L
        private const val ID_ADB_PERMISSION_LIMITED = 7L
    }

    override fun onCreateCreatorPool(): IndexCreatorPool {
        return IndexCreatorPool()
    }

    fun updateData() {
        val status = homeModel.serviceStatus.value?.data ?: ServiceStatus()
        val grantedCount = appsModel.grantedCount.value?.data ?: 0
        val adbPermission = status.isRunning && status.permission
        val running = status.isRunning
        val isPrimaryUser = UserHandleCompat.myUserId() == 0

        clear()
        when (section) {
            1 -> addItem(TerminalViewHolder.CREATOR, status, ID_TERMINAL)
            2 -> {
                addItem(ServerStatusViewHolder.CREATOR, status, ID_STATUS)
                if (adbPermission) addItem(ManageAppsViewHolder.CREATOR, status to grantedCount, ID_APPS)
                if (running && !adbPermission) addItem(AdbPermissionLimitedViewHolder.CREATOR, status, ID_ADB_PERMISSION_LIMITED)
                addItem(LearnMoreViewHolder.CREATOR, null, ID_LEARN_MORE)
            }
            else -> {
                addItem(ServerStatusViewHolder.CREATOR, status, ID_STATUS)
                if (isPrimaryUser) {
                    addItem(StartWirelessAdbViewHolder.CREATOR, null, ID_START_WADB)
                    addItem(StartAdbViewHolder.CREATOR, null, ID_START_ADB)
                }
            }
        }
        notifyDataSetChanged()
    }
}
