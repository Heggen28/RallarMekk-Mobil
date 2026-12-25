package no.trm.mobil.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class SshEndpoint(
    val host: String,
    val port: Int
) {
    init {
        require(host.isNotBlank() && !host.any { it.isWhitespace() }) {
            CoreStrings.provider.invalidEndpointHost(host)
        }
        require(port in 1..65535) {
            CoreStrings.provider.invalidEndpointPort(port)
        }
    }

    override fun toString(): String = if (host.contains(':')) "[$host]:$port" else "$host:$port"
}

enum class GrantedMode(val wireValue: String) {
    MODE_9000("9000"),
    MODE_3483_9000("3483+9000");

    val allowsSlimProto: Boolean
        get() = this == MODE_3483_9000

    companion object {
        fun fromWire(value: String): GrantedMode = when (value.trim()) {
            "9000" -> MODE_9000
            "3483+9000" -> MODE_3483_9000
            else -> throw IllegalArgumentException(CoreStrings.provider.unknownGrantedMode(value))
        }
    }
}

data class QrPayload(
    val version: Int,
    val lanHost: String,
    val lanHttpPort: Int,
    val lanSlimPort: Int,
    val lanSshPort: Int,
    val ute: List<SshEndpoint>,
    val serverKey: String,
    val serverUuid: String,
    val token: String
)

data class RegistrationResponse(
    val ok: Boolean,
    val sshUser: String?,
    val grantedMode: GrantedMode?,
    val error: String?
)

data class ServerProfile(
    val lanHost: String,
    val lanHttpPort: Int = 9000,
    val lanSlimPort: Int = 3483,
    val lanSshPort: Int = 2222,
    val ute: List<SshEndpoint> = emptyList(),
    val serverKey: String? = null,
    val serverUuid: String? = null,
    val sshUser: String? = null,
    val grantedMode: GrantedMode = GrantedMode.MODE_9000,
    val isManualLanOnly: Boolean = false
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("lanHost", lanHost)
        obj.put("lanHttpPort", lanHttpPort)
        obj.put("lanSlimPort", lanSlimPort)
        obj.put("lanSshPort", lanSshPort)
        obj.put("ute", JSONArray(ute.map { it.toString() }))
        if (serverKey != null) obj.put("serverKey", serverKey)
        if (serverUuid != null) obj.put("serverUuid", serverUuid)
        if (sshUser != null) obj.put("sshUser", sshUser)
        obj.put("grantedMode", grantedMode.wireValue)
        obj.put("isManualLanOnly", isManualLanOnly)
        return obj.toString()
    }

    companion object {
        fun fromJson(raw: String): ServerProfile {
            val obj = JSONObject(raw)
            val uteArr = obj.optJSONArray("ute") ?: JSONArray()
            val uteList = buildList {
                for (i in 0 until uteArr.length()) {
                    add(QrContract.parseEndpoint(uteArr.getString(i)))
                }
            }
            return ServerProfile(
                lanHost = QrContract.validateHost(obj.getString("lanHost")),
                lanHttpPort = QrContract.validatePort(obj.optInt("lanHttpPort", 9000), "lanHttpPort"),
                lanSlimPort = QrContract.validatePort(obj.optInt("lanSlimPort", 3483), "lanSlimPort"),
                lanSshPort = QrContract.validatePort(obj.optInt("lanSshPort", 2222), "lanSshPort"),
                ute = uteList,
                serverKey = obj.optString("serverKey", "").takeIf { it.isNotBlank() },
                serverUuid = obj.optString("serverUuid", "").takeIf { it.isNotBlank() },
                sshUser = obj.optString("sshUser", "").takeIf { it.isNotBlank() },
                grantedMode = GrantedMode.fromWire(obj.optString("grantedMode", "9000")),
                isManualLanOnly = obj.optBoolean("isManualLanOnly", false)
            )
        }
    }
}

object QrContract {
    const val REGISTER_HTTP_PATH = "/plugins/TrmMobilServer/register"
    private val HOST_REGEX = Regex("^[A-Za-z0-9._-]+$")
    private val IPV6_REGEX = Regex("^[0-9a-fA-F:]+$")

    fun parseQrJson(rawJson: String): QrPayload {
        val obj = try {
            JSONObject(rawJson.trim())
        } catch (e: JSONException) {
            throw IllegalArgumentException(CoreStrings.provider.invalidQrJsonFormat(), e)
        }

        val version = obj.optInt("v", -1)
        require(version == 1) { CoreStrings.provider.unsupportedQrVersion(version) }

        val lanHost = validateHost(obj.optString("lanHost", ""))
        val lanHttpPort = validatePort(obj.optInt("lanHttpPort", -1), "lanHttpPort")
        val lanSlimPort = validatePort(obj.optInt("lanSlimPort", -1), "lanSlimPort")
        val lanSshPort = validatePort(obj.optInt("lanSshPort", -1), "lanSshPort")

        val uteJson = obj.optJSONArray("ute")
            ?: throw IllegalArgumentException(CoreStrings.provider.missingUteListInQr())
        val uteList = ArrayList<SshEndpoint>(uteJson.length())
        for (i in 0 until uteJson.length()) {
            val item = uteJson.optString(i, "")
            if (item.isNotBlank()) {
                uteList.add(parseEndpoint(item))
            }
        }
        require(uteList.isNotEmpty()) { CoreStrings.provider.minOneValidSshAddressRequired() }

        val serverKey = KeyManager.normalizeOpenSshEd25519(obj.optString("serverKey", ""))
        val serverUuid = obj.optString("serverUuid", "").trim()
        require(serverUuid.isNotEmpty()) { CoreStrings.provider.missingServerUuidInQr() }

        val token = obj.optString("token", "").trim()
        require(token.length >= 8 && !token.any { it.isWhitespace() }) {
            CoreStrings.provider.invalidOrMissingOneTimeToken()
        }

        return QrPayload(
            version = version,
            lanHost = lanHost,
            lanHttpPort = lanHttpPort,
            lanSlimPort = lanSlimPort,
            lanSshPort = lanSshPort,
            ute = uteList,
            serverKey = serverKey,
            serverUuid = serverUuid,
            token = token
        )
    }

    fun validateIpv6Host(rawHost: String): String {
        val host = rawHost.trim().removePrefix("[").removeSuffix("]")
        require(host.isNotEmpty() && host.count { it == ':' } >= 2 && IPV6_REGEX.matches(host) && !host.contains(":::")) {
            CoreStrings.provider.invalidIpv6Address(rawHost)
        }
        return host
    }

    fun validateHost(rawHost: String, allowIpv6: Boolean = true): String {
        val trimmed = rawHost.trim()
        if (trimmed.contains(':')) {
            require(allowIpv6) {
                CoreStrings.provider.invalidHostOrIpv4(rawHost)
            }
            return validateIpv6Host(trimmed)
        }
        require(trimmed.isNotEmpty() && HOST_REGEX.matches(trimmed)) {
            CoreStrings.provider.invalidHostOrIp(rawHost)
        }
        return trimmed
    }

    fun validatePort(port: Int, fieldName: String): Int {
        require(port in 1..65535) { CoreStrings.provider.invalidPortForField(fieldName, port) }
        return port
    }

    fun parseEndpoint(raw: String): SshEndpoint {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { CoreStrings.provider.emptySshEndpoint() }
        val host: String
        val portStr: String
        val validatedHost: String
        if (trimmed.startsWith("[")) {
            val closeIdx = trimmed.indexOf("]:")
            require(closeIdx > 1) { CoreStrings.provider.invalidIpv6Endpoint(raw) }
            host = trimmed.substring(1, closeIdx)
            portStr = trimmed.substring(closeIdx + 2)
            validatedHost = validateIpv6Host(host)
        } else {
            val colonIdx = trimmed.lastIndexOf(':')
            require(colonIdx > 0 && colonIdx < trimmed.length - 1) {
                CoreStrings.provider.endpointFormatHostPort(raw)
            }
            host = trimmed.substring(0, colonIdx)
            portStr = trimmed.substring(colonIdx + 1)
            require(!host.contains(':')) { CoreStrings.provider.ipv6MustUseBrackets(raw) }
            validatedHost = validateHost(host, allowIpv6 = false)
        }
        val port = portStr.toIntOrNull()
            ?: throw IllegalArgumentException(CoreStrings.provider.invalidPortNumberInEndpoint(raw))
        return SshEndpoint(validatedHost, validatePort(port, "ute.port"))
    }

    fun buildRegisterJsonRpc(
        token: String,
        publicKey: String,
        mac: String,
        deviceName: String
    ): String {
        val safeName = deviceName.trim().ifEmpty { "Android" }.replace(Regex("[\\r\\n]"), " ")
        val cmd = JSONArray()
            .put("trm")
            .put("hjem_registrer")
            .put("token:$token")
            .put("pubkey:$publicKey")
            .put("mac:$mac")
            .put("name:$safeName")
        val params = JSONArray()
            .put("")
            .put(cmd)
        return JSONObject()
            .put("id", 1)
            .put("method", "slim.request")
            .put("params", params)
            .toString()
    }

    fun parseRegisterResponse(rawJson: String): RegistrationResponse {
        val root = try {
            JSONObject(rawJson)
        } catch (e: JSONException) {
            return RegistrationResponse(
                false,
                null,
                null,
                CoreStrings.provider.invalidJsonResponseFromServer(e.message.orEmpty())
            )
        }
        if (root.has("error") && !root.isNull("error")) {
            val errObj = root.opt("error")
            return RegistrationResponse(false, null, null, CoreStrings.provider.jsonRpcError(errObj.toString()))
        }
        val result = root.optJSONObject("result")
            ?: return RegistrationResponse(false, null, null, CoreStrings.provider.missingResultInRegisterResponse())

        val okVal = result.optInt("ok", 0) == 1 || result.optBoolean("ok", false)
        if (!okVal) {
            val err = result.optString("error", CoreStrings.provider.registrationRejectedByServer())
            return RegistrationResponse(false, null, null, err)
        }

        val sshUser = result.optString("sshUser", "").trim()
        val modeStr = result.optString("grantedMode", "").trim()
        if (sshUser.isEmpty() || modeStr.isEmpty()) {
            return RegistrationResponse(false, null, null, CoreStrings.provider.incompleteRegisterResponse())
        }
        val grantedMode = try {
            GrantedMode.fromWire(modeStr)
        } catch (e: IllegalArgumentException) {
            return RegistrationResponse(false, null, null, e.message)
        }
        return RegistrationResponse(true, sshUser, grantedMode, null)
    }

    fun buildServerUuidJsonRpc(): String {
        val cmd = JSONArray().put("pref").put("server_uuid").put("?")
        val params = JSONArray().put("").put(cmd)
        return JSONObject()
            .put("id", 1)
            .put("method", "slim.request")
            .put("params", params)
            .toString()
    }

    fun parseServerUuidResponse(rawJson: String): String? {
        return try {
            val root = JSONObject(rawJson)
            val result = root.optJSONObject("result") ?: return null
            val uuid = result.optString("_p2", "").trim()
            uuid.takeIf { it.isNotEmpty() }
        } catch (_: JSONException) {
            null
        }
    }
}
