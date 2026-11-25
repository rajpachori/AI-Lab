package com.rajpachori.expensemanager

import android.app.Application
import com.rajpachori.expensemanager.data.AppGraph

class ExpenseManagerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }
}
