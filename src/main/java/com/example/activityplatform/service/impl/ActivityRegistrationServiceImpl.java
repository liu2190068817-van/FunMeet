package com.example.activityplatform.service.impl;

import com.example.activityplatform.cache.ActivityCacheService;
import com.example.activityplatform.cache.RegistrationStockService;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.exception.ActivityAlreadyStartedException;
import com.example.activityplatform.exception.ActivityFullException;
import com.example.activityplatform.exception.ActivityNotFoundException;
import com.example.activityplatform.exception.ActivityNotPublishedException;
import com.example.activityplatform.exception.AlreadyRegisteredException;
import com.example.activityplatform.exception.CannotRegisterOwnActivityException;
import com.example.activityplatform.exception.RegistrationDeadlinePassedException;
import com.example.activityplatform.exception.RegistrationNotFoundException;
import com.example.activityplatform.exception.ActivityOwnershipException;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.entity.ActivityRegistration;
import com.example.activityplatform.pojo.vo.ActivityRegistrationListVO;
import com.example.activityplatform.pojo.vo.ActivityRegistrationVO;
import com.example.activityplatform.pojo.vo.MyActivityRegistrationVO;
import com.example.activityplatform.service.ActivityRegistrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ActivityRegistrationServiceImpl implements ActivityRegistrationService {

    private final ActivityMapper activityMapper;
    private final ActivityRegistrationMapper activityRegistrationMapper;
    private final ActivityCacheService activityCacheService;
    private final RegistrationStockService registrationStockService;
    private final TransactionTemplate transactionTemplate;

    /**
     * 验证活动存在及查看权限后，返回其当前有效报名者名单。
     */
    @Override
    @Transactional(readOnly = true)
    public List<ActivityRegistrationListVO> listActivityRegistrations(
            Long activityId, Long requesterId, boolean administrator) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        if (!administrator && !Objects.equals(activity.getOrganizerId(), requesterId)) {
            throw new ActivityOwnershipException();
        }
        return activityRegistrationMapper.selectActiveParticipants(activityId);
    }

    /**
     * 并发报名入口：在事务外层优先执行 Redis Lua 原子预扣与防重（快速拦截满员/重复流量），
     * 预扣成功后进入 MySQL 事务兜底落库；若落库失败则立即补偿归还 Redis 预扣名额。
     * Redis 不可用或切换为 db 模式时，自动降级直走 V1.0 MySQL 行锁事务。
     */
    @Override
    public ActivityRegistrationVO registerActivity(Long activityId, Long userId) {
        boolean reservedInRedis = false;

        if (registrationStockService.isRedisLuaEnabled()) {
            RegistrationStockService.ReserveOutcome outcome = registrationStockService.tryReserve(activityId, userId);
            if (outcome == RegistrationStockService.ReserveOutcome.NOT_INITIALIZED) {
                if (lazyInitStockFromDb(activityId)) {
                    outcome = registrationStockService.tryReserve(activityId, userId);
                } else {
                    outcome = RegistrationStockService.ReserveOutcome.FALLBACK;
                }
            }

            if (outcome == RegistrationStockService.ReserveOutcome.ALREADY_REGISTERED) {
                throw new AlreadyRegisteredException();
            }
            if (outcome == RegistrationStockService.ReserveOutcome.FULL) {
                // 满员快速拦截前仍需保证发起人本人/非公开活动等语义准确：仅对已初始化的 PUBLISHED 活动快速拦截
                throw new ActivityFullException();
            }
            if (outcome == RegistrationStockService.ReserveOutcome.RESERVED) {
                reservedInRedis = true;
            }
        }

        try {
            // transactionTemplate.execute开启一个 MySQL 事务，在事务中执行报名业务
            return transactionTemplate.execute(status -> registerActivityInDb(activityId, userId));
        } catch (RuntimeException ex) {
            if (reservedInRedis) {
                // MySQL 失败后，补偿 Redis 预扣名额
                registrationStockService.releaseOrCompensate(activityId, userId);
            }
            throw ex;
        }
    }

    /**
     * 从 MySQL 懒加载已发布活动的剩余名额与当前有效报名用户集合到 Redis。
     * 仅初始化 PUBLISHED 活动，避免将待审核/已取消/不存在活动写入库存键。
     */
    private boolean lazyInitStockFromDb(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null || activity.getStatus() != ActivityStatus.PUBLISHED) {
            return false;
        }
        int remaining = Math.max(activity.getMaxParticipants() - activity.getCurrentParticipants(), 0);
        List<Long> activeUserIds = activityRegistrationMapper.selectActiveUserIdsByActivityId(activityId);
        return registrationStockService.initStockIfAbsent(activityId, remaining, activeUserIds);
    }

    /**
     * MySQL 事务内兜底落库：保留 V1.0 活动行锁、用户报名锁、条件更新与唯一约束，确保绝对 0 超卖。
     */
    private ActivityRegistrationVO registerActivityInDb(Long activityId, Long userId) {
        // 第一把锁：活动行锁 所有人报名这个活动，都需要竞争这把锁。
        // 目的：控制报名人数、保证名额安全,防止超卖。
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
        // 查询用户是否已报名该活动

        // 第二把锁：报名记录行锁  目的：防止重复操作、保护已有报名记录。
        ActivityRegistration existingRegistration =
                activityRegistrationMapper.selectByActivityIdAndUserIdForUpdate(activityId, userId);
        if (existingRegistration != null && "ACTIVE".equals(existingRegistration.getStatus())) {
            throw new AlreadyRegisteredException();
        }

        validateRegistrationWindowAndCapacity(activity);
        // 第三层乐观锁：在真正增加报名人数时，再让数据库检查一次条件，确保即使前面的业务校验出现问题，也不会突破活动名额
        int updatedRows = activityMapper.incrementParticipantCountForRegistration(activityId);
        if (updatedRows == 0) {
            Activity latestActivity = activityMapper.selectById(activityId);
            if (latestActivity == null) {
                throw new ActivityNotFoundException();
            }
            if (latestActivity.getStatus() != ActivityStatus.PUBLISHED) {
                throw new ActivityNotPublishedException();
            }
            validateRegistrationWindowAndCapacity(latestActivity);
            throw new ActivityFullException();
        }

        if (existingRegistration == null) {
            ActivityRegistration registration = new ActivityRegistration();
            registration.setActivityId(activityId);
            registration.setUserId(userId);
            registration.setStatus("ACTIVE");
            registration.setRegisteredAt(activityMapper.selectUtcNow());
            activityRegistrationMapper.insert(registration);
            existingRegistration = registration;
        } else {
            int reactivatedRows = activityRegistrationMapper
                    .reactivateCanceledRegistration(existingRegistration.getId());
            if (reactivatedRows == 0) {
                throw new AlreadyRegisteredException();
            }
            existingRegistration.setStatus("ACTIVE");
            existingRegistration.setCanceledAt(null);
            existingRegistration.setRegisteredAt(activityMapper.selectUtcNow());
        }

        Activity updatedActivity = activityMapper.selectById(activityId);
        ActivityRegistrationVO response = new ActivityRegistrationVO();
        response.setRegistrationId(existingRegistration.getId());
        response.setActivityId(activityId);
        response.setStatus(existingRegistration.getStatus());
        response.setRegisteredAt(existingRegistration.getRegisteredAt());
        response.setCurrentParticipants(updatedActivity.getCurrentParticipants());
        activityCacheService.evictActivityAndListAfterCommit(activityId);
        return response;
    }

    /**
     * 锁定活动和当前用户报名记录后“取消”报名，开始时间之后禁止退出，重复取消保持幂等。
     */
    @Override
    @Transactional
    public void cancelRegistration(Long activityId, Long userId) {
        Activity activity = activityMapper.selectByIdForUpdate(activityId);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }

        ActivityRegistration registration = activityRegistrationMapper
                .selectByActivityIdAndUserIdForUpdate(activityId, userId);
        if (registration == null) {
            throw new RegistrationNotFoundException();
        }
        // 已取消记录重复调用按成功处理，不再次释放名额。
        if ("CANCELED".equals(registration.getStatus())) {
            return;
        }

        LocalDateTime now = activityMapper.selectUtcNow();
        if (!activity.getStartAt().isAfter(now)) {
            throw new ActivityAlreadyStartedException();
        }

        int canceledRows = activityRegistrationMapper.cancelActiveRegistration(registration.getId());
        if (canceledRows == 0) {
            ActivityRegistration latestRegistration = activityRegistrationMapper
                    .selectByActivityIdAndUserIdForUpdate(activityId, userId);
            if (latestRegistration != null && "CANCELED".equals(latestRegistration.getStatus())) {
                return;
            }
            throw new RegistrationNotFoundException();
        }

        int decrementedRows = activityMapper.decrementParticipantCountForCancellation(activityId);
        if (decrementedRows == 0) {
            // 抛出运行时异常以回滚报名状态更新，避免状态与人数不一致。
            throw new IllegalStateException("Active registration exists but participant count cannot be decremented");
        }
        activityCacheService.evictActivityAndListAfterCommit(activityId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    registrationStockService.releaseOrCompensate(activityId, userId);
                }
            });
        } else {
            registrationStockService.releaseOrCompensate(activityId, userId);
        }
    }

    /**
     * 返回当前用户的完整报名历史，包含仍有效、已取消及所属活动已取消的记录。
     */
    @Override
    @Transactional(readOnly = true)
    public List<MyActivityRegistrationVO> listMyRegistrations(Long userId) {
        return activityRegistrationMapper.selectMyRegistrations(userId);
    }
    /**
     * 验证活动是否可报名：活动是否可报名、活动是否已开始、活动是否已满。
     */
    private void validateRegistrationWindowAndCapacity(Activity activity) {
        LocalDateTime now = activityMapper.selectUtcNow();
        if (!activity.getStartAt().isAfter(now)) {
            throw new ActivityAlreadyStartedException();
        }
        if (!activity.getSignupDeadline().isAfter(now)) {
            throw new RegistrationDeadlinePassedException();
        }
        if (activity.getCurrentParticipants() >= activity.getMaxParticipants()) {
            throw new ActivityFullException();
        }
    }
}