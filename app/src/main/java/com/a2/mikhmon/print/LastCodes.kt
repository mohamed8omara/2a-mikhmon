package com.a2.mikhmon.print

/** Codes from the last generation, so the thermal screen prints what was just made. */
object LastCodes {
    var codes: List<String> = listOf("Y4CVWREY")
    fun peek(): String = codes.firstOrNull() ?: "Y4CVWREY"
}
