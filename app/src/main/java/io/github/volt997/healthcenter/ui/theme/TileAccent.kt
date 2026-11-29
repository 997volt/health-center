package io.github.volt997.healthcenter.ui.theme

import androidx.compose.ui.graphics.Color

enum class TileAccent {
    Indigo,
    Teal,
    Coral,
    Amber,
    Sky,
}

val TileAccent.color: Color
    get() = when (this) {
        TileAccent.Indigo -> Indigo
        TileAccent.Teal -> Teal
        TileAccent.Coral -> Coral
        TileAccent.Amber -> Amber
        TileAccent.Sky -> Sky
    }

val TileAccent.onColor: Color
    get() = when (this) {
        TileAccent.Indigo -> Color.White
        TileAccent.Teal, TileAccent.Coral, TileAccent.Amber, TileAccent.Sky -> Ink
    }
