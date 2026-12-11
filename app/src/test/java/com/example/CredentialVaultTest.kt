package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthState
import com.example.data.auth.CredentialVault
import com.example.data.auth.SecurePreferencesFactory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CredentialVaultTest {
    @Test
    fun `unavailable secure storage stays guest and never uses legacy plaintext preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val legacyName = "${CredentialVault.PREFS_NAME}_fallback"
        context.deleteSharedPreferences(legacyName)
        context.getSharedPreferences(legacyName, Context.MODE_PRIVATE)
            .edit()
            .putString("u", "legacy-user")
            .putString("p", "legacy-plaintext-password")
            .commit()
        val legacyFile = File(context.applicationInfo.dataDir, "shared_prefs/$legacyName.xml")
        assertTrue(legacyFile.exists())

        val vault = CredentialVault(context, SecurePreferencesFactory {
            throw IllegalStateException("Android Keystore is unavailable")
        })

        assertTrue(vault.authState.value == AuthState.Guest)
        assertNull(vault.getBasicAuthHeader())
        assertFalse(legacyFile.exists())
        assertThrows(IllegalStateException::class.java) {
            vault.saveCredentials("new-user", "new-password")
        }
        assertNull(vault.getBasicAuthHeader())
    }

}
