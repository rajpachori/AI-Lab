package com.rajpachori.expensemanager.debug

import android.app.Activity
import android.os.Bundle
import android.util.Log

/**
 * Headless debug-only entry point used by the Maestro runner to seed a scenario before
 * launching the app. It finishes immediately after [FixtureSeeder.seed] completes.
 * Invoke it with `adb shell am start -W -n com.rajpachori.expensemanager/.debug.FixtureActivity`.
 */
class FixtureActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scenario = intent.getStringExtra(EXTRA_SCENARIO) ?: FixtureSeeder.SCENARIO_DEFAULT
        val seeded = FixtureSeeder.seed(applicationContext, scenario)
        Log.i(
            TAG,
            "Seeded scenario=${seeded.scenario} transactions=${seeded.transactions} accounts=${seeded.accounts}"
        )
        setResult(RESULT_OK)
        finish()
    }

    companion object {
        const val EXTRA_SCENARIO = "scenario"
        private const val TAG = "FixtureActivity"
    }
}
