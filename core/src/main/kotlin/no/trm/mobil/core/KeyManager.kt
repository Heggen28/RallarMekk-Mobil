package no.trm.mobil.core

import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Security
import java.util.Base64
import java.util.Locale

interface MasterCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(blob: ByteArray): ByteArray
}

interface KeyStorage {
    fun readEncryptedPrivateKey(): ByteArray?
    fun writeEncryptedPrivateKey(data: ByteArray)
    fun readPublicKey(): String?
    fun writePublicKey(openSshPubKey: String)
    fun clear()
}

data class KeyIdentity(
    val publicKeyOpenSsh: String,
    val virtualMac: String
)

class KeyManager(
    private val storage: KeyStorage,
    private val cipher: MasterCipher
) {
    init {
        ensureSecurityProvider()
    }

    @Synchronized
    fun getOrCreateIdentity(): KeyIdentity {
        val existingEnc = storage.readEncryptedPrivateKey()
        val existingPub = storage.readPublicKey()

        if (existingEnc != null || existingPub != null) {
            if (existingEnc == null || existingPub == null) {
                throw IllegalStateException(CoreStrings.provider.keyStoreIncomplete())
            }
            // Verifiser integritet / dekryptering ved lasting (kaster exception ved manipulering)
            val decrypted = cipher.decrypt(existingEnc)
            decrypted.fill(0)
            val normalizedPub = normalizeOpenSshEd25519(existingPub)
            return KeyIdentity(
                publicKeyOpenSsh = normalizedPub,
                virtualMac = deriveVirtualMac(normalizedPub)
            )
        }

        val jsch = JSch()
        val keyPair = KeyPair.genKeyPair(jsch, KeyPair.ED25519)
        try {
            val privBytes = encodeOpenSshV1PrivateKey(keyPair)

            val pubOut = ByteArrayOutputStream()
            keyPair.writePublicKey(pubOut, "")
            val rawPub = String(pubOut.toByteArray(), StandardCharsets.UTF_8)
            val normalizedPub = normalizeOpenSshEd25519(rawPub)

            val encryptedPriv = cipher.encrypt(privBytes)
            privBytes.fill(0)

            storage.writeEncryptedPrivateKey(encryptedPriv)
            storage.writePublicKey(normalizedPub)

            return KeyIdentity(
                publicKeyOpenSsh = normalizedPub,
                virtualMac = deriveVirtualMac(normalizedPub)
            )
        } finally {
            keyPair.dispose()
        }
    }

    @Synchronized
    fun loadDecryptedPrivateKey(): ByteArray {
        val enc = storage.readEncryptedPrivateKey()
            ?: throw IllegalStateException(CoreStrings.provider.noSavedPrivateKey())
        return cipher.decrypt(enc)
    }

    @Synchronized
    fun resetKeys() {
        storage.clear()
    }

    companion object {
        private val OPENSSH_ED25519_REGEX = Regex("^ssh-ed25519 [A-Za-z0-9+/=]{20,128}$")
        private val OPENSSH_V1_MAGIC = "openssh-key-v1\u0000".toByteArray(StandardCharsets.US_ASCII)

        private fun encodeOpenSshV1PrivateKey(keyPair: KeyPair): ByteArray {
            val agentData = keyPair.forSSHAgent()
            val dis = DataInputStream(ByteArrayInputStream(agentData))
            val keyType = readSshString(dis)
            val pubArray = readSshString(dis)
            val prvPlusPub = readSshString(dis)
            agentData.fill(0)

            val checkInt = SecureRandom().nextInt()
            val privSectionOut = ByteArrayOutputStream()
            DataOutputStream(privSectionOut).use { dos ->
                dos.writeInt(checkInt)
                dos.writeInt(checkInt)
                writeSshString(dos, keyType)
                writeSshString(dos, pubArray)
                writeSshString(dos, prvPlusPub)
                writeSshString(dos, ByteArray(0))
                var pad = 1
                while (privSectionOut.size() % 8 != 0) {
                    dos.writeByte(pad++)
                }
            }
            val privSection = privSectionOut.toByteArray()
            prvPlusPub.fill(0)

            val outerOut = ByteArrayOutputStream()
            DataOutputStream(outerOut).use { dos ->
                dos.write(OPENSSH_V1_MAGIC)
                writeSshString(dos, "none".toByteArray(StandardCharsets.US_ASCII))
                writeSshString(dos, "none".toByteArray(StandardCharsets.US_ASCII))
                writeSshString(dos, ByteArray(0))
                dos.writeInt(1)
                writeSshString(dos, keyPair.publicKeyBlob)
                writeSshString(dos, privSection)
            }
            privSection.fill(0)

            val outerBytes = outerOut.toByteArray()
            val b64 = Base64.getMimeEncoder(70, byteArrayOf('\n'.code.toByte()))
                .encodeToString(outerBytes)
            outerBytes.fill(0)

            val header = "-----BEGIN " + "OPENSSH PRIVATE KEY-----\n"
            val footer = "\n-----END " + "OPENSSH PRIVATE KEY-----\n"
            return (header + b64 + footer).toByteArray(StandardCharsets.UTF_8)
        }

        private fun readSshString(dis: DataInputStream): ByteArray {
            val len = dis.readInt()
            require(len in 0..65536) { CoreStrings.provider.invalidSshStringLength(len) }
            return ByteArray(len).also { dis.readFully(it) }
        }

        private fun writeSshString(dos: DataOutputStream, bytes: ByteArray) {
            dos.writeInt(bytes.size)
            dos.write(bytes)
        }

        @Synchronized
        fun ensureSecurityProvider() {
            val existing = Security.getProvider("BC")
            if (existing != null && existing.javaClass == BouncyCastleProvider::class.java) {
                return
            }
            Security.removeProvider("BC")
            Security.addProvider(BouncyCastleProvider())
        }

        fun normalizeOpenSshEd25519(rawPublicKey: String): String {
            val tokens = rawPublicKey.trim().split(Regex("\\s+"))
            require(tokens.size >= 2 && tokens[0] == "ssh-ed25519") {
                CoreStrings.provider.invalidOpenSshEd25519PublicKey()
            }
            val normalized = "${tokens[0]} ${tokens[1]}"
            require(OPENSSH_ED25519_REGEX.matches(normalized)) {
                CoreStrings.provider.ed25519PublicKeyFormatInvalid()
            }
            decodeKeyBlob(normalized)
            return normalized
        }

        fun decodeKeyBlob(openSshPublicKey: String): Pair<String, ByteArray> {
            val tokens = openSshPublicKey.trim().split(Regex("\\s+"))
            require(tokens.size >= 2) { CoreStrings.provider.missingKeyTypeOrBase64Blob() }
            val keyType = tokens[0]
            val blob = try {
                Base64.getDecoder().decode(tokens[1])
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException(CoreStrings.provider.invalidBase64InPublicKey(), e)
            }
            require(blob.isNotEmpty()) { CoreStrings.provider.emptyKeyBlob() }
            return keyType to blob
        }

        /**
         * Beregner deterministisk virtuell MAC (`02:4c:xx:xx:xx:xx`) strengt fra SHA-256
         * av den dekodede Base64 key-bloben (token 2 i OpenSSH-nøkkelen, uten kommentar).
         */
        fun deriveVirtualMac(openSshPublicKey: String): String {
            val (keyType, blob) = decodeKeyBlob(openSshPublicKey)
            require(keyType == "ssh-ed25519") { CoreStrings.provider.expectedSshEd25519KeyType(keyType) }
            val hash = MessageDigest.getInstance("SHA-256").digest(blob)
            return String.format(
                Locale.US,
                "02:4c:%02x:%02x:%02x:%02x",
                hash[0].toInt() and 0xFF,
                hash[1].toInt() and 0xFF,
                hash[2].toInt() and 0xFF,
                hash[3].toInt() and 0xFF
            )
        }
    }
}
