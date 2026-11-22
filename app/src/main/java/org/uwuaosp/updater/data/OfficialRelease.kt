/*
 * SPDX-FileCopyrightText: The uwuAOSP Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.uwuaosp.updater.data

import java.io.IOException

/** A website release is not a device-specific installable OTA. */
data class OfficialRelease(
    val version: String,
    val relation: Relation,
) {
    enum class Relation { CURRENT, NEWER, OLDER }

    companion object {
        private val versionPattern = Regex("""[0-9]+\.[0-9]+\.[0-9]+""")

        fun compare(version: String, current: String): OfficialRelease {
            fun parts(value: String): List<Long> {
                if (!versionPattern.matches(value)) throw IOException("Invalid release version")
                return value.split('.').map {
                    it.toLongOrNull() ?: throw IOException("Invalid release version")
                }
            }
            val remoteParts = parts(version)
            val currentParts = parts(current)
            val comparison = remoteParts.zip(currentParts)
                .map { (remote, local) -> remote.compareTo(local) }
                .firstOrNull { it != 0 } ?: 0
            val relation = when {
                version == current -> Relation.CURRENT
                comparison > 0 -> Relation.NEWER
                comparison < 0 -> Relation.OLDER
                else -> throw IOException("Inconsistent release version formatting")
            }
            return OfficialRelease(version, relation)
        }
    }
}
