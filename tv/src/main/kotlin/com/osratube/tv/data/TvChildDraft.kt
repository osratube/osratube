package com.osratube.tv.data

import com.osratube.data.entity.ChildGender

data class TvChildDraft(
    val name: String = "",
    val gender: ChildGender = ChildGender.BOY,
    val avatarToken: String? = null,
    val passwordEnabled: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
)
