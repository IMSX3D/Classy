// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

object JwProtocol {
    const val TYPE_CELL_GRID = "cell_grid"
    const val TYPE_GXZYXYSY = "gxzyxysy"

    const val TYPE_HELP = "help"
    const val TYPE_ZF = "zf"
    const val TYPE_ZF_1 = "zf_1"
    const val TYPE_ZF_NEW = "zf_new"
    const val TYPE_URP = "urp"
    const val TYPE_URP_NEW = "urp_new"
    const val TYPE_QZ = "qz"
    const val TYPE_QZ_OLD = "qz_old"
    const val TYPE_QZ_CRAZY = "qz_crazy"
    const val TYPE_QZ_BR = "qz_br"
    const val TYPE_QZ_WITH_NODE = "qz_with_node"
    const val TYPE_CF = "cf"

    const val TYPE_CF_NEW = "cf_new"
    const val TYPE_PKU = "pku"
    const val TYPE_BNUZ = "bnuz"
    const val TYPE_LOGIN = "login"
    const val TYPE_MAINTAIN = "maintain"

    const val TYPE_WISEDU = "wisedu"

    const val TYPE_KINGO_NEW = "kingo_new"

    const val TYPE_JZ = "jz"

    const val TYPE_SOUTH_SOFT = "south_soft"

    const val TYPE_CHAOXING_LEGACY = "login_chaoxing"

    const val TYPE_SHUWEI = "shuwei_json"

    const val TYPE_SUDA_POST = "suda_post"

    const val TYPE_CUMTB = "cumtb"

    const val TYPE_XJU_POST = "xju_post"


    const val TYPE_CQU = "cqu"

    const val TYPE_HNUST = "hnust"

    const val TYPE_HNIU = "hniu"

    const val TYPE_QZ_IEAS = "qz_ieas"

    const val TYPE_QZ_APP = "qz_app"

    const val TYPE_UCAS = "ucas"

    const val TYPE_BJTU = "bjtu"

    const val TYPE_YETHAN = "yethan"

    const val TYPE_EAMS5 = "eams5"

    const val TYPE_SEU = "seu"

    const val TYPE_ZJU = "zju"

    const val TYPE_USTC = "ustc"

    const val TYPE_SCU = "scu"

    const val TYPE_NEU = "neu"

    const val TYPE_CHAOXING = "chaoxing"

    const val TYPE_CHAOXING_KB = "chaoxing_kb"

    const val TYPE_BOYA_PP = "boya_pp"

    const val TYPE_WHUT = "whut"

    const val TYPE_CLASSIC_EAMS = "classic_eams"
    const val TYPE_KUST = "kust"
    const val TYPE_NUIT = "nuit"

    enum class DetectConfidence { HIGH, PAGE_HIGH, LOW }

    val ALL_TYPES: List<String> = listOf(
        TYPE_WISEDU, TYPE_CQU, TYPE_CHAOXING, TYPE_BOYA_PP, TYPE_EAMS5, TYPE_CLASSIC_EAMS, TYPE_KUST, TYPE_NUIT, TYPE_PKU, TYPE_BNUZ,
        TYPE_CF, TYPE_CF_NEW, TYPE_CHAOXING_KB, TYPE_HNUST, TYPE_HNIU,
        TYPE_SEU, TYPE_ZJU, TYPE_USTC, TYPE_SCU, TYPE_NEU, TYPE_WHUT,
        TYPE_BJTU, TYPE_YETHAN, TYPE_GXZYXYSY, TYPE_CELL_GRID,
        TYPE_ZF, TYPE_ZF_1, TYPE_URP, TYPE_URP_NEW, TYPE_ZF_NEW,
        TYPE_QZ, TYPE_QZ_CRAZY, TYPE_QZ_BR, TYPE_QZ_WITH_NODE, TYPE_QZ_IEAS, TYPE_QZ_APP, TYPE_UCAS, TYPE_QZ_OLD,
    )

    val WAKEUP_COMPAT_TYPES: List<String> = listOf(
        TYPE_KINGO_NEW, TYPE_JZ, TYPE_SOUTH_SOFT, TYPE_CHAOXING_LEGACY,
        TYPE_SHUWEI, TYPE_SUDA_POST, TYPE_CUMTB, TYPE_XJU_POST,
    )

    fun displayName(type: String?): String = when (type) {
        TYPE_CELL_GRID -> "分节式教务课表"
        TYPE_GXZYXYSY -> "赛恩斯学院教务"
        TYPE_QZ, TYPE_QZ_OLD, TYPE_QZ_CRAZY, TYPE_QZ_BR, TYPE_QZ_WITH_NODE -> "强智教务"
        TYPE_QZ_APP -> "强智移动教务"
        TYPE_QZ_IEAS -> "强智教务（iEAS 网络版）"
        TYPE_UCAS -> "国科大选课系统"
        TYPE_BJTU -> "北京交通大学"
        TYPE_YETHAN -> "西南交通大学 (逐专平台)"
        TYPE_ZF, TYPE_ZF_1, TYPE_ZF_NEW -> "正方教务"
        TYPE_URP, TYPE_URP_NEW -> "URP 教务"
        TYPE_CF -> "青果教务"
        TYPE_CF_NEW -> "青果教务（新版）"
        TYPE_PKU -> "北京大学"
        TYPE_BNUZ -> "北师珠"
        TYPE_KINGO_NEW -> "新青果/金智教务"
        TYPE_JZ -> "金智教务（WakeUp 兼容）"
        TYPE_SOUTH_SOFT -> "南软研究生教务"
        TYPE_CHAOXING_LEGACY -> "超星教务（旧版）"
        TYPE_SHUWEI -> "数维教务"
        TYPE_SUDA_POST -> "苏大教务"
        TYPE_CUMTB -> "矿大 EAMS5"
        TYPE_XJU_POST -> "西交/新疆大学教务"
        TYPE_WISEDU -> "金智教务（直连）"
        TYPE_CQU -> "重庆大学门户"
        TYPE_CHAOXING -> "超星综合教务"
        TYPE_CHAOXING_KB -> "超星课表分享"
        TYPE_BOYA_PP -> "博雅研究生平台"
        TYPE_HNUST -> "湖南科大教务"
        TYPE_HNIU -> "湖南信息职业技术学院"
        TYPE_EAMS5 -> "合工大教务 (EAMS5)"
        TYPE_CLASSIC_EAMS -> "金智教务（经典 EAMS）"
        TYPE_KUST -> "昆明理工大学门户"
        TYPE_NUIT -> "广东东软学院教务"
        TYPE_SEU -> "东南大学"
        TYPE_ZJU -> "浙江大学"
        TYPE_USTC -> "中国科学技术大学"
        TYPE_SCU -> "四川大学"
        TYPE_NEU -> "东北大学"
        TYPE_WHUT -> "武汉理工大学"
        TYPE_LOGIN -> "特殊登录（v1 暂不支持）"
        TYPE_HELP -> "如何选择教务类型"
        TYPE_MAINTAIN -> "维护中"
        else -> type ?: ""
    }

    fun category(type: String?): String = when (type) {
        TYPE_QZ, TYPE_QZ_OLD, TYPE_QZ_CRAZY, TYPE_QZ_BR, TYPE_QZ_WITH_NODE, TYPE_QZ_APP -> "qz"
        TYPE_QZ_IEAS -> "qz"
        TYPE_UCAS -> "other"
        TYPE_ZF, TYPE_ZF_1, TYPE_ZF_NEW -> "zf"
        TYPE_URP, TYPE_URP_NEW -> "urp"
        TYPE_KINGO_NEW, TYPE_JZ, TYPE_SOUTH_SOFT, TYPE_CHAOXING_LEGACY,
        TYPE_SHUWEI, TYPE_SUDA_POST, TYPE_CUMTB, TYPE_XJU_POST -> "other"
        TYPE_WISEDU -> "wisedu"
        TYPE_CQU -> "cqu"
        TYPE_CHAOXING -> "chaoxing"
        TYPE_CHAOXING_KB -> "chaoxing"
        TYPE_BOYA_PP -> "other"
        TYPE_EAMS5 -> "eams5"
        TYPE_CLASSIC_EAMS, TYPE_KUST, TYPE_NUIT -> "other"
        TYPE_SEU, TYPE_ZJU, TYPE_USTC, TYPE_SCU, TYPE_NEU, TYPE_WHUT -> "other"
        TYPE_BJTU -> "other"
        TYPE_YETHAN -> "other"
        TYPE_HNUST, TYPE_HNIU -> "hnust"
        TYPE_CF, TYPE_CF_NEW -> "cf"
        TYPE_PKU, TYPE_BNUZ -> "other"
        else -> "other"
    }

    fun sourceDisplayName(school: JwSchoolInfo): String =
        if (school.sortKey.isBlank()) {
            displayName(school.type).takeIf { it.isNotBlank() && it != school.type } ?: school.name
        } else {
            school.name
        }
}
