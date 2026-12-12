package com.todok.app.data.remote

import com.todok.app.domain.model.AppNotification
import com.todok.app.domain.repository.NotificationRepository
import javax.inject.Inject
import javax.inject.Singleton

/** 알림 목록(최신순)과 읽음 처리. 앱이 모르는 알림 종류는 목록에서 뺀다. */
@Singleton
class RemoteNotificationRepository @Inject constructor(
    private val api: TodokApi,
    private val caller: ApiCaller,
) : NotificationRepository {

    override suspend fun notifications(): List<AppNotification> =
        caller.call { fetchAll { api.notifications(it, PAGE_SIZE).data } }
            .mapNotNull { it.toNotification() }
            .sortedByDescending { it.createdAt }

    override suspend fun markRead(id: String) {
        caller.call { api.markNotificationRead(id) }
    }

    private companion object { const val PAGE_SIZE = 50 }
}
