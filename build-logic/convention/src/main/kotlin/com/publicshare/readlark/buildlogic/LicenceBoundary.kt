// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

/**
 * The licence rule from docs/ARCHITECTURE.md §2: an Apache-2.0 module may depend only on other
 * Apache-2.0 modules. GPL modules may depend on anything. Pure, so it is unit-tested directly.
 */
object LicenceBoundary {
    const val APACHE = "Apache-2.0"
    const val GPL = "GPL-3.0-or-later"
    private val known = setOf(APACHE, GPL)

    /** Parses gradle/module-licences.properties: `:module=SPDX-id` lines, `#` comments. */
    fun parse(text: String): Map<String, String> = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .associate { line ->
            val i = line.indexOf('=')
            require(i > 0) { "bad line in module-licences.properties: $line" }
            line.substring(0, i).trim() to line.substring(i + 1).trim()
        }

    /** Every reason [module] breaks the rule, given its project dependencies [deps]. Empty means fine. */
    fun violations(module: String, licences: Map<String, String>, deps: Collection<String>): List<String> {
        val out = mutableListOf<String>()
        val own = licences[module]
        when {
            own == null -> out += "$module has no licence in gradle/module-licences.properties"
            own !in known -> out += "$module has unknown licence '$own' (allowed: ${known.joinToString()})"
        }
        for (dep in deps.toSortedSet()) {
            if (dep == module) continue
            val theirs = licences[dep]
            if (theirs == null) {
                out += "$dep (a dependency of $module) has no licence in gradle/module-licences.properties"
            } else if (own == APACHE && theirs != APACHE) {
                out += "$module is $APACHE but depends on $dep, which is $theirs. " +
                    "Apache-2.0 modules may only depend on Apache-2.0 modules (ARCHITECTURE §2)."
            }
        }
        return out
    }
}
