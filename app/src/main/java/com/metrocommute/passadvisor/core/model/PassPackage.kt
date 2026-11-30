package com.metrocommute.passadvisor.core.model

/** 上海轨道交通计次票四档套餐（2026-12-01 起）。 */
enum class PassPackage(val rides: Int, val priceCents: Int) {
    RIDES_35(35, 19_000),
    RIDES_45(45, 21_000),
    RIDES_60(60, 27_000),
    RIDES_90(90, 39_000),
    ;

    /** 单次折合价，单位分。仅用于展示与比较，不参与金额累计。 */
    val perRideCents: Int
        get() = (priceCents + rides / 2) / rides

    companion object {
        fun fromRides(rides: Int?): PassPackage? = entries.firstOrNull { it.rides == rides }
    }
}