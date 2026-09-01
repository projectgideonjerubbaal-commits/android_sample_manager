package com.samplemanager.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.samplemanager.analysis.Analysis
import com.samplemanager.audio.WavParser
import com.samplemanager.data.db.FolderEntity
import com.samplemanager.data.db.SampleDao
import com.samplemanager.data.db.SampleDatabase
import com.samplemanager.data.db.SampleEntity
import com.samplemanager.data.db.SampleSetEntity
import com.samplemanager.data.db.SetEntryEntity
import com.samplemanager.data.db.toModel
import com.samplemanager.model.Sample
import com.samplemanager.model.SampleSet
import com.samplemanager.model.SampleType
import com.samplemanager.saf.SafHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

data class ScanProgress(
    val running: Boolean,
    val message: String,
    val processed: Int,
    val total: Int
)

class LibraryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = SampleDatabase.get(appContext)

    // ---- Folders ----
    suspend fun addFolderEntry(uri: Uri, displayName: String, now: Long) = withContext(Dispatchers.IO) {
        val key = SafHelper.asPathKey(uri)
        SafHelper.takePersistableReadPermission(appContext, uri)
        db.folderDao().upsert(FolderEntity(path = key, uri = uri.toString(), displayName = displayName, dateAdded = now))
    }

    suspend fun removeFolder(key: String) = withContext(Dispatchers.IO) {
        db.folderDao().delete(key)
        db.sampleDao().deleteByFolderPrefix("$key/")
        // also delete orphaned entries from sets
        db.sampleDao().getAll().map { it.path }.forEach { deleteFromSets(it) }
    }

    suspend fun getFolders(): List<FolderEntity> = db.folderDao().getAll()
    fun observeFolders(): Flow<List<FolderEntity>> = db.folderDao().observeAll()

    // ---- Samples ----
    fun observeSamples(): Flow<List<Sample>> =
        db.sampleDao().observeAll().map { rows -> rows.map { it.toModel() } }

    suspend fun loadMetadata(sample: Sample): Sample = withContext(Dispatchers.IO) {
        val ext = sample.name.substringAfterLast('.', "").uppercase()
        val formatStr = if (ext.isNotEmpty()) ext else "WAV"

        // Try WavParser for WAV files first
        if (ext.equals("WAV", ignoreCase = true)) {
            val stream = SafHelper.openStream(appContext, sample.path)
            if (stream != null) {
                val parsed = stream.use {
                    runCatching {
                        val info = WavParser.readInfo(it)
                        val duration = if (info.dataBytes > 0 && info.byteRate > 0)
                            info.dataBytes.toDouble() / info.byteRate else sample.duration
                        val bpm = Analysis.detectBpm(sample.name, null)
                        val key = Analysis.detectKey(sample.name, null)
                        val type = Analysis.detectSampleType(sample.name, duration, bpm, sample.tags)
                        val cat = Analysis.detectCategory(sample.name, sample.tags)
                        sample.copy(
                            bpm = bpm, key = key, duration = duration,
                            sampleRate = info.sampleRate, bitDepth = info.bitDepth, channels = info.channels,
                            format = formatStr, sampleType = type, category = cat
                        )
                    }.getOrNull()
                }
                if (parsed != null) return@withContext parsed
            }
        }

        // Fallback for non-WAV or unparsed WAV using MediaMetadataRetriever
        val pfd = SafHelper.openFileDescriptor(appContext, Uri.parse(sample.path))
        if (pfd != null) {
            val retrieved = pfd.use { fd ->
                runCatching {
                    val mmr = MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(fd.fileDescriptor)
                        val durMsStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        val durSec = (durMsStr?.toLongOrNull() ?: 0L) / 1000.0
                        val bpm = Analysis.detectBpm(sample.name, null)
                        val key = Analysis.detectKey(sample.name, null)
                        val type = Analysis.detectSampleType(sample.name, durSec, bpm, sample.tags)
                        val cat = Analysis.detectCategory(sample.name, sample.tags)
                        sample.copy(
                            bpm = bpm, key = key, duration = durSec,
                            format = formatStr, sampleType = type, category = cat
                        )
                    } finally {
                        mmr.release()
                    }
                }.getOrNull()
            }
            if (retrieved != null) return@withContext retrieved
        }

        sample.copy(format = formatStr)
    }

    /**
     * Two-phase folder scan mirroring the Electron backend:
     *  1. fast enrollment (register samples with filename-derived info immediately, persist rows),
     *  2. background enrichment (extract header metadata + derive bpm/key/type/category).
     * `enrich` is invoked per sample and merges results back into the library.
     */
    suspend fun scanFolder(
        folderKey: String,
        uri: Uri,
        enrich: suspend (Sample) -> Sample
    ): List<Sample> = withContext(Dispatchers.IO) {
        val onProgress = { _: Int, _: Int, found: Int, cur: String ->
            // progress surfaced by the UI through state
        }
        val entries = SafHelper.enumerateWavs(appContext, uri, onProgress)
        val now = System.currentTimeMillis()
        val rows = entries.map { e ->
            val ext = e.name.substringAfterLast('.', "").uppercase()
            val formatStr = if (ext.isNotEmpty()) ext else "WAV"
            val tags = Analysis.inferTagsFromName(e.name)
            val bpm = Analysis.detectBpm(e.name, null)
            val key = Analysis.detectKey(e.name, null)
            Sample(
                path = e.uri.toString(),
                name = e.name,
                tags = tags,
                bpm = bpm,
                key = key,
                duration = 0.0,
                sampleRate = 44100,
                bitDepth = 16,
                channels = 2,
                fileSize = e.size,
                format = formatStr,
                sampleType = Analysis.detectSampleType(e.name, null, bpm, tags),
                category = Analysis.detectCategory(e.name, tags),
                favorite = false,
                dateAdded = if (e.lastModified > 0) e.lastModified else now,
                folder = folderKey
            )
        }

        // persist fast rows
        db.sampleDao().deleteByFolderPrefix("$folderKey/")
        db.sampleDao().upsertAll(rows.map { it.toEntity() })

        // background enrichment: derive header metadata
        enrichRows(rows, enrich)
        rows
    }

    private suspend fun enrichRows(rows: List<Sample>, enrich: suspend (Sample) -> Sample) {
        withContext(Dispatchers.IO) {
            val enriched = rows.map { enrich(it) }
            db.sampleDao().upsertAll(enriched.map { it.toEntity() })
        }
    }

    suspend fun rescanAll(): List<Sample> = withContext(Dispatchers.IO) {
        val folders = db.folderDao().getAll()
        val out = ArrayList<Sample>()
        for (f in folders) {
            val uri = Uri.parse(f.uri)
            val rows = scanFolder(f.path, uri) { it }
            out.addAll(rows)
        }
        out
    }

    suspend fun toggleFavorite(path: String) = withContext(Dispatchers.IO) {
        val row = db.sampleDao().getAll().find { it.path == path }
        if (row != null) db.sampleDao().upsert(row.copy(favorite = !row.favorite))
    }

    suspend fun setFavorite(paths: List<String>, on: Boolean) = withContext(Dispatchers.IO) {
        val rows = db.sampleDao().getAll().map { it }
        for (r in rows) if (paths.contains(r.path) && r.favorite != on) {
            db.sampleDao().upsert(r.copy(favorite = on))
        }
    }

    suspend fun addTag(path: String, tag: String) = withContext(Dispatchers.IO) {
        val row = db.sampleDao().getAll().find { it.path == path }
        if (row != null) {
            val tags = (row.tags + tag).distinct()
            db.sampleDao().upsert(row.copy(tags = tags))
        }
    }

    suspend fun removeTag(path: String, tag: String) = withContext(Dispatchers.IO) {
        val row = db.sampleDao().getAll().find { it.path == path }
        if (row != null) {
            db.sampleDao().upsert(row.copy(tags = row.tags - tag))
        }
    }

    suspend fun batchAddTag(paths: List<String>, tag: String) = withContext(Dispatchers.IO) {
        for (r in db.sampleDao().getAll()) {
            if (paths.contains(r.path)) {
                db.sampleDao().upsert(r.copy(tags = (r.tags + tag).distinct()))
            }
        }
    }

    // ---- Sets ----
    fun observeSets(): Flow<List<SampleSet>> =
        db.setDao().observeAll().map { sets ->
            sets.map { s ->
                SampleSet(
                    id = s.id, name = s.name, color = s.color,
                    sampleIds = db.setDao().getEntries(s.id)
                )
            }
        }

    suspend fun createSet(name: String, color: String? = null): SampleSet = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        db.setDao().upsert(SampleSetEntity(id, name, color))
        SampleSet(id, name, emptyList(), color)
    }

    suspend fun deleteSet(id: String) = withContext(Dispatchers.IO) {
        db.setDao().deleteSet(id)
        db.setDao().clearEntries(id)
    }

    suspend fun addSampleToSet(setId: String, samplePath: String) = withContext(Dispatchers.IO) {
        db.setDao().addEntry(setId, samplePath)
    }

    suspend fun removeSampleFromSet(setId: String, samplePath: String) = withContext(Dispatchers.IO) {
        db.setDao().removeEntry(setId, samplePath)
    }

    suspend fun batchAddSamplesToSet(setId: String, paths: List<String>) = withContext(Dispatchers.IO) {
        for (p in paths) db.setDao().addEntry(setId, p)
    }

    private suspend fun deleteFromSets(samplePath: String) {
        for (s in db.setDao().getAll()) db.setDao().removeEntry(s.id, samplePath)
    }

    private fun Sample.toEntity(): SampleEntity = SampleEntity(
        path = path, name = name, tags = tags, bpm = bpm, key = key, duration = duration,
        sampleRate = sampleRate, bitDepth = bitDepth, channels = channels,
        fileSize = fileSize, format = format,
        sampleType = when (sampleType) { SampleType.LOOP -> "loop"; SampleType.ONE_SHOT -> "one-shot"; else -> "unknown" },
        category = category, favorite = favorite, dateAdded = dateAdded,
        folder = folder, lastModified = dateAdded
    )
}
