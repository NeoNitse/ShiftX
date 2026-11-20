package com.sv.shiftxo.domain.model

enum class Player {
    X,
    O;

    fun opponent(): Player = when (this) {
        X -> O
        O -> X
    }
}
