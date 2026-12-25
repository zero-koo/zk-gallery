package com.zerokoo.gallery.data.indexer

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.coroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Listens for MediaStore changes on EXTERNAL_CONTENT_URI and triggers a debounced
 * incrementalSync on the indexer. Scoped to ProcessLifecycleOwner STARTED — registers
 * on app foreground, unregisters on background. Eliminates background wakeups.
 *
 * Trailing-edge debounce: bursts (e.g., Google Photos batch import) collapse into one sync.
 */
class MediaStoreContentObserver(
    private val context: Context,
    private val indexer: PhotoIndexer,
    private val places: PlaceIndexer,
    private val debounceMillis: Long = 2_000L,
) : DefaultLifecycleObserver {
    private val handler = Handler(Looper.getMainLooper())
    private var pendingJob: Job? = null
    private val jobMutex = Mutex()
    private var scope: CoroutineScope? = null

    private val observer =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                schedule()
            }
        }

    override fun onStart(owner: LifecycleOwner) {
        scope = owner.lifecycle.coroutineScope
        context.contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            // notifyForDescendants =
            true,
            observer,
        )
    }

    /**
     * 뒤에 있는 동안 놓친 변화를 맞춘다. 권한 창은 앱을 멈추기만 하므로 onStart 로는 허용한 것을 알 수 없다.
     * ProcessLifecycleOwner 는 0.7초 안에 돌아오면 onResume 을 부르지 않아, 권한의 답을 받은 쪽도 [schedule] 을 부른다.
     */
    override fun onResume(owner: LifecycleOwner) {
        owner.lifecycle.coroutineScope.launch { places.forgetIfOff() }
        schedule()
    }

    override fun onStop(owner: LifecycleOwner) {
        context.contentResolver.unregisterContentObserver(observer)
        pendingJob?.cancel()
        pendingJob = null
        scope = null
    }

    fun schedule() {
        val s = scope ?: return
        s.launch {
            jobMutex.withLock {
                pendingJob?.cancel()
                pendingJob =
                    s.launch {
                        delay(debounceMillis)
                        indexer.incrementalSync()
                        places.catchUp()
                    }
            }
        }
    }

    /** Call from Application.onCreate to wire up. */
    fun register() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }
}
