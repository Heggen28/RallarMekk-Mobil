package no.trm.mobil.core

import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeyManagerTest {

    private class InMemoryKeyStorage : KeyStorage {
        var enc: ByteArray? = null
        var pub: String? = null

        override fun readEncryptedPrivateKey(): ByteArray? = enc?.copyOf()
        override fun writeEncryptedPrivateKey(data: ByteArray) {
            enc = data.copyOf()
        }
        override fun readPublicKey(): String? = pub
        override fun writePublicKey(openSshPubKey: String) {
            pub = openSshPubKey
        }
        override fun clear() {
            enc = null
            pub = null
        }
    }

    private class JvmAesGcmCipher(private val secretKey: SecretKey) : MasterCipher {
        private val rng = SecureRandom()

        override fun encrypt(plain: ByteArray): ByteArray {
            val iv = ByteArray(12).also { rng.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            val ct = cipher.doFinal(plain)
            return iv + ct
        }

        override fun decrypt(blob: ByteArray): ByteArray {
            require(blob.size > 12) { "Ugyldig kryptert blokk" }
            val iv = blob.copyOfRange(0, 12)
            val ct = blob.copyOfRange(12, blob.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            return cipher.doFinal(ct)
        }
    }

    private fun generateAesKey(): SecretKey {
        val kg = KeyGenerator.getInstance("AES")
        kg.init(256)
        return kg.generateKey()
    }

    @Test
    fun generatesEd25519KeypairAndPersistsAcrossRestarts() {
        val storage = InMemoryKeyStorage()
        val cipher = JvmAesGcmCipher(generateAesKey())

        val km1 = KeyManager(storage, cipher)
        val id1 = km1.getOrCreateIdentity()
        assertTrue(id1.publicKeyOpenSsh.startsWith("ssh-ed25519 AAAA"))
        assertTrue(Regex("^02:4c:[0-9a-f]{2}(:[0-9a-f]{2}){3}$").matches(id1.virtualMac))

        val priv1 = km1.loadDecryptedPrivateKey()
        val privText = String(priv1, StandardCharsets.UTF_8)
        assertTrue(privText.contains("OPENSSH PRIVATE KEY"))

        // Verifiser at JSch faktisk kan laste inn generert Ed25519-nøkkelpar
        val jsch = JSch()
        val loaded = KeyPair.load(jsch, priv1, id1.publicKeyOpenSsh.toByteArray(StandardCharsets.UTF_8))
        assertEquals(KeyPair.ED25519, loaded.keyType)
        loaded.dispose()

        // Ny KeyManager-instans med samme storage + cipher skal gi identisk nøkkel og MAC
        val km2 = KeyManager(storage, cipher)
        val id2 = km2.getOrCreateIdentity()
        assertEquals(id1, id2)
        assertArrayEquals(priv1, km2.loadDecryptedPrivateKey())
    }

    @Test
    fun rejectsTamperedEncryptedPrivateKey() {
        val storage = InMemoryKeyStorage()
        val cipher = JvmAesGcmCipher(generateAesKey())
        val km = KeyManager(storage, cipher)
        km.getOrCreateIdentity()

        val tampered = storage.enc!!.copyOf()
        tampered[tampered.size - 1] = (tampered[tampered.size - 1].toInt() xor 0xFF).toByte()
        storage.enc = tampered

        try {
            km.getOrCreateIdentity()
            fail("Forventet AEAD/GeneralSecurityException ved manipulert ciphertext")
        } catch (_: GeneralSecurityException) {
            // OK
        }
    }

    @Test
    fun derivesDeterministicVirtualMacStrictlyFromDecodedKeyBlob() {
        val storage = InMemoryKeyStorage()
        val cipher = JvmAesGcmCipher(generateAesKey())
        val id = KeyManager(storage, cipher).getOrCreateIdentity()

        val parts = id.publicKeyOpenSsh.split(" ")
        assertEquals(2, parts.size)
        val decodedBlob = Base64.getDecoder().decode(parts[1])
        val digest = MessageDigest.getInstance("SHA-256").digest(decodedBlob)
        val expectedMac = String.format(
            "02:4c:%02x:%02x:%02x:%02x",
            digest[0].toInt() and 0xFF,
            digest[1].toInt() and 0xFF,
            digest[2].toInt() and 0xFF,
            digest[3].toInt() and 0xFF
        )

        assertEquals(expectedMac, id.virtualMac)
        // Kommentar skal ikke påvirke MAC-beregningen
        assertEquals(expectedMac, KeyManager.deriveVirtualMac("${id.publicKeyOpenSsh} telefon-kommentar"))
    }

    @Test
    fun ensureSecurityProviderIsIdempotent() {
        KeyManager.ensureSecurityProvider()
        val first = java.security.Security.getProvider("BC")
        KeyManager.ensureSecurityProvider()
        val second = java.security.Security.getProvider("BC")
        assertTrue(first != null && first === second)
    }
}
