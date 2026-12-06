package com.priyanshu.tideline.data

import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.core.NowPlaying
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fetches lyrics for the current track and keeps trying after a failed lookup, on the [LyricsBackoff] schedule,
 * for as long as that track is still the current one. A failure is delivered once (so the screen can say so),
 * then nothing more until an attempt gets a real answer. All calls come from one thread (the tracker's).
 */
class LyricsLoader(
    private val scope: CoroutineScope,
    private val fetch: suspend (NowPlaying) -> LyricsFile,
    private val isCurrent: (trackId: String) -> Boolean,
    private val deliver: (LyricsFile) -> Unit,
) {
    private var job: Job? = null
    private var loadingId: String? = null

    /** Starts over for [track], dropping any lookup that is still out. */
    fun load(track: NowPlaying) {
        cancel()
        loadingId = track.trackId
        job = scope.launch {
            var retry = 0
            while (true) {
                val file = fetch(track)
                if (!isCurrent(track.trackId)) return@launch
                if (retry == 0 || !file.failed) deliver(file)
                if (!file.failed) return@launch
                delay(LyricsBackoff.delayMs(retry) ?: return@launch)
                retry += 1
            }
        }
    }

    /**
     * Called on every read of the player. Starts a lookup when [stored] holds no answer for [track] (nothing,
     * another track, or a failure) and none is running, so a lookup that gave up is tried again on the next
     * player event, and a restarted process picks the track up.
     */
    fun ensure(track: NowPlaying, stored: LyricsFile?) {
        if (job?.isActive == true && loadingId == track.trackId) return
        if (stored != null && stored.trackId == track.trackId && !stored.failed) return
        load(track)
    }

    fun cancel() {
        job?.cancel()
        job = null
        loadingId = null
    }
}
