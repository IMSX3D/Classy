package com.imsx3d.classy.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

object StudioCommitGate {
    enum class Status { Ready, Committing, Failed }
    private val monitor = Any()
    private val writer = Mutex()
    private var readers = 0
    private var activePublishers = 0
    private var publicationsDrained: CompletableDeferred<Unit>? = null
    private var generation = 0L
    private var drained: CompletableDeferred<Unit>? = null
    private val mutable = MutableStateFlow(Status.Ready)
    private val epochs = MutableStateFlow(0L)
    val status: StateFlow<Status> = mutable.asStateFlow()
    private class Owner : AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<Owner>
    }
    fun token(): Long = synchronized(monitor) { generation }
    fun publishIfCurrent(token: Long, publish: () -> Unit): Boolean {
        synchronized(monitor) {
            if (mutable.value != Status.Ready || token != generation) return false
            activePublishers++
        }
        try { publish(); return true }
        finally { synchronized(monitor) {
            activePublishers--
            if (activePublishers == 0) publicationsDrained?.complete(Unit)
        } }
    }
    suspend fun <T> read(block: suspend () -> T): T {
        if (coroutineContext[Owner] != null) return block()
        while (true) {
            status.first { it != Status.Committing }
            val acquired = synchronized(monitor) {
                check(mutable.value != Status.Failed) { "Appearance completion requires recovery" }
                if (mutable.value == Status.Ready) { readers++; true } else false
            }
            if (!acquired) continue
            try { return withContext(Owner()) { block() } }
            finally { synchronized(monitor) {
                readers--
                if (readers == 0) drained?.complete(Unit)
            } }
        }
    }
    suspend fun <T> complete(
        failureLeavesNoPendingIntent: () -> Boolean = { false },
        publicationDrainTimeoutMillis: Long = 10_000,
        block: suspend () -> T,
    ): T {
        check(coroutineContext[Owner] == null) { "A completion cannot start inside a source read" }
        require(publicationDrainTimeoutMillis > 0)
        return writer.withLock {
            withContext(NonCancellable) {
                val deadline = System.nanoTime() + publicationDrainTimeoutMillis * 1_000_000
                var readerDrain: CompletableDeferred<Unit>? = null
                while (true) {
                    val publicationDrain = synchronized(monitor) {
                        if (activePublishers == 0) {
                            publicationsDrained = null
                            generation++
                            mutable.value = Status.Committing
                            epochs.value = generation
                            readerDrain = if (readers == 0) null else
                                CompletableDeferred<Unit>().also { drained = it }
                            null
                        } else CompletableDeferred<Unit>().also { publicationsDrained = it }
                    } ?: break
                    val remainingMillis = (deadline - System.nanoTime()) / 1_000_000
                    if (remainingMillis <= 0 || withTimeoutOrNull(remainingMillis) {
                            publicationDrain.await(); true
                        } != true) {
                        synchronized(monitor) {
                            if (publicationsDrained === publicationDrain) publicationsDrained = null
                        }
                        error("Appearance publication is busy. Retry completion.")
                    }
                }
                try {
                    withContext(Owner()) { readerDrain?.await(); block() }.also {
                        synchronized(monitor) {
                            drained = null
                            generation++
                            mutable.value = Status.Ready
                            epochs.value = generation
                        }
                    }
                } catch (failure: Throwable) {
                    val safeWithoutIntent = try { failureLeavesNoPendingIntent() } catch (_: Exception) { false }
                    synchronized(monitor) {
                        drained = null
                        if (safeWithoutIntent) {
                            generation++
                            mutable.value = Status.Ready
                            epochs.value = generation
                        } else mutable.value = Status.Failed
                    }
                    throw failure
                }
            }
        }
    }
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun <T> observe(source: () -> Flow<T>): Flow<T> = epochs.flatMapLatest {
        if (status.value == Status.Ready) {
            val observedGeneration = token()
            source().filter {
                synchronized(monitor) { mutable.value == Status.Ready && observedGeneration == generation }
            }
        } else emptyFlow()
    }
}
