package cz.jaro.dpmcb.ui.settings

import cz.jaro.dpmcb.data.Settings
import cz.jaro.dpmcb.data.helperclasses.Traction
import cz.jaro.dpmcb.data.types.ShortLine
import cz.jaro.dpmcb.data.types.Table
import kotlinx.datetime.LocalDate

data class SettingsState(
    val settings: Settings?,
    val version: String,
    val dataVersion: Int,
    val sequencesVersion: Int,
    val platformsVersion: Int,
    val schemaVersion: Int,
    val dataMetaVersion: Int,
    val isOnline: Boolean,
    val isDebug: Boolean,
    val tables: List<LineTable>,
)

data class LineTable(
    val shortNumber: ShortLine,
    val tab: Table,
    val validFrom: LocalDate,
    val validTo: LocalDate,
    val route: String,
    val traction: Traction,
    val hasRestriction: Boolean,
)