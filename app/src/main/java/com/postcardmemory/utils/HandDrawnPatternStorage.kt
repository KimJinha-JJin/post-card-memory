package com.postcardmemory.utils

import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException

/** 157일차 I: 무늬 파일을 읽은 결과. 누락·손상은 그리지 않고 안내만 한다(Room 참조는 덮어쓰지 않는다). */
sealed interface HandDrawnPatternReadResult {
    data class Loaded(val pattern: ResolvedHandDrawnPattern) : HandDrawnPatternReadResult
    data object Missing : HandDrawnPatternReadResult
    data object Corrupt : HandDrawnPatternReadResult
}

internal const val HAND_DRAWN_PATTERN_MAX_FILE_BYTES = 64L * 1024L

/** 해시 검증까지 끝낸 무늬 파일 하나를 읽는다. 내용 해시가 파일 이름과 다르면 손상으로 본다. */
internal fun readHandDrawnPatternFile(file: File?, hash: String): HandDrawnPatternReadResult {
    if (file == null || !HandDrawnPatternCodec.isHash(hash)) return HandDrawnPatternReadResult.Corrupt
    if (!file.isFile) return HandDrawnPatternReadResult.Missing
    // 한도(획 64·점 2,000)를 지킨 파일은 이보다 훨씬 작다. 과하게 큰 파일은 읽지 않고 손상으로 본다.
    if (file.length() > HAND_DRAWN_PATTERN_MAX_FILE_BYTES) return HandDrawnPatternReadResult.Corrupt
    return try {
        val text = file.readText(Charsets.UTF_8)
        val motif = HandDrawnPatternCodec.decode(text)
        if (motif == null || HandDrawnPatternCodec.hash(text) != hash) {
            HandDrawnPatternReadResult.Corrupt
        } else {
            HandDrawnPatternReadResult.Loaded(ResolvedHandDrawnPattern(hash, motif))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        HandDrawnPatternReadResult.Corrupt
    }
}

/**
 * 157일차 I: 엽서 한 장이 소유하는 손그림 무늬 사본(`filesDir/background_motifs/<postcardId>/<해시>.txt`).
 *
 * 파일은 내용 해시로 이름을 지어 한 번 쓰면 바뀌지 않는다(불변). Room에는 파일을 다 쓴 뒤에만
 * `HAND:<해시>` 포인터가 들어가므로, 실패해도 남는 것은 참조 없는 파일뿐이다. 이 엽서의 실행취소·다시
 * 실행이 다시 가리킬 수 있어 개별 파일은 지우지 않고, 엽서 삭제(DB 삭제 성공 뒤) 때 폴더째 정리된다
 * ([PostcardAssetDirectory.BACKGROUND_MOTIFS]).
 */
internal object HandDrawnPatternStorage {
    private val directory = PostcardAssetDirectory.BACKGROUND_MOTIFS

    fun file(filesDir: File, postcardId: Long, hash: String): File? =
        if (HandDrawnPatternCodec.isHash(hash)) File(directory.directory(filesDir, postcardId), "$hash.txt") else null

    fun read(filesDir: File, postcardId: Long, hash: String): HandDrawnPatternReadResult =
        readHandDrawnPatternFile(file(filesDir, postcardId, hash), hash)

    /**
     * 무늬를 이 엽서의 사본 파일로 쓰고 해시를 돌려준다. 같은 내용이 이미 온전하게 있으면 다시 쓰지 않는다.
     * 쓴 뒤 다시 읽어 검증한다. 실패하면 null.
     */
    fun write(
        filesDir: File,
        postcardId: Long,
        motif: HandDrawnPatternMotif,
        write: (File, String) -> Boolean = ConfirmedEditStateStorage::writeTextAtomically
    ): String? {
        val text = HandDrawnPatternCodec.encode(motif) ?: return null
        val hash = HandDrawnPatternCodec.hash(text)
        val target = file(filesDir, postcardId, hash) ?: return null
        if (read(filesDir, postcardId, hash) is HandDrawnPatternReadResult.Loaded) return hash
        if (!write(target, text)) return null
        return hash.takeIf { read(filesDir, postcardId, it) is HandDrawnPatternReadResult.Loaded }
    }
}

internal data class StashedHandDrawnPattern(val hash: String, val createdAt: Long)

/** 저장 순서(오래된 것 → 새것). 손상·미지원 목록이면 writable=false로 읽기만 한다. */
internal data class HandDrawnPatternStashSnapshot(
    val entries: List<StashedHandDrawnPattern>,
    val writable: Boolean
) {
    /** 화면 순서: 최신순. */
    val newestFirst: List<StashedHandDrawnPattern> get() = entries.asReversed()
}

internal sealed interface HandDrawnPatternStashResult {
    data class Saved(val entry: StashedHandDrawnPattern) : HandDrawnPatternStashResult
    data class Duplicate(val entry: StashedHandDrawnPattern) : HandDrawnPatternStashResult
    data object Full : HandDrawnPatternStashResult
    data object Failed : HandDrawnPatternStashResult
}

/**
 * 157일차 I: 나만의 무늬 보관함. 엽서 소유 폴더와 수명이 완전히 분리된 별도 저장소
 * (`filesDir/background_motif_stash/index.txt` + `items/<해시>.txt`). 마스킹테이프 보관함과 같은 원칙 —
 * 목록은 원자적으로 쓰고, 읽지 못하면 기존 자료를 보호하려고 변경을 멈춘다.
 *
 * 엽서는 보관함 파일을 가리키지 않고 쓸 때마다 자기 사본을 갖는다. 그래서 보관함에서 지워도
 * 이미 깐 엽서는 그대로다.
 */
internal object HandDrawnPatternStashStorage {
    const val MAX = 20
    private const val VERSION = "HAND_MOTIF_STASH_V1"
    private const val ROOT = "background_motif_stash"
    private val lock = Any()

    fun root(filesDir: File) = File(filesDir, ROOT)
    private fun index(filesDir: File) = File(root(filesDir), "index.txt")
    private fun items(filesDir: File) = File(root(filesDir), "items")

    private fun safeLayout(filesDir: File) = runCatching {
        val r = File(filesDir.canonicalFile, ROOT)
        r.canonicalFile == r && File(r, "items").canonicalFile == File(r, "items") &&
            File(r, "index.txt").canonicalFile == File(r, "index.txt")
    }.getOrDefault(false)

    fun itemFile(filesDir: File, hash: String): File? =
        if (HandDrawnPatternCodec.isHash(hash) && safeLayout(filesDir)) File(items(filesDir), "$hash.txt") else null

    fun readMotif(filesDir: File, hash: String): HandDrawnPatternReadResult =
        readHandDrawnPatternFile(itemFile(filesDir, hash), hash)

    fun read(filesDir: File): HandDrawnPatternStashSnapshot = synchronized(lock) {
        if (!safeLayout(filesDir)) return@synchronized HandDrawnPatternStashSnapshot(emptyList(), false)
        val index = index(filesDir)
        if (!index.exists()) return@synchronized HandDrawnPatternStashSnapshot(emptyList(), true)
        try {
            val lines = index.readLines(Charsets.UTF_8)
            if (lines.firstOrNull() != VERSION) return@synchronized HandDrawnPatternStashSnapshot(emptyList(), false)
            val raw = lines.drop(1).filter { it.isNotBlank() }
            val parsed = raw.mapNotNull(::parse)
            HandDrawnPatternStashSnapshot(
                parsed,
                parsed.size == raw.size && parsed.map { it.hash }.toSet().size == parsed.size && parsed.size <= MAX
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            HandDrawnPatternStashSnapshot(emptyList(), false)
        }
    }

    /**
     * 무늬를 보관한다. 같은 내용이 이미 있으면 [HandDrawnPatternStashResult.Duplicate], 상한이면
     * [HandDrawnPatternStashResult.Full] — 기존 항목을 지우거나 바꾸지 않는다. 항목 파일을 먼저 쓰고
     * 목록을 쓰며, 목록 쓰기에 실패하면 이번에 새로 만든 항목 파일만 지운다.
     */
    fun stash(
        filesDir: File,
        motif: HandDrawnPatternMotif,
        now: Long = System.currentTimeMillis(),
        write: (File, String) -> Boolean = ConfirmedEditStateStorage::writeTextAtomically
    ): HandDrawnPatternStashResult = synchronized(lock) {
        val current = read(filesDir)
        if (!current.writable) return@synchronized HandDrawnPatternStashResult.Failed
        val text = HandDrawnPatternCodec.encode(motif) ?: return@synchronized HandDrawnPatternStashResult.Failed
        val hash = HandDrawnPatternCodec.hash(text)
        current.entries.firstOrNull { it.hash == hash }?.let {
            return@synchronized HandDrawnPatternStashResult.Duplicate(it)
        }
        if (current.entries.size >= MAX) return@synchronized HandDrawnPatternStashResult.Full
        val item = itemFile(filesDir, hash) ?: return@synchronized HandDrawnPatternStashResult.Failed
        val existed = readMotif(filesDir, hash) is HandDrawnPatternReadResult.Loaded
        try {
            if (!existed && !write(item, text)) return@synchronized HandDrawnPatternStashResult.Failed
            if (readMotif(filesDir, hash) !is HandDrawnPatternReadResult.Loaded) {
                if (!existed) item.delete()
                return@synchronized HandDrawnPatternStashResult.Failed
            }
            val entry = StashedHandDrawnPattern(hash, now)
            if (!save(filesDir, current.entries + entry, write)) {
                if (!existed) item.delete()
                return@synchronized HandDrawnPatternStashResult.Failed
            }
            HandDrawnPatternStashResult.Saved(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            if (!existed) item.delete()
            HandDrawnPatternStashResult.Failed
        }
    }

    /** 보관함에서만 지운다. 엽서 사본은 별도 폴더라 영향이 없다. 목록을 먼저 쓰고 항목 파일을 지운다. */
    fun remove(
        filesDir: File,
        hash: String,
        write: (File, String) -> Boolean = ConfirmedEditStateStorage::writeTextAtomically
    ): Boolean = synchronized(lock) {
        val item = itemFile(filesDir, hash) ?: return@synchronized false
        val current = read(filesDir)
        if (!current.writable || current.entries.none { it.hash == hash }) return@synchronized false
        if (!save(filesDir, current.entries.filterNot { it.hash == hash }, write)) return@synchronized false
        if (item.canonicalFile.parentFile == items(filesDir).canonicalFile) item.delete()
        true
    }

    private fun save(
        filesDir: File,
        entries: List<StashedHandDrawnPattern>,
        write: (File, String) -> Boolean
    ): Boolean =
        write(index(filesDir), (listOf(VERSION) + entries.map { "${it.hash}\t${it.createdAt}" }).joinToString("\n", postfix = "\n"))

    private fun parse(line: String): StashedHandDrawnPattern? = runCatching {
        val parts = line.split('\t')
        require(parts.size == 2 && HandDrawnPatternCodec.isHash(parts[0]))
        StashedHandDrawnPattern(parts[0], parts[1].toLong())
    }.getOrNull()
}
