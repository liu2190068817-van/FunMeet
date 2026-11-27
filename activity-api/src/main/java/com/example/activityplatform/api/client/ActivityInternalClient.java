package com.example.activityplatform.api.client;

import com.example.activityplatform.api.dto.ActivityParticipantDeltaDTO;
import com.example.activityplatform.api.dto.ActivitySnapshotDTO;
import com.example.activityplatform.api.dto.ActivitySummaryDTO;
import com.example.activityplatform.common.Result;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 活动服务内部 OpenFeign 客户端契约。
 */
@FeignClient(name = "activity-activity-service", contextId = "activityInternalClient")
public interface ActivityInternalClient {

    /**
     * 按活动 ID 查询用于报名和权限校验的活动快照。
     */
    @GetMapping("/internal/v1/activities/{id}/snapshot")
    Result<ActivitySnapshotDTO> getActivitySnapshot(@PathVariable("id") Long id);

    /**
     * 按活动 ID 列表批量查询活动展示摘要。
     */
    @PostMapping("/internal/v1/activities/batch-summary")
    Result<List<ActivitySummaryDTO>> batchGetActivitySummaries(@RequestBody List<Long> activityIds);

    /**
     * 幂等增减活动当前报名人数。
     */
    @PostMapping("/internal/v1/activities/{id}/participants/delta")
    Result<Void> adjustParticipants(@PathVariable("id") Long id, @RequestBody ActivityParticipantDeltaDTO request);

    /**
     * 查询未来指定分钟内即将开始的已发布活动列表。
     */
    @GetMapping("/internal/v1/activities/upcoming")
    Result<List<ActivitySummaryDTO>> listUpcomingActivities(@RequestParam("withinMinutes") int withinMinutes);
}
