package com.example.activityplatform.service.impl;

import com.example.activityplatform.cache.ActivityCacheService;
import com.example.activityplatform.common.PageResult;
import com.example.activityplatform.outbox.OutboxEventService;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.enumeration.RegistrationStatus;
import com.example.activityplatform.exception.ActivityNotFoundException;
import com.example.activityplatform.exception.ActivityNotCancellableException;
import com.example.activityplatform.exception.ActivityNotStartedException;
import com.example.activityplatform.exception.ActivityCapacityBelowRegistrationsException;
import com.example.activityplatform.exception.ActivityHasRegistrationsException;
import com.example.activityplatform.exception.ActivityNotEditableException;
import com.example.activityplatform.exception.ActivityOwnershipException;
import com.example.activityplatform.exception.InvalidActivityUpdateException;
import com.example.activityplatform.exception.ActivityNotPendingReviewException;
import com.example.activityplatform.exception.ActivityNotRejectedException;
import com.example.activityplatform.exception.ActivityNotPublishedException;
import com.example.activityplatform.exception.InvalidActivityRejectionRequestException;
import com.example.activityplatform.exception.InvalidActivityRequestException;
import com.example.activityplatform.mapper.ActivityCategoryMapper;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.mapper.ActivityWaitlistMapper;
import com.example.activityplatform.pojo.dto.ActivityQueryDTO;
import com.example.activityplatform.pojo.dto.CreateActivityDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityDTO;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.entity.ActivityCategory;
import com.example.activityplatform.pojo.vo.ActivitySubmittedVO;
import com.example.activityplatform.pojo.vo.ActivityUpdatedVO;
import com.example.activityplatform.pojo.vo.AdminActivityListVO;
import com.example.activityplatform.pojo.vo.OrganizedActivityListVO;
import com.example.activityplatform.pojo.vo.PublicActivityDetailVO;
import com.example.activityplatform.pojo.vo.PublicActivityListVO;
import com.example.activityplatform.service.ActivityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
@Service
@RequiredArgsConstructor
public class ActivityServiceImpl implements ActivityService {

    private final ActivityMapper activityMapper;
    private final ActivityCategoryMapper categoryMapper;
    private final ActivityRegistrationMapper registrationMapper;
    private final ActivityWaitlistMapper waitlistMapper;
    private final ActivityCacheService activityCacheService;
    private final OutboxEventService outboxEventService;

    /**
     * 将查询边界转换为数据库使用的 UTC，再按同一筛选条件统计和取页；高频默认列表走短 TTL 缓存。
     * 不在方法外层加 @Transactional，避免命中 Redis 缓存时仍无谓占用 MySQL 连接池。
     */
    @Override
    public PageResult<PublicActivityListVO> listPublicActivities(ActivityQueryDTO query) {
        String keyword = query.getKeyword() == null ? null : query.getKeyword().strip();
        LocalDateTime from = query.getFrom() == null ? null : LocalDateTime.ofInstant(query.getFrom().toInstant(), ZoneOffset.UTC);
        LocalDateTime to = query.getTo() == null ? null : LocalDateTime.ofInstant(query.getTo().toInstant(), ZoneOffset.UTC);
        int page = query.getPage();
        int size = query.getPageSize();
        long offset = (page - 1L) * size;
        return activityCacheService.getOrLoadPublicList(keyword, query.getCategoryId(), from, to, page, size, () -> {
            long total = activityMapper.countPublic(keyword, query.getCategoryId(), from, to);
            List<PublicActivityListVO> records = offset >= total ? List.of() :
                    activityMapper.selectPublicPage(keyword, query.getCategoryId(), from, to, offset, size);
            return new PageResult<>(total, records);
        });
    }

    /**
     * 查询当前登录用户自己的全部活动，并保留待审核、拒绝、取消等非公开状态。
     */
    @Override
    @Transactional(readOnly = true)
    public List<OrganizedActivityListVO> listOrganizedActivities(Long organizerId) {
        return activityMapper.selectOrganizedActivities(organizerId);
    }
    /**
     * 查询已发布活动的公开详情（Cache-Aside 缓存），并按 UTC 当前时间实时计算报名状态。
     * 不在方法外层加 @Transactional，避免命中 Redis 缓存时仍无谓占用 MySQL 连接池。
     *
     * @param id 活动 ID
     * @return 活动详情
     */
    @Override
    public PublicActivityDetailVO getPublicActivityDetail(Long id) {
        // 调用缓存服务获取活动详情
        PublicActivityDetailVO detail = activityCacheService.getOrLoadActivityDetail(
                id, () -> activityMapper.selectPublicActivityDetail(id));
        if (detail == null) {
            throw new ActivityNotFoundException();
        }

        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        detail.setRegistrationStatus(calculateRegistrationStatus(
                detail.getSignupDeadline(), detail.getStartAt(), detail.getCurrentParticipants(),
                detail.getMaxParticipants(), nowUtc));
        return detail;
    }

    /**
     * 优先判断报名时间是否关闭，再判断剩余名额。
     */
    static RegistrationStatus calculateRegistrationStatus(LocalDateTime signupDeadline, LocalDateTime startAt,
                                                           int currentParticipants, int maxParticipants,
                                                           LocalDateTime nowUtc) {
        if (!nowUtc.isBefore(signupDeadline) || !nowUtc.isBefore(startAt)) {
            return RegistrationStatus.CLOSED;
        }
        if (currentParticipants >= maxParticipants) {
            return RegistrationStatus.FULL;
        }
        return RegistrationStatus.OPEN;
    }

    /**
     * 创建待审核活动，并验证启用分类及时间、人数规则。
     *
     * @param organizerId 当前登录用户 ID
     * @param request 活动创建请求
     * @return 新活动的提交结果
     */
    @Override
    @Transactional
    public ActivitySubmittedVO createActivity(Long organizerId, CreateActivityDTO request) {
        if (request == null) {
            throw new InvalidActivityRequestException();
        }

        if (request.getDescription().getBytes(StandardCharsets.UTF_8).length > 65_535) {
            throw new InvalidActivityRequestException();
        }

        ActivityCategory category = categoryMapper.selectByIdForUpdate(request.getCategoryId());
        if (category == null || !"ACTIVE".equals(category.getStatus())) {
            throw new InvalidActivityRequestException();
        }

        Activity activity = new Activity();
        activity.setOrganizerId(organizerId);
        activity.setCategoryId(category.getId());
        activity.setTitle(request.getTitle().strip());
        activity.setDescription(request.getDescription());
        activity.setStartAt(toUtc(request.getStartAt()));
        activity.setEndAt(toUtc(request.getEndAt()));
        activity.setSignupDeadline(toUtc(request.getSignupDeadline()));
        activity.setVenueName(request.getVenueName().strip());
        activity.setAddress(request.getAddress().strip());
        activity.setMaxParticipants(request.getMaxParticipants());
        activity.setCurrentParticipants(0);
        activity.setStatus(ActivityStatus.PENDING_REVIEW);
        activityMapper.insert(activity);

        return new ActivitySubmittedVO(activity.getId(), activity.getTitle(), activity.getStatus());
    }

    private LocalDateTime toUtc(OffsetDateTime value) {
        return LocalDateTime.ofInstant(value.toInstant(), ZoneOffset.UTC);
    }

    /**
     * 修改活动可编辑字段，并在锁定活动记录后核实发起人和有效报名限制。
     *
     * @param organizerId 当前登录用户 ID
     * @param id 活动 ID
     * @param request 活动修改字段
     * @return 修改后的活动信息
     */
    @Override
    @Transactional
    public ActivityUpdatedVO updateOrganizedActivity(Long organizerId, Long id, UpdateActivityDTO request) {
        if (request == null || isEmptyUpdate(request)) {
            throw new InvalidActivityUpdateException();
        }
        validateUpdateFields(request);

        Activity activity = activityMapper.selectByIdForUpdate(id);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        if (!Objects.equals(activity.getOrganizerId(), organizerId)) {
            throw new ActivityOwnershipException();
        }
        if (activity.getStatus() == ActivityStatus.CANCELED || activity.getStatus() == ActivityStatus.COMPLETED) {
            throw new ActivityNotEditableException();
        }

        LocalDateTime newStartAt = request.getStartAt() == null ? activity.getStartAt() : toUtc(request.getStartAt());
        LocalDateTime newEndAt = request.getEndAt() == null ? activity.getEndAt() : toUtc(request.getEndAt());
        LocalDateTime newSignupDeadline = request.getSignupDeadline() == null
                ? activity.getSignupDeadline() : toUtc(request.getSignupDeadline());
        if (newSignupDeadline == null || newStartAt == null || newEndAt == null
                || !newSignupDeadline.isBefore(newStartAt) || !newStartAt.isBefore(newEndAt)) {
            throw new InvalidActivityUpdateException();
        }

        String newVenueName = request.getVenueName() == null ? activity.getVenueName() : request.getVenueName().strip();
        String newAddress = request.getAddress() == null ? activity.getAddress() : request.getAddress().strip();
        boolean protectedDetailsChanged = !Objects.equals(activity.getStartAt(), newStartAt)
                || !Objects.equals(activity.getEndAt(), newEndAt)
                || !Objects.equals(activity.getSignupDeadline(), newSignupDeadline)
                || !Objects.equals(activity.getVenueName(), newVenueName)
                || !Objects.equals(activity.getAddress(), newAddress);

        long activeRegistrationCount = registrationMapper.countActiveByActivityId(id);
        if (activeRegistrationCount > 0 && protectedDetailsChanged) {
            // 活动有人已经报名，则不允许修改开始时间、结束时间和报名截止时间
            throw new ActivityHasRegistrationsException();
        }
        if (request.getMaxParticipants() != null) {
            int recordedParticipants = activity.getCurrentParticipants() == null ? 0 : activity.getCurrentParticipants();
            long minimumCapacity = Math.max(activeRegistrationCount, recordedParticipants);
            if (request.getMaxParticipants() < minimumCapacity) {
                throw new ActivityCapacityBelowRegistrationsException();
            }
        }

        if (request.getCategoryId() != null) {
            ActivityCategory category = categoryMapper.selectByIdForUpdate(request.getCategoryId());
            if (category == null || !"ACTIVE".equals(category.getStatus())) {
                throw new InvalidActivityUpdateException();
            }
            activity.setCategoryId(category.getId());
        }
        if (request.getTitle() != null) {
            activity.setTitle(request.getTitle().strip());
        }
        if (request.getDescription() != null) {
            activity.setDescription(request.getDescription());
        }
        if (request.getStartAt() != null) {
            activity.setStartAt(newStartAt);
        }
        if (request.getEndAt() != null) {
            activity.setEndAt(newEndAt);
        }
        if (request.getSignupDeadline() != null) {
            activity.setSignupDeadline(newSignupDeadline);
        }
        if (request.getVenueName() != null) {
            activity.setVenueName(newVenueName);
        }
        if (request.getAddress() != null) {
            activity.setAddress(newAddress);
        }
        if (request.getMaxParticipants() != null) {
            activity.setMaxParticipants(request.getMaxParticipants());
        }

        if (activityMapper.updateById(activity) == 0) {
            throw new ActivityNotFoundException();
        }
        // V2.0: 修改活动后，需要删除缓存中的活动详情和列表数据，以便重新加载最新数据
        activityCacheService.evictActivityStockAndListAfterCommit(id);
        return toActivityUpdatedVO(activity);
    }

    private boolean isEmptyUpdate(UpdateActivityDTO request) {
        return request.getTitle() == null && request.getDescription() == null && request.getCategoryId() == null
                && request.getStartAt() == null && request.getEndAt() == null
                && request.getSignupDeadline() == null && request.getVenueName() == null
                && request.getAddress() == null && request.getMaxParticipants() == null;
    }

    private void validateUpdateFields(UpdateActivityDTO request) {
        if ((request.getTitle() != null && (request.getTitle().isBlank() || request.getTitle().strip().length() > 100))
                || (request.getDescription() != null && (request.getDescription().isBlank()
                || request.getDescription().getBytes(StandardCharsets.UTF_8).length > 65_535))
                || (request.getCategoryId() != null && request.getCategoryId() <= 0)
                || (request.getVenueName() != null && (request.getVenueName().isBlank()
                || request.getVenueName().strip().length() > 120))
                || (request.getAddress() != null && (request.getAddress().isBlank()
                || request.getAddress().strip().length() > 255))
                || (request.getMaxParticipants() != null && request.getMaxParticipants() <= 0)) {
            throw new InvalidActivityUpdateException();
        }
    }

    private ActivityUpdatedVO toActivityUpdatedVO(Activity activity) {
        ActivityUpdatedVO result = new ActivityUpdatedVO();
        result.setId(activity.getId());
        result.setTitle(activity.getTitle());
        result.setDescription(activity.getDescription());
        result.setCategoryId(activity.getCategoryId());
        result.setStartAt(activity.getStartAt());
        result.setEndAt(activity.getEndAt());
        result.setSignupDeadline(activity.getSignupDeadline());
        result.setVenueName(activity.getVenueName());
        result.setAddress(activity.getAddress());
        result.setMaxParticipants(activity.getMaxParticipants());
        result.setStatus(activity.getStatus());
        return result;
    }

    /**
     * 查询管理端活动列表，可按活动状态筛选。
     *
     * @param status 可选活动状态；为空时查询全部状态
     * @return 活动列表
     */
    @Override
    @Transactional(readOnly = true)
    public List<AdminActivityListVO> listAdminActivities(ActivityStatus status) {
        return activityMapper.selectAdminActivities(status);
    }

    /**
     * 将指定的待审核活动批准为已发布，并记录审核管理员。
     *
     * @param id 活动 ID
     * @param reviewerId 当前管理员 ID
     */
    @Override
    @Transactional
    public void approveActivity(Long id, Long reviewerId) {
        // 以状态为条件原子更新；成功路径只执行一次数据库写操作。
        int updatedRows = activityMapper.approvePendingActivity(id, reviewerId);
        if (updatedRows > 0) {
            Activity approved = activityMapper.selectById(id);
            if (approved != null) {
                outboxEventService.recordActivityApproved(id, approved.getTitle(), approved.getOrganizerId());
            }
            // V2.0: 批准活动后，需要删除缓存中的活动详情和列表数据，以便重新加载最新数据
            activityCacheService.evictActivityAndListAfterCommit(id);
            return;
        }

        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        throw new ActivityNotPendingReviewException();
    }

    /**
     * 将待审核活动拒绝，并保存拒绝原因及审核管理员。
     *
     * @param id 活动 ID
     * @param reviewerId 当前管理员 ID
     * @param reason 拒绝原因
     */
    @Override
    @Transactional
    public void rejectActivity(Long id, Long reviewerId, String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 500) {
            throw new InvalidActivityRejectionRequestException();
        }
        String normalizedReason = reason.trim();
        int updatedRows = activityMapper.rejectPendingActivity(id, reviewerId, normalizedReason);
        if (updatedRows > 0) {
            Activity rejected = activityMapper.selectById(id);
            if (rejected != null) {
                outboxEventService.recordActivityRejected(
                        id, rejected.getTitle(), rejected.getOrganizerId(), normalizedReason);
            }
            return;
        }

        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        throw new ActivityNotPendingReviewException();
    }


    /**
     * 仅允许活动发起人将已拒绝活动重新送回待审核状态。
     *
     * @param organizerId 当前登录用户 ID
     * @param id 活动 ID
     * @return 重新提交后的活动信息
     */
    @Override
    @Transactional
    public ActivitySubmittedVO resubmitRejectedActivity(Long organizerId, Long id) {
        int updatedRows = activityMapper.resubmitRejectedActivity(id, organizerId);
        if (updatedRows > 0) {
            Activity activity = activityMapper.selectById(id);
            return new ActivitySubmittedVO(activity.getId(), activity.getTitle(), activity.getStatus());
        }

        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        if (!Objects.equals(activity.getOrganizerId(), organizerId)) {
            throw new ActivityOwnershipException();
        }
        throw new ActivityNotRejectedException();
    }

    /**
     * 验证发起人和活动状态后，取消自己待审核或已发布的活动。
     *
     * @param organizerId 当前登录用户 ID
     * @param id 活动 ID
     */
    @Override
    @Transactional
    public void cancelOrganizedActivity(Long organizerId, Long id) {
        int updatedRows = activityMapper.cancelOrganizedActivity(id, organizerId);
        if (updatedRows > 0) {
            Activity canceled = activityMapper.selectById(id);
            waitlistMapper.cancelAllWaitingByActivityId(id);
            outboxEventService.recordActivityCanceled(id, canceled == null ? "" : canceled.getTitle());
            activityCacheService.evictActivityStockAndListAfterCommit(id);
            return;
        }

        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        if (!Objects.equals(activity.getOrganizerId(), organizerId)) {
            throw new ActivityOwnershipException();
        }
        throw new ActivityNotCancellableException();
    }

    /**
     * 检查发起人、活动状态和开始时间后，显式将活动标记为完成。
     *
     * @param organizerId 当前登录用户 ID
     * @param id 活动 ID
     */
    @Override
    @Transactional
    public void completeOrganizedActivity(Long organizerId, Long id) {
        Activity activity = activityMapper.selectByIdForUpdate(id);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        if (!Objects.equals(activity.getOrganizerId(), organizerId)) {
            throw new ActivityOwnershipException();
        }
        if (activity.getStatus() != ActivityStatus.PUBLISHED) {
            throw new ActivityNotPublishedException();
        }
        if (activity.getStartAt().isAfter(activityMapper.selectUtcNow())) {
            throw new ActivityNotStartedException();
        }

        int updatedRows = activityMapper.completeStartedActivity(id, organizerId);
        if (updatedRows == 0) {
            throw new ActivityNotStartedException();
        }
        activityCacheService.evictActivityStockAndListAfterCommit(id);
    }

    /**
     * 取消违规的已发布活动并记录取消时间。
     *
     * @param id 活动 ID
     */
    @Override
    @Transactional
    public void cancelActivity(Long id) {
        int updatedRows = activityMapper.cancelPublishedActivity(id);
        if (updatedRows > 0) {
            Activity canceled = activityMapper.selectById(id);
            waitlistMapper.cancelAllWaitingByActivityId(id);
            outboxEventService.recordActivityCanceled(id, canceled == null ? "" : canceled.getTitle());
            activityCacheService.evictActivityStockAndListAfterCommit(id);
            return;
        }

        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new ActivityNotFoundException();
        }
        throw new ActivityNotPublishedException();
    }
}
