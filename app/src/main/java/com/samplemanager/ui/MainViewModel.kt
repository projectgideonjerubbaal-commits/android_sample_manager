package com.samplemanager.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.samplemanager.audio.AudioDecoder
import com.samplemanager.audio.AudioEngine
import com.samplemanager.audio.DecodedAudio
import com.samplemanager.audio.WavParser
import com.samplemanager.data.LibraryRepository
import com.samplemanager.data.ScanProgress
import com.samplemanager.model.BpmRange
import com.samplemanager.model.FilterState
import com.samplemanager.model.Sample
import com.samplemanager.model.SampleSet
import com.samplemanager.model.SampleType
import com.samplemanager.model.SmartView
import com.samplemanager.model.SortDirection
import com.samplemanager.model.SortOption
import com.samplemanager.saf.SafHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.pow

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo by lazy { LibraryRepository(app) }
    private val audio by lazy { AudioEngine(viewModelScope).apply { setOnStateChange(::onAudioState) } }

    // Live data from the repository
    private val samplesFlow = repo.observeSamples()
    private val foldersFlow = repo.observeFolders()
    private val setsFlow = repo.observeSets()

    private val _folders = MutableStateFlow<List<com.samplemanager.data.db.FolderEntity>>(emptyList())
    private val _sets = MutableStateFlow<List<SampleSet>>(emptyList())
    private val _scan = MutableStateFlow<ScanProgress?>(null)
    val scan: StateFlow<ScanProgress?> = _scan

    // Filters & sort (single immutable object)
    private val _filter = MutableStateFlow(FilterState())
    val filterStateFlow: StateFlow<FilterState> = _filter

    // Selection & playback
    private val _selectedPaths = MutableStateFlow<Set<String>>(emptySet())
    private val _currentSample = MutableStateFlow<Sample?>(null)
    private val _isPlaying = MutableStateFlow(false)
    private val _audioTime = MutableStateFlow(0.0)
    private val _audioDuration = MutableStateFlow(0.0)

    // Audio controls
    private val _pitch = MutableStateFlow(0)
    private val _speed = MutableStateFlow(1.0f)
    private val _isReversed = MutableStateFlow(false)
    private val _isLooping = MutableStateFlow(false)
    private val _loopStart = MutableStateFlow(0.0)
    private val _loopEnd = MutableStateFlow(0.0)
    private val _volume = MutableStateFlow(0.85f)
    private val _isMuted = MutableStateFlow(false)
    private val _autoAudition = MutableStateFlow(true)
    private val _isBeatSync = MutableStateFlow(false)
    private val _bpmOverride = MutableStateFlow<Int?>(null)
    private val _selectedBeats = MutableStateFlow<Int?>(null)

    // waveform peaks cache
    private val _peaks = MutableStateFlow<Map<String, FloatArray>>(emptyMap())
    // cached decoded audio for the current sample (in memory)
    private var decodedSamples: FloatArray? = null
    private var decodedRate = 44100
    private var decodedPeak = 1f
    private var decodedPath: String? = null
    private val loadMutex = Mutex()

    val folders: StateFlow<List<com.samplemanager.data.db.FolderEntity>> = _folders
    val sets: StateFlow<List<SampleSet>> = _sets
    val samples: StateFlow<List<Sample>> = samplesFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val currentSample: StateFlow<Sample?> = _currentSample
    val isPlaying: StateFlow<Boolean> = _isPlaying
    val audioTime: StateFlow<Double> = _audioTime
    val audioDuration: StateFlow<Double> = _audioDuration
    val selectedPaths: StateFlow<Set<String>> = _selectedPaths
    val smartView get() = _filter.value.smartView
    val filterState get() = _filter.value
    val selectedFolder get() = _filter.value.folder
    val selectedSet get() = _filter.value.set
    val selectedCategory get() = _filter.value.category
    val selectedType get() = _filter.value.type
    val selectedKey get() = _filter.value.key
    val bpmRange get() = _filter.value.bpm
    val searchQuery get() = _filter.value.search
    val filterTags get() = _filter.value.tags
    val sortOption get() = _filter.value.sortOption
    val sortDirection get() = _filter.value.sortDirection
    val pitch get() = _pitch.value
    val speed get() = _speed.value
    val isReversed get() = _isReversed.value
    val isLooping get() = _isLooping.value
    val loopStart get() = _loopStart.value
    val loopEnd get() = _loopEnd.value
    val volume get() = _volume.value
    val isMuted get() = _isMuted.value
    val autoAudition get() = _autoAudition.value
    val isBeatSync get() = _isBeatSync.value
    val bpmOverride get() = _bpmOverride.value
    val selectedBeats get() = _selectedBeats.value

    // Reactive (StateFlow) accessors for player controls, so Compose recomposes when they change.
    val pitchState: StateFlow<Int> = _pitch
    val speedState: StateFlow<Float> = _speed
    val isReversedState: StateFlow<Boolean> = _isReversed
    val isLoopingState: StateFlow<Boolean> = _isLooping
    val loopStartState: StateFlow<Double> = _loopStart
    val loopEndState: StateFlow<Double> = _loopEnd
    val volumeState: StateFlow<Float> = _volume
    val isMutedState: StateFlow<Boolean> = _isMuted
    val isBeatSyncState: StateFlow<Boolean> = _isBeatSync
    val bpmOverrideState: StateFlow<Int?> = _bpmOverride
    val selectedBeatsState: StateFlow<Int?> = _selectedBeats
    val peaks: StateFlow<Map<String, FloatArray>> = _peaks
    val isRescanning = MutableStateFlow(false)

    // flows used by UI
    val allTags: StateFlow<List<String>> = samples.map { list ->
        list.asSequence().flatMap { it.tags }.toSet().sorted()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allKeys: StateFlow<List<String>> = samples.map { list ->
        list.asSequence().mapNotNull { it.key }.toSet().sorted()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favorites: StateFlow<Set<String>> = samples.map { list ->
        list.asSequence().filter { it.favorite }.map { it.path }.toSet()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    // Filtered + sorted list (mirrors SampleContext.filteredSamples)
    val filteredSamples: StateFlow<List<Sample>> = combine(
        samples, _filter, favorites, sets
    ) { samplesVal, fs, favs, setsVal ->
        var result = samplesVal
        when (fs.smartView) {
            SmartView.FAVORITES -> result = result.filter { favs.contains(it.path) }
            SmartView.LOOPS -> result = result.filter { it.sampleType == SampleType.LOOP }
            SmartView.ONE_SHOTS -> result = result.filter { it.sampleType == SampleType.ONE_SHOT }
            SmartView.RECENT -> {
                val weekAgo = System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000
                result = result.filter { it.dateAdded != 0L && it.dateAdded >= weekAgo }
            }
            SmartView.ALL -> {}
        }
        if (fs.folder != null) result = result.filter { it.folder.startsWith(fs.folder) }
        if (fs.set != null) {
            val s = setsVal.find { it.id == fs.set }
            if (s != null) result = result.filter { s.sampleIds.contains(it.path) }
        }
        if (fs.category != null) result = result.filter { it.category.equals(fs.category, true) }
        if (fs.type != "all") {
            val want = if (fs.type == "loop") SampleType.LOOP else SampleType.ONE_SHOT
            result = result.filter { it.sampleType == want }
        }
        if (fs.key != null) result = result.filter { it.key == fs.key }
        if (fs.bpm.min > 0 || fs.bpm.max < 300) result = result.filter { it.bpm != null && it.bpm!! in fs.bpm.min..fs.bpm.max }
        if (fs.tags.isNotEmpty()) result = result.filter { s -> fs.tags.all { t -> s.tags.contains(t) } }
        if (fs.search.isNotBlank()) {
            val query = fs.search.trim().lowercase()
            result = result.filter { s ->
                s.name.lowercase().contains(query) ||
                s.tags.any { it.lowercase().contains(query) } ||
                s.key?.lowercase()?.contains(query) == true ||
                s.bpm?.toString()?.contains(query) == true ||
                s.category?.lowercase()?.contains(query) == true
            }
        }
        val dir = if (fs.sortDirection == SortDirection.ASC) 1 else -1
        result.sortedWith { a, b ->
            when (fs.sortOption) {
                SortOption.NAME -> (a.name.compareTo(b.name)) * dir
                SortOption.BPM -> ((a.bpm ?: 0) - (b.bpm ?: 0)) * dir
                SortOption.KEY -> a.key.orEmpty().compareTo(b.key.orEmpty()) * dir
                SortOption.DURATION -> ((a.duration - b.duration).toInt()) * dir
                SortOption.SIZE -> ((a.fileSize - b.fileSize).toInt()) * dir
                SortOption.CREATED_AT -> ((a.dateAdded - b.dateAdded).toInt()) * dir
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            launch { foldersFlow.collect { _folders.value = it } }
            launch { setsFlow.collect { _sets.value = it } }
            samplesFlow.collect { /* trigger filtered computation */ }
        }
    }

    private fun onAudioState(s: AudioEngine.State) {
        _isPlaying.value = s.playing
        _audioTime.value = s.currentTimeSec
        _audioDuration.value = s.durationSec
    }

    // ---------- Folder operations ----------
    fun addFolder(uri: Uri) {
        if (_folders.value.any { it.uri == uri.toString() }) return
        viewModelScope.launch {
            val display = SafHelper.displayName(getApplication(), uri)
            val key = SafHelper.asPathKey(uri)
            repo.addFolderEntry(uri, display, System.currentTimeMillis())
            // scan in background
            _scan.value = ScanProgress(true, "Scanning $display…", 0, 1)
            launch {
                repo.scanFolder(key, uri) { sample ->
                    enrichSample(sample)
                }
                _filter.update { it.copy(folder = key, smartView = SmartView.ALL, set = null) }
                _scan.value = null
            }
        }
    }

    fun removeFolder(key: String) {
        viewModelScope.launch {
            repo.removeFolder(key)
            if (selectedFolder?.startsWith(key) == true) _filter.update { it.copy(folder = null) }
        }
    }

    fun rescan() {
        viewModelScope.launch {
            isRescanning.value = true
            _scan.value = ScanProgress(true, "Rescanning library…", 0, 1)
            repo.rescanAll()
            isRescanning.value = false
            _scan.value = null
        }
    }

    private suspend fun enrichSample(sample: Sample): Sample {
        return repo.loadMetadata(sample)
    }

    // ---------- Filters & sort ----------
    fun setSmartView(v: SmartView) { _filter.update { it.copy(smartView = v, folder = null, set = null) } }
    fun setFolder(v: String?) { _filter.update { it.copy(folder = v, set = null, smartView = SmartView.ALL) } }
    fun setSet(v: String?) { _filter.update { it.copy(set = v, folder = null, smartView = SmartView.ALL) } }
    fun setCategory(v: String?) { _filter.update { it.copy(category = v) } }
    fun setType(v: String) { _filter.update { it.copy(type = v) } }
    fun setKey(v: String?) { _filter.update { it.copy(key = v) } }
    fun setBpm(range: BpmRange) { _filter.update { it.copy(bpm = range) } }
    fun setSearch(q: String) { _filter.update { it.copy(search = q) } }
    fun toggleFilterTag(t: String) {
        _filter.update { cur ->
            if (cur.tags.contains(t)) cur.copy(tags = cur.tags.filter { it != t }) else cur.copy(tags = cur.tags + t)
        }
    }
    fun setSort(opt: SortOption) {
        if (filterState.sortOption == opt) toggleSortDirection() else {
            _filter.update { it.copy(sortOption = opt, sortDirection = SortDirection.ASC) }
        }
    }
    fun toggleSortDirection() {
        _filter.update { it.copy(sortDirection = if (it.sortDirection == SortDirection.ASC) SortDirection.DESC else SortDirection.ASC) }
    }
    fun resetFilters() {
        _filter.value = FilterState()
    }

    // ---------- Selection ----------
    fun toggleSelect(path: String, cmd: Boolean) {
        val cur = _selectedPaths.value
        val next = HashSet(cur)
        if (cmd) { if (next.contains(path)) next.remove(path) else next.add(path) }
        else { next.clear(); next.add(path) }
        _selectedPaths.value = next
    }
    fun selectAll() { _selectedPaths.value = filteredSamples.value.map { it.path }.toSet() }
    fun clearSelection() { _selectedPaths.value = emptySet() }

    // ---------- Playback ----------
    fun playSample(sample: Sample) {
        _currentSample.value = sample
        _bpmOverride.value = null
        _selectedBeats.value = null
        _isPlaying.value = false
        viewModelScope.launch { loadAndPlay(sample) }
    }

    fun togglePlayPause() {
        val cur = _currentSample.value
        if (cur == null) {
            val first = filteredSamples.value.firstOrNull() ?: return
            playSample(first); return
        }
        if (_isPlaying.value) { audio.pause(); _isPlaying.value = false }
        else {
            if (decodedPath != cur.path) { viewModelScope.launch { loadAndPlay(cur) }; return }
            audio.play(); _isPlaying.value = true
        }
    }

    fun playNext() {
        val list = filteredSamples.value
        val cur = _currentSample.value ?: return
        val idx = list.indexOfFirst { it.path == cur.path }
        if (idx in 0 until list.size - 1) playSample(list[idx + 1])
    }
    fun playPrev() {
        val list = filteredSamples.value
        val cur = _currentSample.value ?: return
        val idx = list.indexOfFirst { it.path == cur.path }
        if (idx > 0) playSample(list[idx - 1])
    }

    private suspend fun loadAndPlay(sample: Sample) {
        loadMutex.withLock {
            if (decodedPath == sample.path && decodedSamples != null) {
                _audioDuration.value = decodedSamples!!.size.toDouble() / decodedRate
                applyPlayback()
                return
            }
            val decoded: DecodedAudio? = AudioDecoder.decode(getApplication(), sample.path)
            if (decoded != null && decoded.samples.isNotEmpty()) {
                decodedSamples = decoded.samples
                decodedRate = decoded.sampleRate
                decodedPeak = decoded.peak
                decodedPath = sample.path
                // cache peaks
                _peaks.value = _peaks.value + (sample.path to computePeaks(decoded.samples, decoded.sampleRate))
                _audioDuration.value = decoded.samples.size.toDouble() / decoded.sampleRate
                _loopStart.value = 0.0
                _loopEnd.value = decoded.samples.size.toDouble() / decoded.sampleRate
                audio.load(decoded.samples, decoded.sampleRate, decoded.peak)
                applyPlayback()
            }
        }
    }

    private fun applyPlayback() {
        updateTrackParams()
        audio.play()
        _isPlaying.value = true
    }

    /** Push current rate/volume/loop params into the engine. */
    fun updateTrackParams() {
        val rate = (_speed.value * 2.0.pow(_pitch.value / 12.0)).toFloat()
        audio.playbackRate = rate.toDouble()
        audio.isMuted = _isMuted.value
        audio.volume = _volume.value
        audio.isReversed = _isReversed.value
        audio.isLooping = _isLooping.value
        audio.loopStartSec = _loopStart.value
        audio.loopEndSec = _loopEnd.value
    }

    fun setPitch(v: Int) { _pitch.value = v.coerceIn(-12, 12); updateTrackParams() }
    fun setSpeed(v: Float) { _speed.value = v; updateTrackParams() }
    fun setReversed(v: Boolean) { _isReversed.value = v; updateTrackParams() }
    fun setLooping(v: Boolean) { _isLooping.value = v; updateTrackParams() }
    fun setLoopStart(v: Double) { _loopStart.value = v; updateTrackParams() }
    fun setLoopEnd(v: Double) { _loopEnd.value = v; updateTrackParams() }
    fun setVolume(v: Float) { _volume.value = v.coerceIn(0f, 1f); if (_isMuted.value) _isMuted.value = false; updateTrackParams() }
    fun setMuted(v: Boolean) { _isMuted.value = v; updateTrackParams() }
    fun setAutoAudition(v: Boolean) { _autoAudition.value = v }
    fun seek(t: Double) { audio.seek(t); _audioTime.value = t }
    fun stopPlayback() { audio.pause(); _isPlaying.value = false }

    // Beat sync
    fun toggleBeatSync(enabled: Boolean) {
        if (enabled) snapLoopToBeats(null) else { _isBeatSync.value = false }
    }
    fun setBpmOverride(v: Int?) { _bpmOverride.value = v; }
    fun snapLoopToBeats(beatsCount: Int?) {
        val sample = _currentSample.value ?: return
        val effBpm = _bpmOverride.value ?: sample.bpm ?: 120
        val beatSec = 60.0 / effBpm
        val sampleDur = if (sample.duration > 0) sample.duration else (_loopEnd.value - _loopStart.value).takeIf { it > 0 } ?: 2.0
        var target: Int
        if (beatsCount != null && beatsCount > 0) target = beatsCount
        else {
            val candidates = listOf(2, 1, 2, 4, 8, 16, 32, 64)
            var best = 4
            var minDiff = Double.MAX_VALUE
            for (b in candidates) {
                val dur = b * beatSec
                val d = Math.abs(sampleDur - dur)
                if (d < minDiff) { minDiff = d; best = b }
            }
            target = best * 2 // in beats (our candidates are half-bar=2)
        }
        val targetDuration = target * beatSec
        _loopStart.value = 0.0
        _loopEnd.value = targetDuration
        _isLooping.value = true
        _isBeatSync.value = true
        _selectedBeats.value = target
        updateTrackParams()
    }
    fun halveLoop() {
        val beats = _selectedBeats.value
        if (beats != null && beats > 1) snapLoopToBeats(beats / 2)
        else { val l = Math.max(0.05, _loopEnd.value - _loopStart.value); _loopEnd.value = _loopStart.value + l / 2.0; updateTrackParams() }
    }
    fun doubleLoop() {
        val beats = _selectedBeats.value
        if (beats != null) snapLoopToBeats(beats * 2)
        else { val l = Math.max(0.05, _loopEnd.value - _loopStart.value); _loopEnd.value = _loopStart.value + l * 2.0; updateTrackParams() }
    }
    fun shiftLoop(dir: Int) {
        val sample = _currentSample.value ?: return
        val effBpm = _bpmOverride.value ?: sample.bpm ?: 120
        val beatSec = 60.0 / effBpm
        val shift = (_selectedBeats.value ?: 4).toDouble() * beatSec
        val len = Math.max(0.05, _loopEnd.value - _loopStart.value)
        val maxDur = _audioDuration.value.takeIf { it > 0 } ?: (_loopEnd.value + shift)
        if (dir < 0) {
            val ns = Math.max(0.0, _loopStart.value - shift)
            _loopStart.value = ns; _loopEnd.value = ns + len
        } else {
            val ns = Math.min(maxDur - 0.05, _loopStart.value + shift)
            _loopStart.value = ns; _loopEnd.value = Math.min(maxDur, ns + len)
        }
        updateTrackParams()
    }

    // ---------- Favorites / tags / sets ----------
    fun toggleFavorite(path: String) { viewModelScope.launch { repo.toggleFavorite(path) } }
    fun batchFavorite(paths: List<String>, on: Boolean) { viewModelScope.launch { repo.setFavorite(paths, on) } }
    fun addTag(path: String, tag: String) { viewModelScope.launch { repo.addTag(path, tag) } }
    fun removeTag(path: String, tag: String) { viewModelScope.launch { repo.removeTag(path, tag) } }
    fun batchAddTag(paths: List<String>, tag: String) { viewModelScope.launch { repo.batchAddTag(paths, tag) } }
    fun addSet(name: String, color: String? = null) { viewModelScope.launch { repo.createSet(name, color) } }
    fun removeSet(id: String) { viewModelScope.launch { repo.deleteSet(id); if (selectedSet == id) _filter.update { it.copy(set = null) } } }
    fun addSampleToSet(setId: String, path: String) { viewModelScope.launch { repo.addSampleToSet(setId, path) } }
    fun removeSampleFromSet(setId: String, path: String) { viewModelScope.launch { repo.removeSampleFromSet(setId, path) } }
    fun batchAddSamplesToSet(setId: String, paths: List<String>) { viewModelScope.launch { repo.batchAddSamplesToSet(setId, paths) } }

    // ---------- OS integrations ----------
    fun showInFolder(path: String) {
        // Open the actual parent directory in the document provider, not merely the library filter.
        val sampleUri = Uri.parse(path)
        val treeUri = _folders.value
            .mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
            .firstOrNull { tree ->
                tree.authority == sampleUri.authority &&
                    runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull()?.let { rootId ->
                        runCatching { DocumentsContract.getDocumentId(sampleUri) }.getOrNull()
                            ?.let { it == rootId || it.startsWith("$rootId/") } == true
                    } == true
            } ?: return

        val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return
        val documentId = runCatching { DocumentsContract.getDocumentId(sampleUri) }.getOrNull() ?: return
        val parentId = documentId.substringBeforeLast('/', rootId).ifBlank { rootId }
        if (parentId != rootId && !parentId.startsWith("$rootId/")) return

        val folderUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(folderUri, DocumentsContract.Document.MIME_TYPE_DIR)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun copyPath(path: String) {
        runCatching {
            val cm = appContext.getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText("sample", path))
        }
    }

    /** Android analog of "Drag to DAW / OS": share the sample file out. */
    fun startShare(path: String, fileName: String? = null, mime: String? = null) {
        viewModelScope.launch {
            val src = SafHelper.openStream(appContext, path) ?: return@launch
            val safeName = (fileName ?: Uri.parse(path).lastPathSegment ?: "sample")
                .substringAfterLast('/')
                .replace(Regex("[^A-Za-z0-9._ -]"), "_")
                .ifBlank { "sample" }
            val sharedDir = File(appContext.cacheDir, "shared")
            sharedDir.mkdirs()
            val file = File(sharedDir, safeName)
            src.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
            val contentUri = FileProvider.getUriForFile(appContext, appContext.packageName + ".fileprovider", file)
            val ext = file.extension.lowercase()
            val effectiveMime = mime ?: when (ext) {
                "wav" -> "audio/wav"
                "mp3" -> "audio/mpeg"
                "flac" -> "audio/flac"
                "ogg" -> "audio/ogg"
                "m4a", "aac" -> "audio/mp4"
                "aif", "aiff" -> "audio/x-aiff"
                else -> "audio/*"
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = effectiveMime
                putExtra(Intent.EXTRA_STREAM, contentUri)
                clipData = ClipData.newUri(appContext.contentResolver, safeName, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share sample").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { appContext.startActivity(chooser) }
        }
    }

    val appContext get() = getApplication<Application>()

    override fun onCleared() {
        audio.release()
        super.onCleared()
    }

    private fun computePeaks(samples: FloatArray, sampleRate: Int): FloatArray {
        val buckets = 400
        val peaks = FloatArray(buckets)
        if (samples.isEmpty()) return peaks
        val stride = (samples.size / buckets).coerceAtLeast(1)
        var idx = 0
        var i = 0
        while (i < samples.size && idx < buckets) {
            var minV = 0f; var maxV = 0f
            val end = minOf(i + stride, samples.size)
            for (j in i until end) { val v = samples[j]; if (v < minV) minV = v; if (v > maxV) maxV = v }
            peaks[idx] = maxOf(Math.abs(minV), Math.abs(maxV))
            idx++; i = end
        }
        return peaks
    }
}
