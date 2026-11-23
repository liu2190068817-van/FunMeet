package com.example.activityplatform.service.impl;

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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ActivityRegistrationServiceImpl implements ActivityRegistrationService {

    private final ActivityMapper activityMapper;
    private final ActivityRegistrationMapper activityRegistrationMapper;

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
     * 锁定活动后校验报名资格，安全处理重复报名、取消后重新报名和名额递增。
     */
    @Override
    @Transactional
    public ActivityRegistrationVO registerActivity(Long activityId, Long userId) {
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
        ActivityRegistration existingRegistration =
                activityRegistrationMapper.selectByActivityIdAndUserIdForUpdate(activityId, userId);
        if (existingRegistration != null && "ACTIVE".equals(existingRegistration.getStatus())) {
            throw new AlreadyRegisteredException();
        }

        validateRegistrationWindowAndCapacity(activity);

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
        return response;
    }

    /**
     * 锁定活动和当前用户报名记录后取消报名，开始时间之后禁止退出，重复取消保持幂等。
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
    }

    /**
     * 返回当前用户的完整报名历史，包含仍有效、已取消及所属活动已取消的记录。
     */
    @Override
    @Transactional(readOnly = true)
    public List<MyActivityRegistrationVO> listMyRegistrations(Long userId) {
        return activityRegistrationMapper.selectMyRegistrations(userId);
    }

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