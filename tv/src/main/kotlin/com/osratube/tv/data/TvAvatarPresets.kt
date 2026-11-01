package com.osratube.tv.data

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.osratube.tv.R

private const val AVATAR_TOKEN_PREFIX = "tv-avatar:"

data class TvAvatarPreset(
    val id: String,
    val label: String,
    @DrawableRes val drawableRes: Int,
    val background: Color,
) {
    val token: String
        get() = AVATAR_TOKEN_PREFIX + id
}

object TvAvatarPresets {
    val list = listOf(
        TvAvatarPreset("fox", "Fox", R.drawable.tv_avatar_fox, Color(0xFF5A3528)),
        TvAvatarPreset("cat", "Cat", R.drawable.tv_avatar_cat, Color(0xFF34434C)),
        TvAvatarPreset("koala", "Koala", R.drawable.tv_avatar_koala, Color(0xFF3A464A)),
        TvAvatarPreset("bear", "Bear", R.drawable.tv_avatar_bear, Color(0xFF4A382C)),
        TvAvatarPreset("dog", "Dog", R.drawable.tv_avatar_dog, Color(0xFF4D3B2B)),
        TvAvatarPreset("rabbit", "Rabbit", R.drawable.tv_avatar_rabbit, Color(0xFF4A4554)),
        TvAvatarPreset("lion", "Lion", R.drawable.tv_avatar_lion, Color(0xFF574323)),
        TvAvatarPreset("panda", "Panda", R.drawable.tv_avatar_panda, Color(0xFF344349)),
        TvAvatarPreset("elephant", "Elephant", R.drawable.tv_avatar_elephant, Color(0xFF334A57)),
        TvAvatarPreset("mouse", "Mouse", R.drawable.tv_avatar_mouse, Color(0xFF454252)),
        TvAvatarPreset("owl", "Owl", R.drawable.tv_avatar_owl, Color(0xFF463B57)),
        TvAvatarPreset("penguin", "Penguin", R.drawable.tv_avatar_penguin, Color(0xFF29343B)),
    )

    val default: TvAvatarPreset = list.first()
    val defaultToken: String
        get() = default.token

    fun fromToken(token: String?): TvAvatarPreset? {
        if (token == null || !token.startsWith(AVATAR_TOKEN_PREFIX)) return null
        val id = token.removePrefix(AVATAR_TOKEN_PREFIX)
        return list.firstOrNull { it.id == id }
    }
}
