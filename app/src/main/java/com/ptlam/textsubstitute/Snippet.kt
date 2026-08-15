package com.ptlam.textsubstitute

data class Snippet(
    val id: String,
    val trigger: String,
    val expansion: String,
    val enabled: Boolean = true
)
