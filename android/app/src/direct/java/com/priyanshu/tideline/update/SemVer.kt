package com.priyanshu.tideline.update

/**
 * A version such as 1.2.3 or 1.2.3-rc.1, ordered by semantic versioning precedence. A leading "v" and build metadata
 * after "+" are accepted and ignored, and "1.2" means 1.2.0.
 */
data class SemVer(val major: Int, val minor: Int, val patch: Int, val prerelease: List<String> = emptyList()) : Comparable<SemVer> {
    val isPrerelease: Boolean get() = prerelease.isNotEmpty()

    override fun toString(): String {
        val core = "$major.$minor.$patch"
        return if (prerelease.isEmpty()) core else core + "-" + prerelease.joinToString(".")
    }

    override fun compareTo(other: SemVer): Int {
        compareValuesBy(this, other, SemVer::major, SemVer::minor, SemVer::patch).let { if (it != 0) return it }
        // Same numbers: a final release outranks any prerelease of it.
        if (prerelease.isEmpty() || other.prerelease.isEmpty()) return if (prerelease.isEmpty() && other.prerelease.isEmpty()) 0 else if (prerelease.isEmpty()) 1 else -1
        for ((a, b) in prerelease.zip(other.prerelease)) {
            if (a == b) continue
            val x = a.toIntOrNull()
            val y = b.toIntOrNull()
            return when {
                x != null && y != null -> x.compareTo(y)
                x != null -> -1 // numeric identifiers rank below alphanumeric ones
                y != null -> 1
                else -> a.compareTo(b)
            }
        }
        return prerelease.size.compareTo(other.prerelease.size)
    }

    companion object {
        private val pattern = Regex("""^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?(?:\+[0-9A-Za-z.-]+)?$""")

        fun parse(text: String): SemVer? {
            val match = pattern.matchEntire(text.trim()) ?: return null
            val numbers = (1..3).map { i -> match.groupValues[i].let { if (it.isEmpty()) 0 else it.toIntOrNull() ?: return null } }
            val identifiers = match.groupValues[4].takeIf { it.isNotEmpty() }?.split('.').orEmpty()
            // A number may not have a leading zero, so "01" and "1" cannot both exist.
            if (identifiers.any { it.length > 1 && it.startsWith("0") && it.all(Char::isDigit) }) return null
            return SemVer(numbers[0], numbers[1], numbers[2], identifiers)
        }
    }
}
