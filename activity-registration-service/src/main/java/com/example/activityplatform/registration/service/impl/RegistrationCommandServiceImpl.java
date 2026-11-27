package com.example.activityplatform.registration.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.activityplatform.api.client.ActivityInternalClient;
import com.example.activityplatform.api.dto.ActivityParticipantDeltaDTO;
import com.example.activityplatform.api.dto.ActivitySnapshotDTO;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.enumeration.WaitlistStatus;
import com.example.activityplatform.registration.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.registration.mapper.ActivityWaitlistMapper;
import com.example.activityplatform.registration.pojo.entity.ActivityRegistration;
import com.example.activityplatform.registration.pojo.entity.ActivityWaitlist;
import com.example.activityplatform.registration.service.RegistrationCommandService;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * 报名与候补写操作服务实现（基于 OpenFeign 跨服务同步校验与名额调整）。
 */
@Service
@RequiredArgsConstructor
public class RegistrationCommandServiceImpl implements RegistrationCommandService {

    private static final String ACTIVE = "ACTIVE";
    private static final String CANCELED = "CANCELED";

    private final ActivityRegistrationMapper registrationMapper;
    private final ActivityWaitlistMapper waitlistMapper;
    private final ActivityInternalClient activityInternalClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityRegistration register(Long activityId, Long userId) {
        ActivitySnapshotDTO snapshot = requirePublishedOpenSnapshot(activityId);
        if (Objects.equals(snapshot.getOrganizerId(), userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CANNOT_REGISTER_OWN_ACTIVITY");
        }
        ActivityRegistration existing = registrationMapper.selectOne(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getUserId, userId));
        if (existing != null && ACTIVE.equals(existing.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ALREADY_REGISTERED");
        }

        adjustParticipantsOrThrow(activityId, 1, "ACTIVITY_FULL");

        Instant now = Instant.now();
        if (existing != null) {
            existing.setStatus(ACTIVE);
            existing.setRegisteredAt(now);
            existing.setCanceledAt(null);
            registrationMapper.updateById(existing);
            return existing;
        }
        ActivityRegistration record = new ActivityRegistration();
        record.setActivityId(activityId);
        record.setUserId(userId);
        record.setStatus(ACTIVE);
        record.setRegisteredAt(now);
        registrationMapper.insert(record);
        return record;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelRegistration(Long activityId, Long userId) {
        ActivityRegistration existing = registrationMapper.selectOne(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getUserId, userId)
                        .eq(ActivityRegistration::getStatus, ACTIVE));
        if (existing == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "REGISTRATION_NOT_FOUND");
        }
        existing.setStatus(CANCELED);
        existing.setCanceledAt(Instant.now());
        registrationMapper.updateById(existing);

        adjustParticipantsOrThrow(activityId, -1, "ACTIVITY_CAPACITY_CONFLICT");
        promoteNextWaitlistUser(activityId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActivityWaitlist joinWaitlist(Long activityId, Long userId) {
        ActivitySnapshotDTO snapshot = requirePublishedOpenSnapshot(activityId);
        if (Objects.equals(snapshot.getOrganizerId(), userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CANNOT_REGISTER_OWN_ACTIVITY");
        }
        ActivityWaitlist existing = waitlistMapper.selectOne(
                new LambdaQueryWrapper<ActivityWaitlist>()
                        .eq(ActivityWaitlist::getActivityId, activityId)
                        .eq(ActivityWaitlist::getUserId, userId));
        if (existing != null && WaitlistStatus.WAITING.name().equals(existing.getStatus())) {
            return existing;
        }
        ActivityWaitlist entry = existing == null ? new ActivityWaitlist() : existing;
        entry.setActivityId(activityId);
        entry.setUserId(userId);
        entry.setStatus(WaitlistStatus.WAITING.name());
        if (existing == null) {
            waitlistMapper.insert(entry);
        } else {
            waitlistMapper.updateById(entry);
        }
        return entry;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelWaitlist(Long activityId, Long userId) {
        ActivityWaitlist existing = waitlistMapper.selectOne(
                new LambdaQueryWrapper<ActivityWaitlist>()
                        .eq(ActivityWaitlist::getActivityId, activityId)
                        .eq(ActivityWaitlist::getUserId, userId)
                        .eq(ActivityWaitlist::getStatus, WaitlistStatus.WAITING.name()));
        if (existing == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "WAITLIST_NOT_FOUND");
        }
        existing.setStatus(WaitlistStatus.CANCELED.name());
        waitlistMapper.updateById(existing);
    }

    private void promoteNextWaitlistUser(Long activityId) {
        ActivityWaitlist next = waitlistMapper.selectOne(
                new LambdaQueryWrapper<ActivityWaitlist>()
                        .eq(ActivityWaitlist::getActivityId, activityId)
                        .eq(ActivityWaitlist::getStatus, WaitlistStatus.WAITING.name())
                        .orderByAsc(ActivityWaitlist::getCreatedAt)
                        .orderByAsc(ActivityWaitlist::getId)
                        .last("LIMIT 1"));
        if (next == null) {
            return;
        }
        Result<Void> deltaRes = sendDelta(activityId, 1);
        if (deltaRes == null || deltaRes.getCode() == null || deltaRes.getCode() != 1) {
            return;
        }
        next.setStatus(WaitlistStatus.PROMOTED.name());
        waitlistMapper.updateById(next);

        ActivityRegistration reg = new ActivityRegistration();
        reg.setActivityId(activityId);
        reg.setUserId(next.getUserId());
        reg.setStatus(ACTIVE);
        reg.setRegisteredAt(Instant.now());
        registrationMapper.insert(reg);
    }

    private ActivitySnapshotDTO requirePublishedOpenSnapshot(Long activityId) {
        Result<ActivitySnapshotDTO> res = activityInternalClient.getActivitySnapshot(activityId);
        if (res == null || res.getCode() == null || res.getCode() != 1 || res.getData() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ACTIVITY_NOT_FOUND");
        }
        ActivitySnapshotDTO snapshot = res.getData();
        if (snapshot.getStatus() != ActivityStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_PUBLISHED");
        }
        Instant now = Instant.now();
        if (snapshot.getSignupDeadline() != null && !now.isBefore(snapshot.getSignupDeadline())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SIGNUP_DEADLINE_PASSED");
        }
        if (snapshot.getStartAt() != null && !now.isBefore(snapshot.getStartAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_ALREADY_STARTED");
        }
        return snapshot;
    }

    private void adjustParticipantsOrThrow(Long activityId, int delta, String conflictMsg) {
        Result<Void> res = sendDelta(activityId, delta);
        if (res == null || res.getCode() == null || res.getCode() != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflictMsg);
        }
    }

    private Result<Void> sendDelta(Long activityId, int delta) {
        ActivityParticipantDeltaDTO dto = new ActivityParticipantDeltaDTO();
        dto.setRequestId(UUID.randomUUID().toString());
        dto.setDelta(delta);
        return activityInternalClient.adjustParticipants(activityId, dto);
    }
}
