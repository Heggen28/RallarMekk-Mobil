package no.trm.mobil

import no.trm.mobil.core.ServerProfile
import java.io.File
import java.nio.charset.StandardCharsets

class ProfileStore(private val noBackupDir: File) {
    private val profileFile = File(noBackupDir, "trm_profile.json")

    @Synchronized
    fun load(): ServerProfile? {
        if (!profileFile.exists()) return null
        return try {
            ServerProfile.fromJson(profileFile.readText(StandardCharsets.UTF_8))
        } catch (_: Throwable) {
            null
        }
    }

    @Synchronized
    fun save(profile: ServerProfile) {
        if (!noBackupDir.exists()) noBackupDir.mkdirs()
        val tmp = File(noBackupDir, "trm_profile.json.tmp")
        tmp.writeText(profile.toJson(), StandardCharsets.UTF_8)
        if (profileFile.exists()) profileFile.delete()
        if (!tmp.renameTo(profileFile)) {
            profileFile.writeText(profile.toJson(), StandardCharsets.UTF_8)
            tmp.delete()
        }
    }

    @Synchronized
    fun clear() {
        if (profileFile.exists()) profileFile.delete()
    }
}
