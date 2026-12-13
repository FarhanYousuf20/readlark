// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

/** Readlark's own detekt rules. Enabled per module in config/detekt/ (only :text uses them today). */
class ReadlarkRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = RULE_SET_ID
    override fun instance(config: Config): RuleSet = RuleSet(ruleSetId, listOf(DefaultLocaleApi(config)))

    companion object {
        const val RULE_SET_ID = "readlark"
    }
}
