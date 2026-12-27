package app.tetherfree

internal enum class Profile { PRESENT, ABSENT, UNKNOWN }
internal enum class Route { SAME, DIFFERENT, WIFI, INACTIVE, UNKNOWN }

internal data class NetworkEvidence(val profile: Profile, val route: Route) {
    companion object {
        // The "from db" line is also a resolved DataProfile in Android 17. Prefer the
        // current in-memory profile when both exist. Never infer a match from history.
        fun read(apn: String, id: Long, phone: String, tether: String, networks: String): NetworkEvidence {
            val lines = phone.lineSequence().map { it.trim() }.toList()
            val current = lines.filter { it.startsWith("Preferred data profile=") }
            val profiles = current.ifEmpty {
                lines.filter { it.startsWith("Preferred data profile from db=") }
            }.asSequence()
                .filter { "[ApnSetting] " in it }
                .map { it.substringAfter("[ApnSetting] ").split(", ") }
                .filter { it.size > 11 && it[1].toLongOrNull() == id && it[3] == apn }
                .map { it[10].split(" | ").map(String::lowercase) }.toList()
            val types = profiles.singleOrNull()
            val profile = when {
                types == null || "default" !in types -> Profile.UNKNOWN
                "dun" in types -> Profile.PRESENT
                else -> Profile.ABSENT
            }
            return NetworkEvidence(profile, route(apn, tether, networks))
        }

        private fun route(apn: String, tether: String, networks: String): Route {
            val upstream = tether.lineSequence().map { it.trim() }
                .singleOrNull { it.startsWith("Current upstream interface(s):") }
                ?.substringAfter(':')?.trim() ?: return Route.UNKNOWN
            if (upstream == "null" || upstream == "[]") return Route.INACTIVE
            val interfaces = Regex("[a-zA-Z0-9_.-]+").findAll(upstream).map { it.value }.toSet()
            val current = networks.lineSequence().map(String::trim)
                .filter { it.startsWith("NetworkAgentInfo") && "CONNECTED" in it && "DISCONNECTED" !in it }
                .filter { Regex("InterfaceName: ([^ ,}]+)").find(it)?.groupValues?.get(1) in interfaces }
                .singleOrNull() ?: return Route.UNKNOWN
            if ("WIFI" in current && "MOBILE" !in current) return Route.WIFI
            val name = Regex("""MOBILE(?:\[[^]]*])? CONNECTED extra: ([A-Za-z0-9_.-]+)(?=[, }\]]|$)""")
                .find(current)?.groupValues?.get(1) ?: return Route.UNKNOWN
            if (!name.contains('.') || name.startsWith('.') || apn.isBlank()) return Route.UNKNOWN
            return if (name.equals(apn, true)) Route.SAME else Route.DIFFERENT
        }
    }
}
