package com.sv.shiftxo.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sv.shiftxo.data.local.ShiftDataStoreRepository
import com.sv.shiftxo.data.remote.FirebaseRoomRepository

class GameViewModelFactory(
    private val context: Context,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GameViewModel::class.java)) {
            val appContext = context.applicationContext
            val repository = ShiftDataStoreRepository(appContext)
            val onlineRepository = FirebaseRoomRepository(appContext)
            return GameViewModel(
                repository = repository,
                onlineRepository = onlineRepository,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
