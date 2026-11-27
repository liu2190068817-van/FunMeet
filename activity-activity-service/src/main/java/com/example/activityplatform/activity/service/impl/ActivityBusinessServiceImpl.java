package com.example.activityplatform.activity.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.activityplatform.activity.mapper.ActivityCategoryMapper;
import com.example.activityplatform.activity.mapper.ActivityMapper;
import com.example.activityplatform.activity.pojo.dto.ActivityCommandDTO;
import com.example.activityplatform.activity.pojo.entity.Activity;
import com.example.activityplatform.activity.pojo.entity.ActivityCategory;
import com.example.activityplatform.activity.service.ActivityBusinessService;
import com.example.activityplatform.api.client.RegistrationInternalClient;
import com.example.activityplatform.common.PageResult;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.enumeration.ActivityStatus;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * 活动核心业务服务实现类。
 */
@Service
@RequiredArgsConstructor
public class ActivityBusinessServiceImpl implements ActivityBusinessService {

    private final ActivityMapper activityMapper;
    private final ActivityCategoryMapper categoryMapper;
    private final RegistrationInternalClient registrationInternalClient;

    @Override
    public PageResult<Activity> listPublicActivities(String keyword, Long categoryId, int page, int pageSize) {
        if (page < 1 || pageSize < 1 || pageSize > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_ACTIVITY_QUERY");
        }
        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<Activity>()
                .eq(Activity::getStatus, ActivityStatus.PUBLISHED.name())
                .orderByAsc(Activity::getStartAt)
                .orderByAsc(Activity::getId);
        if (keyword != null && !keyword.trim().isEmpty()) {
            wrapper.like(Activity::getTitle, keyword.trim());
        }
        if (categoryId != null) {
            wrapper.eq(Activity::getCategoryId, categoryId);
        }
        Long total = activityMapper.selectCount(wrapper);
        long offset = (long) (page - 1) * pageSize;
        wrapper.last("LIMIT " + offset + ", " + pageSize);
        List<Activity> records = activityMapper.selectList(wrapper);
        return new PageResult<>(total == null ? 0L : total, records);
    }

    @Override
    public Activity getPublicDetail(Long id) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null || !ActivityStatus.PUBLISHED.name().equals(activity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ACTIVITY_NOT_FOUND");
        }
        return activity;
    }

    @Override
    public Activity createActivity(Long organizerId, ActivityCommandDTO request) {
        if (request == null || request.getTitle() == null || request.getTitle().trim().isEmpty()
                || request.getCategoryId() == null || request.getStartAt() == null
                || request.getEndAt() == null || request.getSignupDeadline() == null
                || request.getMaxParticipants() == null || request.getMaxParticipants() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_ACTIVITY_REQUEST");
        }
        if (!request.getSignupDeadline().isBefore(request.getStartAt())
                || !request.getStartAt().isBefore(request.getEndAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_ACTIVITY_REQUEST");
        }
        ActivityCategory category = categoryMapper.selectById(request.getCategoryId());
        if (category == null || !Boolean.TRUE.equals(category.getEnabled())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_ACTIVITY_REQUEST");
        }
        Activity activity = new Activity();
        activity.setOrganizerId(organizerId);
        activity.setCategoryId(request.getCategoryId());
        activity.setTitle(request.getTitle().trim());
        activity.setDescription(request.getDescription() == null ? "" : request.getDescription());
        activity.setStartAt(request.getStartAt());
        activity.setEndAt(request.getEndAt());
        activity.setSignupDeadline(request.getSignupDeadline());
        activity.setVenueName(request.getVenueName() == null ? "" : request.getVenueName().trim());
        activity.setAddress(request.getAddress() == null ? "" : request.getAddress().trim());
        activity.setMaxParticipants(request.getMaxParticipants());
        activity.setCurrentParticipants(0);
        activity.setStatus(ActivityStatus.PENDING_REVIEW.name());
        activityMapper.insert(activity);
        return activity;
    }

    @Override
    public Activity updateActivity(Long id, Long organizerId, ActivityCommandDTO request) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ACTIVITY_NOT_FOUND");
        }
        if (!Objects.equals(activity.getOrganizerId(), organizerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "FORBIDDEN");
        }
        if (ActivityStatus.CANCELED.name().equals(activity.getStatus())
                || ActivityStatus.COMPLETED.name().equals(activity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_EDITABLE");
        }
        Result<Integer> activeCountRes = registrationInternalClient.countActiveRegistrations(id);
        int activeCount = (activeCountRes != null && activeCountRes.getData() != null) ? activeCountRes.getData() : 0;
        if (activeCount > 0 && (request.getStartAt() != null || request.getEndAt() != null
                || request.getSignupDeadline() != null || request.getVenueName() != null
                || request.getAddress() != null)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_HAS_ACTIVE_REGISTRATIONS");
        }
        if (request.getMaxParticipants() != null) {
            if (request.getMaxParticipants() < activeCount) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_CAPACITY_BELOW_REGISTRATIONS");
            }
            activity.setMaxParticipants(request.getMaxParticipants());
        }
        if (request.getTitle() != null && !request.getTitle().trim().isEmpty()) {
            activity.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            activity.setDescription(request.getDescription());
        }
        activityMapper.updateById(activity);
        return activity;
    }

    @Override
    public Activity resubmitActivity(Long id, Long organizerId) {
        Activity activity = requireOwnedActivity(id, organizerId);
        if (!ActivityStatus.REJECTED.name().equals(activity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_REJECTED");
        }
        activity.setStatus(ActivityStatus.PENDING_REVIEW.name());
        activity.setReviewReason(null);
        activity.setReviewedBy(null);
        activity.setReviewedAt(null);
        activityMapper.updateById(activity);
        return activity;
    }

    @Override
    public void cancelByOrganizer(Long id, Long organizerId) {
        Activity activity = requireOwnedActivity(id, organizerId);
        if (!ActivityStatus.PENDING_REVIEW.name().equals(activity.getStatus())
                && !ActivityStatus.PUBLISHED.name().equals(activity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_CANCELLABLE");
        }
        activity.setStatus(ActivityStatus.CANCELED.name());
        activity.setCanceledAt(Instant.now());
        activityMapper.updateById(activity);
    }

    @Override
    public void completeActivity(Long id, Long organizerId) {
        Activity activity = requireOwnedActivity(id, organizerId);
        if (!ActivityStatus.PUBLISHED.name().equals(activity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_PUBLISHED");
        }
        if (activity.getStartAt() != null && Instant.now().isBefore(activity.getStartAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_STARTED");
        }
        activity.setStatus(ActivityStatus.COMPLETED.name());
        activity.setCompletedAt(Instant.now());
        activityMapper.updateById(activity);
    }

    @Override
    public List<Activity> listOrganizedActivities(Long organizerId) {
        return activityMapper.selectList(new LambdaQueryWrapper<Activity>()
                .eq(Activity::getOrganizerId, organizerId)
                .orderByDesc(Activity::getCreatedAt)
                .orderByDesc(Activity::getId));
    }

    @Override
    public List<Activity> listAdminActivities(String status) {
        LambdaQueryWrapper<Activity> wrapper = new LambdaQueryWrapper<Activity>()
                .orderByDesc(Activity::getCreatedAt)
                .orderByDesc(Activity::getId);
        if (status != null && !status.isBlank()) {
            wrapper.eq(Activity::getStatus, status.trim());
        }
        return activityMapper.selectList(wrapper);
    }

    @Override
    public void approveActivity(Long id, Long adminId) {
        Activity activity = requireActivity(id);
        if (!ActivityStatus.PENDING_REVIEW.name().equals(activity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_PENDING_REVIEW");
        }
        activity.setStatus(ActivityStatus.PUBLISHED.name());
        activity.setReviewedBy(adminId);
        activity.setReviewedAt(Instant.now());
        activityMapper.updateById(activity);
    }

    @Override
    public void rejectActivity(Long id, Long adminId, String reason) {
        if (reason == null || reason.trim().isEmpty() || reason.trim().length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_ACTIVITY_REJECTION");
        }
        Activity activity = requireActivity(id);
        if (!ActivityStatus.PENDING_REVIEW.name().equals(activity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_PENDING_REVIEW");
        }
        activity.setStatus(ActivityStatus.REJECTED.name());
        activity.setReviewReason(reason.trim());
        activity.setReviewedBy(adminId);
        activity.setReviewedAt(Instant.now());
        activityMapper.updateById(activity);
    }

    @Override
    public void cancelByAdmin(Long id) {
        Activity activity = requireActivity(id);
        if (!ActivityStatus.PUBLISHED.name().equals(activity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ACTIVITY_NOT_PUBLISHED");
        }
        activity.setStatus(ActivityStatus.CANCELED.name());
        activity.setCanceledAt(Instant.now());
        activityMapper.updateById(activity);
    }

    private Activity requireActivity(Long id) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ACTIVITY_NOT_FOUND");
        }
        return activity;
    }

    private Activity requireOwnedActivity(Long id, Long organizerId) {
        Activity activity = requireActivity(id);
        if (!Objects.equals(activity.getOrganizerId(), organizerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "FORBIDDEN");
        }
        return activity;
    }
}
