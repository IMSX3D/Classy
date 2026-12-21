// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

data class JwSchoolInfo(
    val sortKey: String,
    val name: String,
    val url: String = "",
    val type: String? = null,
    val status: String = STATUS_SUPPORTED,
    val aliases: List<String> = emptyList(),
    val sortKeyFull: String = "",
    val enableFetch: Boolean = false,
    val catalogNumber: Int? = null,
) {
    val isSupported: Boolean get() = status == STATUS_SUPPORTED || status == STATUS_GRAD_SUPPORTED
    val isGrad: Boolean get() = status == STATUS_GRAD_SUPPORTED || status == STATUS_GRAD_PENDING

    val isPending: Boolean get() = status == STATUS_PENDING || status == STATUS_GRAD_PENDING

    val hasUrl: Boolean get() = url.isNotBlank()

    companion object {
        const val STATUS_SUPPORTED = "supported"
        const val STATUS_PENDING = "pending"
        const val STATUS_GRAD_SUPPORTED = "grad_supported"
        const val STATUS_GRAD_PENDING = "grad_pending"
        const val STATUS_LEGACY = "legacy"
    }
}
