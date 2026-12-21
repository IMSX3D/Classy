package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.R

enum class DumpStage(val labelRes: Int) {
    DomInventory(R.string.jw_diag_stage_dom_inventory),
    Storage(R.string.jw_diag_stage_storage),
    Links(R.string.jw_diag_stage_links),
    NetworkSnapshot(R.string.jw_diag_stage_network_snapshot),
    NetworkReplay(R.string.jw_diag_stage_network_replay),
    ResourceReplay(R.string.jw_diag_stage_resource_replay),
    Cookies(R.string.jw_diag_stage_cookies),
    ZipAssembly(R.string.jw_diag_stage_zip),
    SaveShare(R.string.jw_diag_stage_save_share),
}

data class DiagDumpProgress(
    val stage: DumpStage,
    val stepsDone: Int,
    val totalCount: Int = DumpStage.entries.size,
) {
    val percent: Int
        get() = if (totalCount <= 0) 0 else (stepsDone * 100 / totalCount).coerceIn(0, 100)
}
