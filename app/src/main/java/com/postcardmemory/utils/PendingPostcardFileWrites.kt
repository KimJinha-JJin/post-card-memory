package com.postcardmemory.utils

import com.postcardmemory.data.PostcardRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import java.util.concurrent.ConcurrentHashMap

/**
 * 진행 중인 초안 저장·완료 저장·초안 폐기와 그 엽서. 이탈 대기 상한을 넘기면 화면이 닫힌 뒤에도
 * 이어지므로, 같은 엽서를 다시 연 화면은 이 작업들이 끝난 뒤에 파일을 읽고(175일차), 갤러리에서
 * 지우는 쪽은 끝난 뒤에 파일을 정리한다(179일차).
 */
internal object PendingPostcardFileWrites {

    private val writes = ConcurrentHashMap<Job, Pair<PostcardRepository, Long>>()

    fun track(repository: PostcardRepository, postcardId: Long, job: Job) {
        writes[job] = repository to postcardId
        job.invokeOnCompletion { writes.remove(job) }
    }

    suspend fun await(repository: PostcardRepository, postcardId: Long) {
        val key = repository to postcardId
        writes.filterValues { it == key }.keys.joinAll()
    }
}
