package fr.diabetcare.confident.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Phrase secrète de la base SQLCipher : 32 octets aléatoires, stockés chiffrés
 * (AES-GCM) par une clé non exportable de l'Android Keystore.
 */
class DatabaseKeyManager(private val context: Context) {

    fun passphrase(): ByteArray {
        val file = keyFile()
        if (file.exists()) return decrypt(file.readBytes())
        val passphrase = ByteArray(PASSPHRASE_SIZE).also { SecureRandom().nextBytes(it) }
        file.writeBytes(encrypt(passphrase))
        return passphrase
    }

    /** Détruit la phrase secrète et la clé Keystore : la base devient définitivement illisible. */
    fun supprimer() {
        keyFile().delete()
        keyStore().deleteEntry(ALIAS)
    }

    private fun keyFile() = File(context.noBackupFilesDir, KEY_FILE)

    private fun encrypt(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return cipher.iv + cipher.doFinal(data)
    }

    private fun decrypt(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val iv = data.copyOfRange(0, IV_SIZE)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE)
    }

    private fun secretKey(): SecretKey =
        keyStore().getKey(ALIAS, null) as? SecretKey ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply {
                init(
                    KeyGenParameterSpec.Builder(
                        ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build(),
                )
            }
            .generateKey()

    private fun keyStore() = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "diabetcare_db_key"
        const val KEY_FILE = "db.key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PASSPHRASE_SIZE = 32
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
