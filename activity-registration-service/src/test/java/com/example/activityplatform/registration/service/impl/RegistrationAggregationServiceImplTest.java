package com.example.activityplatform.registration.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.activityplatform.api.client.ActivityInternalClient;
import com.example.activityplatform.api.client.UserInternalClient;
import com.example.activityplatform.api.dto.ActivitySnapshotDTO;
import com.example.activityplatform.api.dto.ActivitySummaryDTO;
import com.example.activityplatform.api.dto.UserSummaryDTO;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.registration.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.registration.pojo.entity.ActivityRegistration;
import com.example.activityplatform.registration.pojo.vo.ActivityRegistrationListVO;
import com.example.activityplatform.registration.pojo.vo.MyActivityRegistrationVO;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * 报名服务跨服务 OpenFeign 聚合逻辑单元测试（U14 / U17）。
 */
class RegistrationAggregationServiceImplTest {

    private ActivityRegistrationMapper registrationMapper;
    private ActivityInternalClient activityInternalClient;
    private UserInternalClient userInternalClient;
    private RegistrationAggregationServiceImpl service;

    @BeforeEach
    void setUp() {
        registrationMapper = mock(ActivityRegistrationMapper.class);
        activityInternalClient = mock(ActivityInternalClient.class);
        userInternalClient = mock(UserInternalClient.class);
        service = new RegistrationAggregationServiceImpl(
                registrationMapper, activityInternalClient, userInternalClient);
    }

    @Test
    void shouldRejectNonOrganizerViewingActivityRegistrations() {
        ActivitySnapshotDTO snapshot = new ActivitySnapshotDTO();
        snapshot.setId(100L);
        snapshot.setOrganizerId(1L);
        when(activityInternalClient.getActivitySnapshot(100L)).thenReturn(Result.success(snapshot));

        assertThatThrownBy(() -> service.listActivityRegistrations(100L, 2L, "USER"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldAggregateUserSummariesForOrganizer() {
        ActivitySnapshotDTO snapshot = new ActivitySnapshotDTO();
        snapshot.setId(100L);
        snapshot.setOrganizerId(1L);
        when(activityInternalClient.getActivitySnapshot(100L)).thenReturn(Result.success(snapshot));

        ActivityRegistration reg = new ActivityRegistration();
        reg.setId(10L);
        reg.setActivityId(100L);
        reg.setUserId(20L);
        reg.setStatus("ACTIVE");
        reg.setRegisteredAt(Instant.parse("2026-11-27T10:00:00Z"));
        when(registrationMapper.selectList(any())).thenReturn(List.of(reg));

        UserSummaryDTO user = new UserSummaryDTO();
        user.setId(20L);
        user.setNickname("Lucy");
        user.setAvatarUrl("https://example.test/lucy.png");
        when(userInternalClient.batchGetUserSummaries(List.of(20L))).thenReturn(Result.success(List.of(user)));

        List<ActivityRegistrationListVO> result = service.listActivityRegistrations(100L, 1L, "USER");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getNickname()).isEqualTo("Lucy");
        assertThat(result.get(0).getAvatarUrl()).isEqualTo("https://example.test/lucy.png");
    }

    @Test
    void shouldAggregateActivitySummariesForMyRegistrations() {
        ActivityRegistration reg = new ActivityRegistration();
        reg.setId(11L);
        reg.setActivityId(200L);
        reg.setUserId(20L);
        reg.setStatus("ACTIVE");
        reg.setRegisteredAt(Instant.parse("2026-11-27T10:00:00Z"));
        when(registrationMapper.selectList(any())).thenReturn(List.of(reg));

        ActivitySummaryDTO summary = new ActivitySummaryDTO();
        summary.setId(200L);
        summary.setTitle("周末羽毛球");
        summary.setStatus(ActivityStatus.PUBLISHED);
        summary.setVenueName("体育馆 A 场");
        when(activityInternalClient.batchGetActivitySummaries(List.of(200L)))
                .thenReturn(Result.success(List.of(summary)));

        List<MyActivityRegistrationVO> result = service.listMyRegistrations(20L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("周末羽毛球");
        assertThat(result.get(0).getVenueName()).isEqualTo("体育馆 A 场");
    }
}
