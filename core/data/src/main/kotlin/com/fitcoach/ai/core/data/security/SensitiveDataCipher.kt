package com.fitcoach.ai.core.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/** Chiffrement des champs sensibles (données de santé) avant stockage. */
interface SensitiveDataCipher {
    fun encrypt(plainText: String): String

    /** Retourne null si le texte ne peut pas être déchiffré (clé supprimée, données corrompues). */
    fun decrypt(cipherText: String): String?

    /** Détruit la clé : les données chiffrées existantes deviennent illisibles. */
    fun destroyKey()
}

/**
 * AES-256-GCM. Format stocké : Base64( IV(12 octets) || texte chiffré + tag ).
 * La gestion de la clé est déléguée à [keyProvider] pour pouvoir tester l'algorithme sur JVM.
 */
open class AesGcmCipher(
    private val keyProvider: () -> SecretKey,
    private val keyDestroyer: () -> Unit = {},
) : SensitiveDataCipher {

    override fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipher.iv + encrypted)
    }

    override fun decrypt(cipherText: String): String? = runCatching {
        val bytes = Base64.getDecoder().decode(cipherText)
        require(bytes.size > IV_SIZE)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_SIZE))
        String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE), Charsets.UTF_8)
    }.getOrNull()

    override fun destroyKey() = keyDestroyer()

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}

/** Clé non exportable conservée dans l'Android Keystore (matériel sécurisé si disponible). */
@Singleton
class KeystoreSensitiveDataCipher @Inject constructor() : AesGcmCipher(
    keyProvider = ::getOrCreateKey,
    keyDestroyer = { keyStore().deleteEntry(KEY_ALIAS) },
) {
    companion object {
        private const val KEY_ALIAS = "fitcoach_sensitive_data_v1"
        private const val PROVIDER = "AndroidKeyStore"

        private fun keyStore(): KeyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }

        private fun getOrCreateKey(): SecretKey {
            (keyStore().getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
            generator.init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            return generator.generateKey()
        }
    }
}
