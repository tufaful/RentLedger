package com.example

import android.app.Application
import com.example.di.RentLedgerContainer

class RentLedgerApplication : Application() {

    lateinit var container: RentLedgerContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = RentLedgerContainer(this)
    }
}
