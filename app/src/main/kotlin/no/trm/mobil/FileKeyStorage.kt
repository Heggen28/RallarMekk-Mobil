package no.trm.mobil

import no.trm.mobil.core.KeyStorage
import java.io.File
import java.nio.charset.StandardCharsets

class FileKeyStorage(private val dir: File) : KeyStorage {
    private val encFile = File(dir, "trm_ed25519.enc")
    private val pubFile = File(dir, "trm_ed25519.pub")

    init {
        if (!dir.exists()) {
            dir.mkdirs()
        }
    }

    override fun readEncryptedPrivateKey(): ByteArray? {
        return if (encFile.exists()) encFile.readBytes() else null
    }

    override fun writeEncryptedPrivateKey(data: ByteArray) {
        writeAtomic(encFile, data)
    }

    override fun readPublicKey(): String? {
        return if (pubFile.exists()) pubFile.readText(StandardCharsets.UTF_8) else null
    }

    override fun writePublicKey(openSshPubKey: String) {
        writeAtomic(pubFile, openSshPubKey.toByteArray(StandardCharsets.UTF_8))
    }

    override fun clear() {
        if (encFile.exists()) encFile.delete()
        if (pubFile.exists()) pubFile.delete()
    }

    private fun writeAtomic(target: File, bytes: ByteArray) {
        val tmp = File(dir, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (target.exists()) {
            target.delete()
        }
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
    }
}
