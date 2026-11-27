package com.example.activityplatform.service.impl;

import com.example.activityplatform.cache.ActivityCacheService;
import com.example.activityplatform.outbox.OutboxEventService;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.enumeration.RegistrationStatus;
import com.example.activityplatform.exception.ActivityNotFoundException;
import com.example.activityplatform.exception.ActivityNotPendingReviewException;
import com.example.activityplatform.exception.ActivityNotPublishedException;
import com.example.activityplatform.exception.InvalidActivityRejectionRequestException;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityCategoryMapper;
import com.example.activityplatform.mapper.ActivityWaitlistMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.vo.AdminActivityListVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivityServiceImplTest {

    @Mock
    private ActivityMapper activityMapper;

    @Mock
    private ActivityCategoryMapper categoryMapper;

    @Mock
    private ActivityWaitlistMapper waitlistMapper;

    @Mock
    private ActivityCacheService activityCacheService;

    @Mock
    private OutboxEventService outboxEventService;

    @InjectMocks
    private ActivityServiceImpl activityService;

    @Test
    void calculateRegistrationStatusReturnsClosedAtSignupDeadlineBoundary() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 22, 12, 0);

        RegistrationStatus result = ActivityServiceImpl.calculateRegistrationStatus(
                now, now.plusHours(2), 0, 10, now);

        assertEquals(RegistrationStatus.CLOSED, result);
    }

    @Test
    void calculateRegistrationStatusReturnsClosedAtActivityStartBoundary() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 22, 12, 0);

        RegistrationStatus result = ActivityServiceImpl.calculateRegistrationStatus(
                now.plusHours(1), now, 0, 10, now);

        assertEquals(RegistrationStatus.CLOSED, result);
    }

    @Test
    void calculateRegistrationStatusReturnsFullBeforeDeadline() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 22, 12, 0);

        RegistrationStatus result = ActivityServiceImpl.calculateRegistrationStatus(
                now.plusHours(1), now.plusHours(2), 10, 10, now);

        assertEquals(RegistrationStatus.FULL, result);
    }

    @Test
    void calculateRegistrationStatusReturnsOpenWhenTimeAndCapacityAllowRegistration() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 22, 12, 0);

        RegistrationStatus result = ActivityServiceImpl.calculateRegistrationStatus(
                now.plusHours(1), now.plusHours(2), 9, 10, now);

        assertEquals(RegistrationStatus.OPEN, result);
    }

    @Test
    void listAdminActivitiesQueriesAllStatusesWhenFilterIsNotProvided() {
        List<AdminActivityListVO> activities = List.of(new AdminActivityListVO());
        when(activityMapper.selectAdminActivities(null)).thenReturn(activities);

        List<AdminActivityListVO> result = activityService.listAdminActivities(null);

        assertEquals(activities, result);
        verify(activityMapper).selectAdminActivities(null);
    }

    @Test
    void listAdminActivitiesPassesStatusFilterToMapper() {
        List<AdminActivityListVO> activities = List.of(new AdminActivityListVO());
        when(activityMapper.selectAdminActivities(ActivityStatus.PENDING_REVIEW)).thenReturn(activities);

        List<AdminActivityListVO> result = activityService.listAdminActivities(ActivityStatus.PENDING_REVIEW);

        assertEquals(activities, result);
        verify(activityMapper).selectAdminActivities(ActivityStatus.PENDING_REVIEW);
    }

    @Test
    void cancelActivityCancelsPublishedActivity() {
        when(activityMapper.cancelPublishedActivity(8L)).thenReturn(1);

        activityService.cancelActivity(8L);

        verify(activityMapper).cancelPublishedActivity(8L);
    }

    @Test
    void cancelActivityRejectsMissingActivity() {
        when(activityMapper.cancelPublishedActivity(404L)).thenReturn(0);
        when(activityMapper.selectById(404L)).thenReturn(null);

        assertThrows(ActivityNotFoundException.class,
                () -> activityService.cancelActivity(404L));
    }

    @Test
    void cancelActivityRejectsActivityThatIsNotPublished() {
        Activity activity = new Activity();
        activity.setId(7L);
        activity.setStatus(ActivityStatus.PENDING_REVIEW);
        when(activityMapper.cancelPublishedActivity(7L)).thenReturn(0);
        when(activityMapper.selectById(7L)).thenReturn(activity);

        assertThrows(ActivityNotPublishedException.class,
                () -> activityService.cancelActivity(7L));
    }

    @Test
    void rejectActivityStoresTrimmedReason() {
        when(activityMapper.rejectPendingActivity(1L, 99L, "信息不完整")).thenReturn(1);

        activityService.rejectActivity(1L, 99L, "  信息不完整  ");

        verify(activityMapper).rejectPendingActivity(1L, 99L, "信息不完整");
    }

    @Test
    void rejectActivityRejectsBlankReason() {
        assertThrows(InvalidActivityRejectionRequestException.class,
                () -> activityService.rejectActivity(1L, 99L, "   "));
    }

    @Test
    void rejectActivityRejectsReasonLongerThanDatabaseField() {
        String reason = "x".repeat(501);

        assertThrows(InvalidActivityRejectionRequestException.class,
                () -> activityService.rejectActivity(1L, 99L, reason));
    }

    @Test
    void rejectActivityRejectsMissingActivity() {
        when(activityMapper.rejectPendingActivity(404L, 99L, "原因")).thenReturn(0);
        when(activityMapper.selectById(404L)).thenReturn(null);

        assertThrows(ActivityNotFoundException.class,
                () -> activityService.rejectActivity(404L, 99L, "原因"));
    }

    @Test
    void rejectActivityRejectsActivityThatIsNotPendingReview() {
        Activity activity = new Activity();
        activity.setId(3L);
        activity.setStatus(ActivityStatus.PUBLISHED);
        when(activityMapper.rejectPendingActivity(3L, 99L, "原因")).thenReturn(0);
        when(activityMapper.selectById(3L)).thenReturn(activity);

        assertThrows(ActivityNotPendingReviewException.class,
                () -> activityService.rejectActivity(3L, 99L, "原因"));
    }

    @Test
    void approveActivityChangesPendingActivityToPublished() {
        when(activityMapper.approvePendingActivity(1L, 99L)).thenReturn(1);

        activityService.approveActivity(1L, 99L);

        verify(activityMapper).approvePendingActivity(1L, 99L);
    }

    @Test
    void approveActivityRejectsMissingActivity() {
        when(activityMapper.approvePendingActivity(404L, 99L)).thenReturn(0);
        when(activityMapper.selectById(404L)).thenReturn(null);

        assertThrows(ActivityNotFoundException.class,
                () -> activityService.approveActivity(404L, 99L));
    }

    @Test
    void approveActivityRejectsActivityThatIsNotPendingReview() {
        Activity activity = new Activity();
        activity.setId(3L);
        activity.setStatus(ActivityStatus.PUBLISHED);
        when(activityMapper.approvePendingActivity(3L, 99L)).thenReturn(0);
        when(activityMapper.selectById(3L)).thenReturn(activity);

        assertThrows(ActivityNotPendingReviewException.class,
                () -> activityService.approveActivity(3L, 99L));
    }

    @Test
    void approveActivityRejectsWhenConditionalUpdateDoesNotMatch() {
        Activity activity = new Activity();
        activity.setId(5L);
        activity.setStatus(ActivityStatus.PUBLISHED);
        when(activityMapper.approvePendingActivity(5L, 99L)).thenReturn(0);
        when(activityMapper.selectById(5L)).thenReturn(activity);

        assertThrows(ActivityNotPendingReviewException.class,
                () -> activityService.approveActivity(5L, 99L));
    }
}