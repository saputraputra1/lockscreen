package com.nokos.xyrus.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object FileEncryptionUtil {

    private const val KEYSTORE_ALIAS = "locscreen_file_key"
    private const val GCM_TAG_LENGTH = 128

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)
        val existing = keyStore.getEntry(KEYSTORE_ALIAS, null)
        if (existing is KeyStore.SecretKeyEntry) return existing.secretKey

        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encryptFile(inputFile: File, outputFile: File): Boolean {
        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv

            val inputBytes = inputFile.readBytes()
            val encryptedBytes = cipher.doFinal(inputBytes)

            outputFile.outputStream().use { out ->
                out.write(iv.size)
                out.write(iv)
                out.write(encryptedBytes)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun decryptFile(encryptedFile: File, outputFile: File): Boolean {
        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")

            val encryptedBytes = encryptedFile.readBytes()
            var offset = 0
            val ivSize = encryptedBytes[offset].toInt()
            offset++
            val iv = encryptedBytes.copyOfRange(offset, offset + ivSize)
            offset += ivSize
            val ciphertext = encryptedBytes.copyOfRange(offset, encryptedBytes.size)

            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH, iv))
            val decryptedBytes = cipher.doFinal(ciphertext)

            outputFile.outputStream().use { out ->
                out.write(decryptedBytes)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun encryptBytes(data: ByteArray): Pair<ByteArray, ByteArray>? {
        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            Pair(cipher.iv, cipher.doFinal(data))
        } catch (e: Exception) {
            null
        }
    }

    fun decryptBytes(iv: ByteArray, encryptedData: ByteArray): ByteArray? {
        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH, iv))
            cipher.doFinal(encryptedData)
        } catch (e: Exception) {
            null
        }
    }
}
