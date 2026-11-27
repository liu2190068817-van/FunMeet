package com.example.activityplatform.outbox;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.pojo.entity.Activity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * 活动开始前定时提醒调度器。
 * 定期分页扫描未来指定小时内即将开始的 PUBLISHED 活动，通过 Outbox + RocketMQ 幂等发送提醒通知。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActivityReminderScheduler {

    private static final int BATCH_SIZE = 50;

    private final ActivityMapper activityMapper;
    private final ActivityRegistrationMapper registrationMapper;
    private final OutboxEventService outboxEventService;

    @Value("${app.reminder.enabled:true}")
    private boolean reminderEnabled;

    @Value("${app.reminder.ahead-hours:24}")
    private long aheadHours;

    /**
     * 定时扫描即将开始的活动并生成幂等提醒事件。
     */
    @Scheduled(fixedDelayString = "${app.reminder.poll-interval-ms:300000}")
    public void scheduledScan() {
        if (!reminderEnabled) {
            return;
        }
        scanAndEmitReminders();
    }

    /**
     * 扫描未来 aheadHours 小时内即将开始的 PUBLISHED 活动，为所有 ACTIVE 报名者生成幂等提醒事件。
     *
     * @return 本轮新写入的提醒事件数（重复执行返回 0）
     */
    public int scanAndEmitReminders() {
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime windowEnd = nowUtc.plusHours(aheadHours);
        int createdCount = 0;
        long lastId = 0L;

        while (true) {
            // 先去数据库查询即将开始的活动
            List<Activity> batch = activityMapper.selectList(new QueryWrapper<Activity>()
                    .eq("status", ActivityStatus.PUBLISHED)
                    .gt("start_at", nowUtc)
                    .le("start_at", windowEnd)
                    .gt("id", lastId)
                    .orderByAsc("id")
                    .last("LIMIT " + BATCH_SIZE));
            if (batch.isEmpty()) {
                break;
            }
            // 遍历这批活动，为每个活动的 ACTIVE 报名者生成幂等提醒事件
            for (Activity activity : batch) {
                lastId = activity.getId();
                // 获取每一个活动的 ACTIVE 报名者
                List<Long> activeUserIds = registrationMapper.selectActiveUserIdsByActivityId(activity.getId());
                for (Long userId : activeUserIds) {
                    // 为每个 ACTIVE 报名者生成幂等提醒事件 recordActivityReminderIdempotently就是在往outbox表写入待处理事件
                    if (outboxEventService.recordActivityReminderIdempotently(
                            activity.getId(), activity.getTitle(), userId)) {
                        createdCount++;
                    }
                }
            }
            if (batch.size() < BATCH_SIZE) {
                break;
            }
        }

        if (createdCount > 0) {
            log.info("ActivityReminderScheduler emitted {} new reminder outbox events", createdCount);
        }
        return createdCount;
    }
}
