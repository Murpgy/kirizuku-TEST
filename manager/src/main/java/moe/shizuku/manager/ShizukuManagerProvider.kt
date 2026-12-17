package moe.shizuku.manager

import android.os.Binder
import android.os.Bundle
import android.os.Process
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import moe.shizuku.manager.log.ClientEvent
import moe.shizuku.manager.log.ErrorClass
import moe.shizuku.manager.log.Log
import moe.shizuku.manager.utils.ShizukuStateMachine
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuManager
import rikka.shizuku.ShizukuProvider
import rikka.shizuku.protocol.UserServiceHandover
import rikka.shizuku.protocol.deliveryBundle
import rikka.shizuku.server.ktx.workerHandler

class ShizukuManagerProvider : ShizukuProvider() {

    companion object {
        private const val METHOD_SEND_USER_SERVICE = "sendUserService"
        private const val BINDER_WAIT_MS = 5000L
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? =
        when {
            extras == null -> null
            method == METHOD_SEND_USER_SERVICE -> {
                requireUserServiceCaller()
                sendUserService(extras)
            }
            else -> super.call(method, arg, extras)
        }

    /**
     * Only the server's user-service process (the shell's, or root's) and this app send one: any other app is refused
     * before its bundle is unparcelled or a provider thread waits up to [BINDER_WAIT_MS] for it. Whole uids, not app
     * ids: the starter only ever calls user 0's provider, as the server's own uid.
     */
    private fun requireUserServiceCaller() {
        val calling = Binder.getCallingUid()
        if (calling != Process.ROOT_UID && calling != Process.SHELL_UID && calling != Process.myUid()) {
            throw SecurityException("uid $calling may not send a user service to this app")
        }
    }

    // Another app's bundle is unparcelled here: a malformed one must not take the provider down.
    @Suppress("TooGenericExceptionCaught")
    private fun sendUserService(extras: Bundle): Bundle? =
        try {
            UserServiceHandover.parse(extras)?.let { handover -> runBlocking { attachWhenRunning(handover) } }
        } catch (e: Exception) {
            Log.event(ClientEvent(USER_SERVICE_SEND_FAILED, error = ErrorClass.of(e)))
            null
        }

    private suspend fun attachWhenRunning(handover: UserServiceHandover): Bundle? =
        try {
            withTimeout(BINDER_WAIT_MS) {
                ShizukuStateMachine.asFlow().first { it == RUNNING }
                withContext(workerHandler.asCoroutineDispatcher()) { attach(handover) }
            }
        } catch (e: TimeoutCancellationException) {
            Log.event(ClientEvent(BINDER_TIMEOUT, error = ErrorClass.of(e)))
            null
        }

    // A binder call rethrows whatever the server threw, so the set is open.
    @Suppress("TooGenericExceptionCaught")
    private fun attach(handover: UserServiceHandover): Bundle? =
        try {
            ShizukuManager.attachUserService(handover)
            Shizuku.binder?.let(::deliveryBundle)
        } catch (e: Exception) {
            Log.event(ClientEvent(USER_SERVICE_ATTACH_FAILED, error = ErrorClass.of(e)))
            null
        }
}
