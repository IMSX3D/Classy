package com.imsx3d.classy.data.jw

import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed class SchoolDirectoryState {
    data object Ready : SchoolDirectoryState()
    data object Loading : SchoolDirectoryState()
    data class Loaded(val schoolCount: Int) : SchoolDirectoryState()
    data class Failed(val reason: SchoolDirectoryFailure) : SchoolDirectoryState()
}

internal enum class SchoolDirectoryFailure {
    MissingAsset,
    InvalidData,
    ReadFailed,
}

internal enum class SchoolDirectoryEmptyState {
    NoMatches,
    EmptyDirectory,
}

internal fun SchoolDirectoryState.Loaded.emptyState(): SchoolDirectoryEmptyState =
    if (schoolCount == 0) SchoolDirectoryEmptyState.EmptyDirectory else SchoolDirectoryEmptyState.NoMatches

internal class LocalSchoolDirectoryLoader(
    private val scope: CoroutineScope,
    private val readDirectory: suspend () -> List<JwSchoolInfo>,
) {
    private val loading = AtomicBoolean(false)
    private val mutableState = MutableStateFlow<SchoolDirectoryState>(SchoolDirectoryState.Ready)
    val state: StateFlow<SchoolDirectoryState> = mutableState.asStateFlow()

    fun reload(onLoaded: (List<JwSchoolInfo>) -> Unit = {}) {
        if (!loading.compareAndSet(false, true)) return
        mutableState.value = SchoolDirectoryState.Loading
        scope.launch {
            try {
                val schools = readDirectory()
                onLoaded(schools)
                mutableState.value = SchoolDirectoryState.Loaded(schools.size)
            } catch (cancelled: CancellationException) {
                mutableState.value = SchoolDirectoryState.Ready
                throw cancelled
            } catch (failure: Exception) {
                mutableState.value = SchoolDirectoryState.Failed(
                    when (failure) {
                        is FileNotFoundException -> SchoolDirectoryFailure.MissingAsset
                        is org.json.JSONException, is IllegalArgumentException -> SchoolDirectoryFailure.InvalidData
                        is IOException -> SchoolDirectoryFailure.ReadFailed
                        else -> SchoolDirectoryFailure.ReadFailed
                    }
                )
            } finally {
                loading.set(false)
            }
        }
    }
}
