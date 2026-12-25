package no.trm.mobil.core

/**
 * Pure-JVM localization contract for user-visible messages produced by `:core`.
 * Android builds replace [CoreStrings.provider] with an `R.string`-backed implementation in `TrmMobilApp`.
 */
interface CoreMessages {
    // KeyManager
    fun keyStoreIncomplete(): String
    fun noSavedPrivateKey(): String
    fun invalidSshStringLength(len: Int): String
    fun invalidOpenSshEd25519PublicKey(): String
    fun ed25519PublicKeyFormatInvalid(): String
    fun missingKeyTypeOrBase64Blob(): String
    fun invalidBase64InPublicKey(): String
    fun emptyKeyBlob(): String
    fun expectedSshEd25519KeyType(actualType: String): String

    // LocalRouter
    fun slimPortBlockedOnSshServer(): String
    fun sshDirectTcpIpFailed(targetHost: String, targetPort: Int, detail: String): String
    fun portAlreadyInUse(port: Int, loopbackHost: String): String
    fun routerDisconnected(): String

    // QrContract
    fun invalidEndpointHost(host: String): String
    fun invalidEndpointPort(port: Int): String
    fun unknownGrantedMode(value: String): String
    fun invalidQrJsonFormat(): String
    fun unsupportedQrVersion(version: Int): String
    fun missingUteListInQr(): String
    fun minOneValidSshAddressRequired(): String
    fun missingServerUuidInQr(): String
    fun invalidOrMissingOneTimeToken(): String
    fun invalidIpv6Address(rawHost: String): String
    fun invalidHostOrIpv4(rawHost: String): String
    fun invalidHostOrIp(rawHost: String): String
    fun invalidPortForField(fieldName: String, port: Int): String
    fun emptySshEndpoint(): String
    fun invalidIpv6Endpoint(raw: String): String
    fun endpointFormatHostPort(raw: String): String
    fun ipv6MustUseBrackets(raw: String): String
    fun invalidPortNumberInEndpoint(raw: String): String
    fun invalidJsonResponseFromServer(detail: String): String
    fun jsonRpcError(error: String): String
    fun missingResultInRegisterResponse(): String
    fun registrationRejectedByServer(): String
    fun incompleteRegisterResponse(): String

    // SshTunnelManager
    fun sshAuthFailed(): String
    fun hostKeyMismatch(endpoint: String): String
    fun sshConnectFailed(endpoint: String, detail: String): String
    fun portBusy(port: Int): String
    fun localRouterStartFailed(detail: String): String
    fun lanUnreachable(host: String, port: Int): String
    fun cryptoKeyError(detail: String): String
    fun noSshEndpointsResponded(): String
    fun endpointConnectFailed(endpoint: String): String
    fun sshConnectionDropped(): String
}

object DefaultEnglishCoreMessages : CoreMessages {
    override fun keyStoreIncomplete(): String =
        "Incomplete key store: both encrypted private key and public key must exist."

    override fun noSavedPrivateKey(): String =
        "No saved Ed25519 private key found."

    override fun invalidSshStringLength(len: Int): String =
        "Invalid SSH string length: $len"

    override fun invalidOpenSshEd25519PublicKey(): String =
        "Invalid OpenSSH Ed25519 public key"

    override fun ed25519PublicKeyFormatInvalid(): String =
        "Public Ed25519 key does not match strict format"

    override fun missingKeyTypeOrBase64Blob(): String =
        "Missing key type or Base64 blob"

    override fun invalidBase64InPublicKey(): String =
        "Invalid Base64 in public key"

    override fun emptyKeyBlob(): String =
        "Empty key blob"

    override fun expectedSshEd25519KeyType(actualType: String): String =
        "Expected ssh-ed25519, got $actualType"

    override fun slimPortBlockedOnSshServer(): String =
        "Port 3483 is blocked on the SSH server"

    override fun sshDirectTcpIpFailed(targetHost: String, targetPort: Int, detail: String): String =
        "Failed to open SSH direct-tcpip to $targetHost:$targetPort: $detail"

    override fun portAlreadyInUse(port: Int, loopbackHost: String): String =
        "Port $port on $loopbackHost is already in use (e.g., by ConnectBot or another tunnel app). Close the other app and try again."

    override fun routerDisconnected(): String =
        "Router is disconnected"

    override fun invalidEndpointHost(host: String): String =
        "Invalid host in endpoint: $host"

    override fun invalidEndpointPort(port: Int): String =
        "Invalid port in endpoint: $port"

    override fun unknownGrantedMode(value: String): String =
        "Unknown access mode: $value"

    override fun invalidQrJsonFormat(): String =
        "Invalid QR JSON format"

    override fun unsupportedQrVersion(version: Int): String =
        "Unsupported QR version: $version (expected 1)"

    override fun missingUteListInQr(): String =
        "Missing 'ute' list in QR data"

    override fun minOneValidSshAddressRequired(): String =
        "At least one valid SSH address in 'ute' is required"

    override fun missingServerUuidInQr(): String =
        "Missing 'serverUuid' in QR data"

    override fun invalidOrMissingOneTimeToken(): String =
        "Invalid or missing one-time token in QR data"

    override fun invalidIpv6Address(rawHost: String): String =
        "Invalid IPv6 address: '$rawHost'"

    override fun invalidHostOrIpv4(rawHost: String): String =
        "Invalid hostname or IPv4 address: '$rawHost'"

    override fun invalidHostOrIp(rawHost: String): String =
        "Invalid hostname or IP address: '$rawHost'"

    override fun invalidPortForField(fieldName: String, port: Int): String =
        "Invalid port for $fieldName: $port"

    override fun emptySshEndpoint(): String =
        "Empty SSH endpoint"

    override fun invalidIpv6Endpoint(raw: String): String =
        "Invalid IPv6 endpoint: '$raw'"

    override fun endpointFormatHostPort(raw: String): String =
        "Endpoint must be in the format host:port ('$raw')"

    override fun ipv6MustUseBrackets(raw: String): String =
        "IPv6 address must be enclosed in square brackets: '$raw'"

    override fun invalidPortNumberInEndpoint(raw: String): String =
        "Invalid port number in endpoint: '$raw'"

    override fun invalidJsonResponseFromServer(detail: String): String =
        "Invalid JSON response from server: $detail"

    override fun jsonRpcError(error: String): String =
        "JSON-RPC error: $error"

    override fun missingResultInRegisterResponse(): String =
        "Missing 'result' in registration response"

    override fun registrationRejectedByServer(): String =
        "Registration rejected by server"

    override fun incompleteRegisterResponse(): String =
        "Incomplete registration response from server"

    override fun sshAuthFailed(): String =
        "SSH authentication rejected (Auth fail). The key may have been revoked or deleted on the server."

    override fun hostKeyMismatch(endpoint: String): String =
        "The server's SSH host key does not match the pinned serverKey for $endpoint."

    override fun sshConnectFailed(endpoint: String, detail: String): String =
        "SSH connection to $endpoint failed: $detail"

    override fun portBusy(port: Int): String =
        "Port $port is busy"

    override fun localRouterStartFailed(detail: String): String =
        "Failed to start local router: $detail"

    override fun lanUnreachable(host: String, port: Int): String =
        "Could not reach Lyrion on LAN ($host:$port)"

    override fun cryptoKeyError(detail: String): String =
        "Crypto/key error: $detail"

    override fun noSshEndpointsResponded(): String =
        "No SSH endpoints responded"

    override fun endpointConnectFailed(endpoint: String): String =
        "Connection to $endpoint failed"

    override fun sshConnectionDropped(): String =
        "SSH connection dropped"
}

object CoreStrings {
    @Volatile
    var provider: CoreMessages = DefaultEnglishCoreMessages
}
