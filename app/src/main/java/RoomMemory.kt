package studio.northwindow.workshop.content

import android.content.Context
import android.util.Log
import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.world.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/** Positions are in Stage metres. Only the anchor UUID is persisted, never a head-relative pose. */
internal class RoomMemory(context: Context, private val root: Entity) {
    private val prefs = context.getSharedPreferences("globe_spots", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    inner class Spot(private val key: String, val title: String) {
        private val lock = Mutex()
        private var id = prefs.getString(key, null)?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        private var position: Vector3? = null
        private var generation = 0L
        var status by mutableStateOf(if (id == null) "拖动摆放" else "正在定位")
            private set
        var busy by mutableStateOf(false)
            private set
        val located get() = position != null
        val remembered get() = id != null
        private var recalled = false
        fun preview(){ recalled=true;status="已移动 · 等待固定" }
        fun recall() {
            if(busy)return
            recalled = true
            status = if (id != null) "已召回 · 原锚点保留" else "已召回"
        }
        fun local() = if (recalled) null else position?.let { root.convertPositionFrom(it, null) }

        fun update(anchor: WorldAnchor, removed: Boolean) {
            if (id != anchor.anchorUUID || busy) return
            position = if (removed) null else anchor.transform.position
            status = when {
                removed -> "锚点已丢失 · 请回到原处或重新摆放"
                recalled -> "已召回 · 原锚点保留"
                else -> "已定位"
            }
        }

        private fun perform(failure: String, expectedGen: Long? = null, block: suspend () -> Unit) {
            scope.launch {
                lock.withLock {
                    if (expectedGen != null && expectedGen != generation) return@withLock
                    busy = true
                    try {
                        withTimeout(10000) { block() }
                    } catch (_: TimeoutCancellationException) {
                        status = failure
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        status = failure
                        Log.w(TAG, "Anchor $key unavailable", error)
                    } finally { busy = false }
                }
            }
        }

        fun restore(auto: Boolean = false) {
            if (auto && recalled) return
            if (id == null || busy) return
            val failure = "未定位 · 回到原处环顾后重试"
            perform(failure) {
                val uuid = id ?: return@perform
                status = "正在定位"
                val result = WorldTrackingManager.loadAnchor(arrayOf(uuid))
                val found = (result as? WorldTrackingResult.Success)?.data?.firstOrNull { it.anchorUUID == uuid }
                if (found != null) recalled = false
                position = found?.transform?.position
                status = if (position == null) failure else "已定位"
            }
        }

        fun place(local: Vector3) {
            if(busy) return
            val point = root.convertPositionTo(local, null)
            val gen = ++generation
            recalled = false
            position = point
            status = "正在记住位置"
            perform("未保存 · 仅本次摆放", expectedGen = gen) {
                val result = WorldTrackingManager.createAnchor(point, EulerAngles(0f,0f,0f), "workshop-$key")
                val created = (result as? WorldTrackingResult.Success)?.data ?: error("create failed")
                val old = id
                val next = created.anchorUUID
                if (gen != generation) {
                    runCatching { WorldTrackingManager.removeAnchor(next) }
                    return@perform
                }
                if (!prefs.edit().putString(key, next.toString()).commit()) {
                    WorldTrackingManager.removeAnchor(next)
                    error("anchor id not saved")
                }
                id = next
                position = created.transform.position
                status = "已记住"
                if (old != null && old != next) scope.launch {
                    runCatching { WorldTrackingManager.removeAnchor(old) }
                        .onFailure { Log.w(TAG, "Could not retire old $key anchor", it) }
                }
            }
        }

        fun forget() {
            if(busy)return
            val gen = ++generation
            perform("已清除本机记录", expectedGen = gen) {
                val previous = id
                if (previous != null) {
                    runCatching { WorldTrackingManager.removeAnchor(previous) }
                        .onFailure { Log.w(TAG, "System removeAnchor $key failed, clearing local record", it) }
                }
                prefs.edit().remove(key).apply()
                id = null
                position = null
                recalled = false
                status = "拖动摆放"
            }
        }
    }

    val spots = List(3) { Spot("globe$it","水晶球") }
    private val subscription = runCatching {
        WorldTrackingManager.subscribeAnchorUpdate { event ->
            scope.launch {
                spots.forEach { it.update(event.anchor, event.event == AnchorUpdate.Event.REMOVED) }
            }
        }
    }.getOrNull()

    fun restore() = spots.forEach { it.restore(true) }
    fun recallAll() = spots.forEach { it.recall() }
    fun forgetAll() = spots.forEach { it.forget() }
    fun close() {
        runCatching { subscription?.cancel() }
        scope.cancel()
    }
}


