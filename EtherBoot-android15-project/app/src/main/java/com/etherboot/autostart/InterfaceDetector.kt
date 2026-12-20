package com.etherboot.autostart

import java.net.NetworkInterface
import java.util.Collections

object InterfaceDetector {
    fun getMatchingInterfaces(): List<String> {
        return try {
            val all = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            Collections.list(all)
                .asSequence()
                .map { it.name.lowercase() }
                .filter { name ->
                    Prefs.INTERFACE_PREFIXES.any { prefix -> name.startsWith(prefix) }
                }
                .distinct()
                .sorted()
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun hasEthernetAdapter(): Boolean = getMatchingInterfaces().isNotEmpty()
}
