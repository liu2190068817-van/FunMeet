package com.example.activityplatform.service.impl;

import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.enumeration.WaitlistStatus;
import com.example.activityplatform.exception.ActivityAlreadyStartedException;
import com.example.activityplatform.exception.ActivityNotFoundException;
import com.example.activityplatform.exception.ActivityNotFullException;
import com.example.activityplatform.exception.ActivityNotPublishedException;
import com.example.activityplatform.exception.AlreadyRegisteredException;
import com.example.activityplatform.exception.AlreadyWaitlistedException;
import com.example.activityplatform.exception.CannotRegisterOwnActivityException;
import com.example.activityplatform.exception.RegistrationDeadlinePassedException;
import com.example.activityplatform.exception.WaitlistNotFoundException;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.mapper.ActivityWaitlistMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.entity.ActivityRegistration;
import com.example.activityplatform.pojo.entity.ActivityWaitlist;
import com.example.activityplatform.pojo.vo.WaitlistVO;
import com.example.activityplatform.service.ActivityWaitlistService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 活动候补排队业务实现类。
 * 与报名/取消报名严格遵循“先锁 activities 行”的加锁顺序，杜绝并发死锁与名额竞态。
 */
@Service
@RequiredArgsConstructor
public class ActivityWaitlistServiceImpl implements ActivityWaitlistService {

    private final ActivityMapper activityMapper;
    private final ActivityRegistrationMapper registrationMapper;
    private final ActivityWaitlistMapper waitlistMapper;

    /**
     * 锁定活动行后校验满员、时间窗口与防重规则，将当前用户加入候补队列。
     */
    @Override
    @Transactional
    public WaitlistVO joinWaitlist(Long activityId, Long userId) {
        // 锁定活动行,防止“刚要进候补，别人刚好取消释放了名额”的漏递补，出现荒谬的“活动明明还有 1 个空位（3/4），却有人在候补队列里干等”的死等状态
        Activity activity = activityMapper.selectByIdForUpdate(activityId);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        if (Objects.equals(activity.getOrganizerId(), userId)) {
            throw new CannotRegisterOwnActivityException();
        }
        if (activity.getStatus() != ActivityStatus.PUBLISHED) {
            throw new ActivityNotPublishedException();
        }
        // 获取当前时间，用于校验报名截止时间和服务端时间一致性
        LocalDateTime now = activityMapper.selectUtcNow();
        if (!activity.getStartAt().isAfter(now)) {
            throw new ActivityAlreadyStartedException();
        }
        if (!activity.getSignupDeadline().isAfter(now)) {
            throw new RegistrationDeadlinePassedException();
        }
        if (activity.getCurrentParticipants() < activity.getMaxParticipants()) {
            throw new ActivityNotFullException();
        }
        // 校验用户是否已经报名了该活动
        ActivityRegistration existingReg = registrationMapper.selectByActivityIdAndUserIdForUpdate(activityId, userId);
        if (existingReg != null && "ACTIVE".equals(existingReg.getStatus())) {
            throw new AlreadyRegisteredException();
        }
        // 校验用户是否已经在这次活动的候补队列中
        ActivityWaitlist existingWait = waitlistMapper.selectByActivityIdAndUserIdForUpdate(activityId, userId);
        if (existingWait != null) {
            if (existingWait.getStatus() == WaitlistStatus.WAITING) {
                // 如果用户已经在这次活动的候补队列中，并且状态是 WAITING，则抛出异常，防止重复候补
                throw new AlreadyWaitlistedException();
            }
            // 如果用户已经在这次活动的候补队列中，但状态是 CANCELED，则重新激活为 WAITING 状态
            waitlistMapper.reactivateAsWaiting(existingWait.getId());
            existingWait.setStatus(WaitlistStatus.WAITING);
            existingWait.setCanceledAt(null);
            existingWait.setPromotedAt(null);
        } else {
            // 如果用户不在这次活动的候补队列中，则创建一条新的候补记录
            ActivityWaitlist record = new ActivityWaitlist();
            record.setActivityId(activityId);
            record.setUserId(userId);
            record.setStatus(WaitlistStatus.WAITING);
            record.setCreatedAt(now);
            record.setUpdatedAt(now);
            waitlistMapper.insert(record);
            existingWait = record;
        }
        // 计算当前用户在候补队列中的位次并设置到 VO 中返回前端
        long position = waitlistMapper.countPositionInQueue(activityId, existingWait.getId());
        WaitlistVO vo = new WaitlistVO();
        vo.setWaitlistId(existingWait.getId());
        vo.setActivityId(activityId);
        vo.setActivityTitle(activity.getTitle());
        vo.setActivityStartAt(activity.getStartAt());
        vo.setActivityStatus(activity.getStatus());
        vo.setWaitlistStatus(WaitlistStatus.WAITING);
        vo.setPosition(position);
        vo.setCreatedAt(existingWait.getCreatedAt());
        return vo;
    }

    /**
     * 退出指定活动的候补队列；已取消记录重复调用按幂等成功处理。
     */
    @Override
    @Transactional
    public void cancelWaitlist(Long activityId, Long userId) {
        Activity activity = activityMapper.selectByIdForUpdate(activityId);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        ActivityWaitlist existing = waitlistMapper.selectByActivityIdAndUserIdForUpdate(activityId, userId);
        if (existing == null) {
            throw new WaitlistNotFoundException();
        }
        if (existing.getStatus() == WaitlistStatus.CANCELED) {
            return;
        }
        if (existing.getStatus() == WaitlistStatus.WAITING) {
            waitlistMapper.markCanceled(existing.getId());
        }
    }

    /**
     * 查询当前用户全部候补记录，并为 WAITING 状态的记录实时计算排队位次。
     */
    @Override
    @Transactional(readOnly = true)
    public List<WaitlistVO> listMyWaitlist(Long userId) {
        List<WaitlistVO> list = waitlistMapper.selectMyWaitlist(userId);
        for (WaitlistVO item : list) {
            if (item.getWaitlistStatus() == WaitlistStatus.WAITING) {
                item.setPosition(waitlistMapper.countPositionInQueue(item.getActivityId(), item.getWaitlistId()));
            }
        }
        return list;
    }
}
