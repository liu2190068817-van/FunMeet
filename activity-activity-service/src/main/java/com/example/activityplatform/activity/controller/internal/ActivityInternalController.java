package com.example.activityplatform.activity.controller.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.activityplatform.activity.mapper.ActivityMapper;
import com.example.activityplatform.activity.pojo.entity.Activity;
import com.example.activityplatform.api.dto.ActivityParticipantDeltaDTO;
import com.example.activityplatform.api.dto.ActivitySnapshotDTO;
import com.example.activityplatform.api.dto.ActivitySummaryDTO;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.enumeration.ActivityStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 活动服务内部 OpenFeign 服务端接口。
 *
 * @folder 内部接口/活动服务
 */
@RestController
@RequestMapping("/internal/v1/activities")
@RequiredArgsConstructor
public class ActivityInternalController {

    private final ActivityMapper activityMapper;

    /**
     * 按活动 ID 查询核心校验快照，供报名服务使用。
     */
    @GetMapping("/{id}/snapshot")
    public Result<ActivitySnapshotDTO> getActivitySnapshot(@PathVariable("id") Long id) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            return Result.error("ACTIVITY_NOT_FOUND");
        }
        ActivitySnapshotDTO dto = new ActivitySnapshotDTO();
        dto.setId(activity.getId());
        dto.setOrganizerId(activity.getOrganizerId());
        dto.setTitle(activity.getTitle());
        dto.setStatus(ActivityStatus.valueOf(activity.getStatus()));
        dto.setStartAt(activity.getStartAt());
        dto.setEndAt(activity.getEndAt());
        dto.setSignupDeadline(activity.getSignupDeadline());
        dto.setMaxParticipants(activity.getMaxParticipants());
        dto.setCurrentParticipants(activity.getCurrentParticipants());
        return Result.success(dto);
    }

    /**
     * 按活动 ID 列表批量查询展示摘要，供报名服务 U17 我的报名聚合使用。
     */
    @PostMapping("/batch-summary")
    public Result<List<ActivitySummaryDTO>> batchGetActivitySummaries(@RequestBody List<Long> activityIds) {
        if (activityIds == null || activityIds.isEmpty()) {
            return Result.success(Collections.emptyList());
        }
        List<Activity> activities = activityMapper.selectBatchIds(activityIds);
        return Result.success(activities.stream().map(this::toSummary).collect(Collectors.toList()));
    }

    /**
     * 原子增减活动当前报名人数。
     */
    @PostMapping("/{id}/participants/delta")
    public Result<Void> adjustParticipants(@PathVariable("id") Long id,
                                           @RequestBody ActivityParticipantDeltaDTO request) {
        if (request == null || request.getDelta() == null) {
            return Result.error("INVALID_PARTICIPANT_DELTA");
        }
        int updated = activityMapper.adjustParticipants(id, request.getDelta());
        if (updated == 0) {
            return Result.error("ACTIVITY_CAPACITY_CONFLICT");
        }
        return Result.success();
    }

    /**
     * 查询未来指定分钟内即将开始的已发布活动，供消息服务定时提醒使用。
     */
    @GetMapping("/upcoming")
    public Result<List<ActivitySummaryDTO>> listUpcomingActivities(
            @RequestParam("withinMinutes") int withinMinutes) {
        Instant now = Instant.now();
        Instant upper = now.plus(withinMinutes, ChronoUnit.MINUTES);
        List<Activity> activities = activityMapper.selectList(
                new LambdaQueryWrapper<Activity>()
                        .eq(Activity::getStatus, ActivityStatus.PUBLISHED.name())
                        .gt(Activity::getStartAt, now)
                        .le(Activity::getStartAt, upper));
        return Result.success(activities.stream().map(this::toSummary).collect(Collectors.toList()));
    }

    private ActivitySummaryDTO toSummary(Activity activity) {
        ActivitySummaryDTO dto = new ActivitySummaryDTO();
        dto.setId(activity.getId());
        dto.setTitle(activity.getTitle());
        dto.setStatus(ActivityStatus.valueOf(activity.getStatus()));
        dto.setStartAt(activity.getStartAt());
        dto.setEndAt(activity.getEndAt());
        dto.setVenueName(activity.getVenueName());
        dto.setAddress(activity.getAddress());
        return dto;
    }
}
