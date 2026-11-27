package com.example.activityplatform.registration.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.activityplatform.api.client.ActivityInternalClient;
import com.example.activityplatform.api.client.UserInternalClient;
import com.example.activityplatform.api.dto.ActivitySnapshotDTO;
import com.example.activityplatform.api.dto.ActivitySummaryDTO;
import com.example.activityplatform.api.dto.UserSummaryDTO;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.registration.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.registration.pojo.entity.ActivityRegistration;
import com.example.activityplatform.registration.pojo.vo.ActivityRegistrationListVO;
import com.example.activityplatform.registration.pojo.vo.MyActivityRegistrationVO;
import com.example.activityplatform.registration.service.RegistrationAggregationService;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * 报名服务跨服务聚合查询实现（OpenFeign 替代原单体跨表 JOIN）。
 */
@Service
@RequiredArgsConstructor
public class RegistrationAggregationServiceImpl implements RegistrationAggregationService {

    private static final String ACTIVE_STATUS = "ACTIVE";

    private final ActivityRegistrationMapper registrationMapper;
    private final ActivityInternalClient activityInternalClient;
    private final UserInternalClient userInternalClient;

    /**
     * U14 查询指定活动有效报名名单：先通过活动服务校验活动存在性与权限，再批量查用户资料组装。
     */
    @Override
    public List<ActivityRegistrationListVO> listActivityRegistrations(Long activityId,
                                                                      Long currentUserId,
                                                                      String roleCode) {
        Result<ActivitySnapshotDTO> snapshotResult = activityInternalClient.getActivitySnapshot(activityId);
        if (snapshotResult == null || snapshotResult.getCode() == null || snapshotResult.getCode() != 1
                || snapshotResult.getData() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ACTIVITY_NOT_FOUND");
        }
        ActivitySnapshotDTO snapshot = snapshotResult.getData();
        boolean isAdmin = "ADMIN".equals(roleCode);
        if (!isAdmin && !Objects.equals(snapshot.getOrganizerId(), currentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "FORBIDDEN");
        }

        List<ActivityRegistration> records = registrationMapper.selectList(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getStatus, ACTIVE_STATUS)
                        .orderByAsc(ActivityRegistration::getRegisteredAt)
                        .orderByAsc(ActivityRegistration::getId));
        if (records.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> userIds = records.stream()
                .map(ActivityRegistration::getUserId)
                .distinct()
                .collect(Collectors.toList());
        Result<List<UserSummaryDTO>> usersResult = userInternalClient.batchGetUserSummaries(userIds);
        Map<Long, UserSummaryDTO> userMap = (usersResult != null && usersResult.getData() != null)
                ? usersResult.getData().stream()
                .collect(Collectors.toMap(UserSummaryDTO::getId, Function.identity(), (a, b) -> a))
                : Collections.emptyMap();

        return records.stream().map(record -> {
            ActivityRegistrationListVO vo = new ActivityRegistrationListVO();
            vo.setRegistrationId(record.getId());
            vo.setUserId(record.getUserId());
            vo.setRegisteredAt(record.getRegisteredAt());
            UserSummaryDTO user = userMap.get(record.getUserId());
            if (user != null) {
                vo.setNickname(user.getNickname());
                vo.setAvatarUrl(user.getAvatarUrl());
            }
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * U17 查询当前用户报名记录：先查本库报名，再通过活动服务批量聚合活动摘要。
     */
    @Override
    public List<MyActivityRegistrationVO> listMyRegistrations(Long currentUserId) {
        List<ActivityRegistration> records = registrationMapper.selectList(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getUserId, currentUserId)
                        .orderByDesc(ActivityRegistration::getRegisteredAt)
                        .orderByDesc(ActivityRegistration::getId));
        if (records.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> activityIds = records.stream()
                .map(ActivityRegistration::getActivityId)
                .distinct()
                .collect(Collectors.toList());
        Result<List<ActivitySummaryDTO>> activitiesResult = activityInternalClient.batchGetActivitySummaries(activityIds);
        Map<Long, ActivitySummaryDTO> activityMap = (activitiesResult != null && activitiesResult.getData() != null)
                ? activitiesResult.getData().stream()
                .collect(Collectors.toMap(ActivitySummaryDTO::getId, Function.identity(), (a, b) -> a))
                : Collections.emptyMap();

        return records.stream().map(record -> {
            MyActivityRegistrationVO vo = new MyActivityRegistrationVO();
            vo.setRegistrationId(record.getId());
            vo.setActivityId(record.getActivityId());
            vo.setRegistrationStatus(record.getStatus());
            vo.setRegisteredAt(record.getRegisteredAt());
            vo.setCanceledAt(record.getCanceledAt());
            ActivitySummaryDTO summary = activityMap.get(record.getActivityId());
            if (summary != null) {
                vo.setTitle(summary.getTitle());
                vo.setActivityStatus(summary.getStatus());
                vo.setStartAt(summary.getStartAt());
                vo.setEndAt(summary.getEndAt());
                vo.setVenueName(summary.getVenueName());
                vo.setAddress(summary.getAddress());
            }
            return vo;
        }).collect(Collectors.toList());
    }
}
