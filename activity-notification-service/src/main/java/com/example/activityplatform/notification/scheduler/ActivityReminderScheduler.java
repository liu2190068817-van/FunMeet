package com.example.activityplatform.notification.scheduler;

import com.example.activityplatform.api.client.ActivityInternalClient;
import com.example.activityplatform.api.client.RegistrationInternalClient;
import com.example.activityplatform.api.dto.ActivitySummaryDTO;
import com.example.activityplatform.api.event.NotificationEventDTO;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.enumeration.NotificationType;
import com.example.activityplatform.notification.service.NotificationEventService;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 活动开始前跨服务定时提醒调度器。
 */
@Component
@RequiredArgsConstructor
public class ActivityReminderScheduler {

    private final ActivityInternalClient activityInternalClient;
    private final RegistrationInternalClient registrationInternalClient;
    private final NotificationEventService notificationEventService;

    @Value("${app.reminder.enabled:false}")
    private boolean reminderEnabled;

    @Value("${app.reminder.ahead-minutes:1440}")
    private int aheadMinutes;

    /**
     * 定时扫描即将开始的已发布活动，通过 OpenFeign 拉取有效报名用户并幂等生成站内提醒。
     */
    @Scheduled(fixedDelayString = "${app.reminder.poll-interval-ms:60000}")
    public int scanAndDispatchReminders() {
        if (!reminderEnabled) {
            return 0;
        }
        return dispatchUpcomingReminders(aheadMinutes);
    }

    /**
     * 执行一次跨服务活动提醒拉取与幂等落库，返回本次新生成的通知数量。
     */
    public int dispatchUpcomingReminders(int withinMinutes) {
        Result<List<ActivitySummaryDTO>> activitiesResult =
                activityInternalClient.listUpcomingActivities(withinMinutes);
        if (activitiesResult == null || activitiesResult.getData() == null || activitiesResult.getData().isEmpty()) {
            return 0;
        }

        int createdCount = 0;
        for (ActivitySummaryDTO activity : activitiesResult.getData()) {
            Result<List<Long>> usersResult = registrationInternalClient.listActiveUserIds(activity.getId());
            if (usersResult == null || usersResult.getData() == null) {
                continue;
            }
            for (Long userId : usersResult.getData()) {
                NotificationEventDTO event = new NotificationEventDTO();
                event.setEventType(NotificationType.ACTIVITY_REMINDER.name());
                event.setUserId(userId);
                event.setActivityId(activity.getId());
                event.setTitle("活动即将开始提醒");
                event.setContent("您报名的活动《" + activity.getTitle() + "》即将开始，请合理安排时间。");
                event.setDedupKey("REMINDER:" + activity.getId() + ":" + userId);
                event.setOccurredAt(Instant.now());
                if (notificationEventService.saveIdempotent(event)) {
                    createdCount++;
                }
            }
        }
        return createdCount;
    }
}
