package com.sv.shiftxo.domain.model

data class CpuMove(
    val fromIndex: Int?,
    val toIndex: Int,
) {
    init {
        require(fromIndex == null || fromIndex in 0 until GameState.BOARD_SIZE) {
            "fromIndex must be null or in 0..${GameState.BOARD_SIZE - 1}, got $fromIndex."
        }
        require(toIndex in 0 until GameState.BOARD_SIZE) {
            "toIndex must be in 0..${GameState.BOARD_SIZE - 1}, got $toIndex."
        }
        require(fromIndex != toIndex) {
            "fromIndex and toIndex must be different, both were $toIndex."
        }
    }
}
