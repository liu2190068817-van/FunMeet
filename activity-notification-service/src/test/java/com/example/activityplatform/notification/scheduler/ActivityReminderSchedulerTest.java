package com.example.activityplatform.notification.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.activityplatform.api.client.ActivityInternalClient;
import com.example.activityplatform.api.client.RegistrationInternalClient;
import com.example.activityplatform.api.dto.ActivitySummaryDTO;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.notification.service.NotificationEventService;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 活动开始前跨服务定时提醒调度器单元测试。
 */
class ActivityReminderSchedulerTest {

    @Test
    void shouldDispatchRemindersViaFeignAndRespectIdempotency() {
        ActivityInternalClient activityClient = mock(ActivityInternalClient.class);
        RegistrationInternalClient registrationClient = mock(RegistrationInternalClient.class);
        NotificationEventService eventService = mock(NotificationEventService.class);

        ActivitySummaryDTO activity = new ActivitySummaryDTO();
        activity.setId(300L);
        activity.setTitle("周六桌游局");
        when(activityClient.listUpcomingActivities(1440)).thenReturn(Result.success(List.of(activity)));
        when(registrationClient.listActiveUserIds(300L)).thenReturn(Result.success(List.of(10L, 11L)));
        when(eventService.saveIdempotent(any())).thenReturn(true, false);

        ActivityReminderScheduler scheduler =
                new ActivityReminderScheduler(activityClient, registrationClient, eventService);

        int created = scheduler.dispatchUpcomingReminders(1440);

        assertThat(created).isEqualTo(1);
    }
}
