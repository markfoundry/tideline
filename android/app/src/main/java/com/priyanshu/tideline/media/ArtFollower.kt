package com.priyanshu.tideline.media

/**
 * What one metadata snapshot offers as cover art, reduced to something that can be compared: a fingerprint of the
 * bitmap (the player hands over a new Bitmap object on every read, so the object itself says nothing) and the art URI.
 */
data class ArtSource(val bitmap: String?, val uri: String?) {
    val hasArt: Boolean get() = bitmap != null || uri != null
}

/**
 * Decides when the cover has to be loaded. Players often publish a track's title first and its picture a moment
 * later, in a second snapshot with the same track id, so "load once per track" leaves the old or no cover up.
 */
class ArtFollower {
    private var trackId: String? = null
    private var loaded: ArtSource? = null

    /**
     * True when the art for this snapshot must be loaded: a new track, or the same track now offering different
     * art than what was loaded. A snapshot that drops the art mid-track changes nothing, so a flicker in the
     * player's metadata does not blank the cover.
     */
    fun shouldLoad(trackId: String, source: ArtSource): Boolean {
        if (trackId != this.trackId) {
            this.trackId = trackId
            loaded = source
            return true
        }
        if (!source.hasArt || source == loaded) return false
        loaded = source
        return true
    }

    fun reset() {
        trackId = null
        loaded = null
    }
}
