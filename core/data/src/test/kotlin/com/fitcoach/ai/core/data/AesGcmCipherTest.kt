package com.fitcoach.ai.core.data

import com.fitcoach.ai.core.data.security.AesGcmCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import javax.crypto.KeyGenerator

/** Vérifie l'algorithme (AES-256-GCM) avec une clé JCE ; en production la clé vient de l'Android Keystore. */
class AesGcmCipherTest {
    private fun newKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val key = newKey()
    private val cipher = AesGcmCipher({ key })

    @Test
    fun aller_retour() {
        val secret = "Genou droit opéré en 2021 — éviter les sauts"
        val encrypted = cipher.encrypt(secret)
        assertFalse(encrypted.contains("Genou"))
        assertEquals(secret, cipher.decrypt(encrypted))
    }

    @Test
    fun iv_aleatoire_deux_chiffrements_differents() {
        assertNotEquals(cipher.encrypt("abc"), cipher.encrypt("abc"))
    }

    @Test
    fun mauvaise_cle_ou_donnees_alterees_retournent_null() {
        val encrypted = cipher.encrypt("abc")
        assertNull(AesGcmCipher({ newKey() }).decrypt(encrypted))
        val tampered = encrypted.dropLast(4) + "AAAA"
        assertNull(cipher.decrypt(tampered))
        assertNull(cipher.decrypt("pas du base64 !"))
    }
}
