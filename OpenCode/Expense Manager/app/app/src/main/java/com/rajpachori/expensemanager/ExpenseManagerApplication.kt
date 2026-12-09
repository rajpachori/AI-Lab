package com.rajpachori.expensemanager

import android.app.Application

/**
 * The composition root is initialised from the first screen so a large snapshot never
 * blocks the first frame with a white window. See MainActivity.
 */
class ExpenseManagerApplication : Application()
