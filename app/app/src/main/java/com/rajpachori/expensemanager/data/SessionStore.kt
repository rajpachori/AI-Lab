package com.rajpachori.expensemanager.data

import android.content.SharedPreferences

/**
 * Local signed-in flag. This build has no real token (D13): the OTP is fixed and the
 * server is deferred, so the session is just "this install completed login once".
 * It is cleared only by an explicit sign-out.
 */
interface SessionStore {
    val isSignedIn: Boolean
    fun signIn()
    fun signOut()
}

class PreferencesSessionStore(
    private val preferences: SharedPreferences,
) : SessionStore {

    override val isSignedIn: Boolean
        get() = preferences.getBoolean(KeySignedIn, false)

    override fun signIn() {
        preferences.edit().putBoolean(KeySignedIn, true).apply()
    }

    override fun signOut() {
        preferences.edit().putBoolean(KeySignedIn, false).apply()
    }

    companion object {
        const val KeySignedIn = "signed_in"
    }
}
