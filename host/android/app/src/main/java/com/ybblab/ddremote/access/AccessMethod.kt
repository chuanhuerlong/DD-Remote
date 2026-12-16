// SPDX-FileCopyrightText: 2026 ybblab
// SPDX-License-Identifier: Apache-2.0

package com.ybblab.ddremote.access

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How the engine gets the shell identity it runs as. All four end in the same place, the engine running as
 * the Android shell (uid 2000) started from this APK; only the door differs.
 * - [WIRELESS]: Wireless debugging, paired once from this phone. No root, no other app.
 * - [NETWORK]: an existing classic ADB listener on this phone.
 * - [SHIZUKU]: the Shizuku app, running as the shell or as root, starts it on request.
 * - [ROOT]: the phone's root manager (Magisk, KernelSU, APatch) drops to the shell identity.
 *
 * [recoversAfterReboot] says whether the engine can be started again after a restart without a person
 * touching the phone, which is what remote use cares about.
 */
enum class AccessMethod(val needsWifiToStart: Boolean, val recoversAfterReboot: Boolean) {
    WIRELESS(needsWifiToStart = true, recoversAfterReboot = false),
    NETWORK(needsWifiToStart = false, recoversAfterReboot = false),
    SHIZUKU(needsWifiToStart = false, recoversAfterReboot = false),
    ROOT(needsWifiToStart = false, recoversAfterReboot = true),
}

/** The chosen [AccessMethod], kept across restarts, and the privileged launchers. */
class Access(context: Context) {
    private val prefs = context.getSharedPreferences("remote_settings", Context.MODE_PRIVATE)
    // Personal fork: root only. Wireless debugging, network ADB and Shizuku are not offered, and a
    // method saved by an older build is ignored rather than restored.
    private val _method = MutableStateFlow(AccessMethod.ROOT)
    val method: StateFlow<AccessMethod> = _method.asStateFlow()
    val root = RootShell(context)
    val shizuku = ShizukuShell(context)

    fun select(method: AccessMethod) {
        // Personal fork: every selection is coerced to ROOT (see above).
        prefs.edit().putString(KEY_METHOD, AccessMethod.ROOT.name).apply()
        _method.value = AccessMethod.ROOT
    }

    /**
     * Runs [command] as the shell through the Root or Shizuku way. Null for the debugging ways, which the
     * app drives through its own ADB client.
     */
    fun runPrivileged(command: String, timeoutMs: Long): Boolean? = root.shell(command, timeoutMs)

    private companion object {
        const val KEY_METHOD = "access_method"
    }
}
