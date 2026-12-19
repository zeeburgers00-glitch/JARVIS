package ai.jarvis.data.local

/**
 * Returns true when [host] is a literal private-LAN IPv4 address
 * (10.0.0.0/8, 172.16.0.0/12 or 192.168.0.0/16).
 *
 * This intentionally parses the literal only: no DNS resolution happens on
 * this path, so a hostname can never be smuggled in as a "LAN" address.
 * Callers must additionally gate on `BuildConfig.DEBUG` before treating
 * cleartext HTTP to such a host as acceptable.
 */
internal fun isPrivateLanHost(host: String): Boolean {
    val parts = host.split(".")
    if (parts.size != 4) return false
    val octets = parts.mapNotNull { part ->
        // Reject empty, signed, spaced or over-long parts ("+10", " 10", "010" is
        // decimal-parsed by toIntOrNull, which is fine for a trusted LAN literal).
        if (part.isEmpty() || part.length > 3 || !part.all { it.isDigit() }) {
            null
        } else {
            part.toIntOrNull()
        }
    }
    if (octets.size != 4 || octets.any { it !in 0..255 }) return false
    return octets[0] == 10 ||
        (octets[0] == 172 && octets[1] in 16..31) ||
        (octets[0] == 192 && octets[1] == 168)
}
