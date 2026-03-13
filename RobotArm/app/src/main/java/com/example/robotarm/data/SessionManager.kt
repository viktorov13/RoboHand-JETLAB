package com.example.robotarm.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object SessionManager {
    private const val PREF_NAME = "RoboHandAuth"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"

    private const val KEY_USER_UUID = "user_id"
    private const val KEY_EMAIL = "email"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_USER_SURNAME = "user_surname"
    private const val KEY_AUTH_TOKEN = "auth_token"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun saveAuthToken(
        context: Context,
        uuid: String,
        email: String,
        name: String,
        surname: String,
        token: String?
    ) {
        getPrefs(context).edit {
            putBoolean(KEY_IS_LOGGED_IN, true)
            putString(KEY_USER_UUID, uuid)
            putString(KEY_EMAIL, email)
            putString(KEY_USER_NAME, name)
            putString(KEY_USER_SURNAME, surname)
            putString(KEY_AUTH_TOKEN, token)
        }
    }

    fun updateProfile(context: Context, email: String, name: String, surname: String) {
        getPrefs(context).edit {
            putString(KEY_EMAIL, email)
            putString(KEY_USER_NAME, name)
            putString(KEY_USER_SURNAME, surname)
        }
    }

    fun clearAuth(context: Context) {
        getPrefs(context).edit {
            clear()
        }
    }

    fun isLoggedIn(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_IS_LOGGED_IN, false)
    }

    fun getUserUUID(context: Context): String? {
        return getPrefs(context).getString(KEY_USER_UUID, null)
    }

    fun getToken(context: Context): String? {
        return getPrefs(context).getString(KEY_AUTH_TOKEN, null)
    }

    fun getUserEmail(context: Context): String? {
        return getPrefs(context).getString(KEY_EMAIL, null)
    }

    fun getUserName(context: Context): String {
        return getPrefs(context).getString(KEY_USER_NAME, "Пользователь") ?: "Пользователь"
    }

    fun getUserSurname(context: Context): String {
        return getPrefs(context).getString(KEY_USER_SURNAME, "") ?: ""
    }

    fun getUserFullName(context: Context): String {
        return listOf(getUserName(context), getUserSurname(context))
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Пользователь" }
    }
}
