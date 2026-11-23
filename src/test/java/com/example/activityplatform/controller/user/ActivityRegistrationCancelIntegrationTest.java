package com.example.activityplatform.controller.user;

import com.example.activityplatform.common.utils.JwtUtil;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.mapper.ActivityCategoryMapper;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.entity.ActivityCategory;
import com.example.activityplatform.pojo.entity.ActivityRegistration;
import com.example.activityplatform.pojo.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityRegistrationCancelIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ActivityMapper activityMapper;

    @Autowired
    private ActivityCategoryMapper categoryMapper;

    @Autowired
    private ActivityRegistrationMapper registrationMapper;

    @Autowired
    private UserMapper userMapper;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    void participantCanCancelAfterSignupDeadlineBeforeActivityStarts() throws Exception {
        User organizer = createUser();
        User participant = createUser();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                now.minusHours(1), now.plusHours(1));
        ActivityRegistration registration = createActiveRegistration(activity, participant);

        mockMvc.perform(delete("/api/v1/activities/{id}/registrations/me", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1));

        ActivityRegistration canceled = registrationMapper.selectById(registration.getId());
        assertEquals("CANCELED", canceled.getStatus());
        assertNotNull(canceled.getCanceledAt());
        assertEquals(0, activityMapper.selectById(activity.getId()).getCurrentParticipants());
        assertEquals(0L, registrationMapper.countActiveByActivityId(activity.getId()));
    }

    @Test
    void repeatedCancellationIsSuccessfulAndDoesNotReleaseAnotherSlot() throws Exception {
        User organizer = createUser();
        User participant = createUser();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                now.plusHours(1), now.plusDays(1));
        ActivityRegistration registration = createActiveRegistration(activity, participant);
        String token = createToken(participant);

        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(delete("/api/v1/activities/{id}/registrations/me", activity.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(1));
        }

        assertEquals("CANCELED", registrationMapper.selectById(registration.getId()).getStatus());
        assertEquals(0, activityMapper.selectById(activity.getId()).getCurrentParticipants());
    }

    @Test
    void participantCannotCancelAfterActivityHasStarted() throws Exception {
        User organizer = createUser();
        User participant = createUser();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                now.minusDays(1), now.minusMinutes(1));
        ActivityRegistration registration = createActiveRegistration(activity, participant);

        mockMvc.perform(delete("/api/v1/activities/{id}/registrations/me", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_ALREADY_STARTED"));

        assertEquals("ACTIVE", registrationMapper.selectById(registration.getId()).getStatus());
        assertEquals(1, activityMapper.selectById(activity.getId()).getCurrentParticipants());
    }

    @Test
    void userCannotCancelAnotherParticipantsRegistration() throws Exception {
        User organizer = createUser();
        User participant = createUser();
        User caller = createUser();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                now.plusHours(1), now.plusDays(1));
        ActivityRegistration registration = createActiveRegistration(activity, participant);

        mockMvc.perform(delete("/api/v1/activities/{id}/registrations/me", activity.getId())
                        .header("Authorization", "Bearer " + createToken(caller)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("REGISTRATION_NOT_FOUND"));

        assertEquals("ACTIVE", registrationMapper.selectById(registration.getId()).getStatus());
        assertEquals(1, activityMapper.selectById(activity.getId()).getCurrentParticipants());
    }

    @Test
    void cancellationRequiresAnExistingRegistration() throws Exception {
        User organizer = createUser();
        User participant = createUser();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                now.plusHours(1), now.plusDays(1));

        mockMvc.perform(delete("/api/v1/activities/{id}/registrations/me", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("REGISTRATION_NOT_FOUND"));

        assertEquals(0, activityMapper.selectById(activity.getId()).getCurrentParticipants());
    }

    @Test
    void cancellationRequiresAuthentication() throws Exception {
        mockMvc.perform(delete("/api/v1/activities/{id}/registrations/me", 1L))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void missingActivityReturnsNotFound() throws Exception {
        User participant = createUser();

        mockMvc.perform(delete("/api/v1/activities/{id}/registrations/me", Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    private User createUser() {
        User user = new User();
        user.setUsername("u16_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("unused-test-hash");
        user.setNickname("U16 user");
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        return user;
    }

    private String createToken(User user) {
        return JwtUtil.createJWT(jwtSecret, 3_600_000L,
                Map.of("sub", user.getId().toString(), "role", user.getRoleCode()));
    }

    private Activity createActivity(User organizer, ActivityStatus status,
                                    LocalDateTime signupDeadline, LocalDateTime startAt) {
        ActivityCategory category = new ActivityCategory();
        category.setName("U16 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U16 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U16 integration test activity description");
        activity.setSignupDeadline(signupDeadline);
        activity.setStartAt(startAt);
        activity.setEndAt(startAt.plusHours(2));
        activity.setVenueName("U16 test venue");
        activity.setAddress("U16 test address");
        activity.setMaxParticipants(10);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        activityMapper.insert(activity);
        return activity;
    }

    private ActivityRegistration createActiveRegistration(Activity activity, User participant) {
        ActivityRegistration registration = new ActivityRegistration();
        registration.setActivityId(activity.getId());
        registration.setUserId(participant.getId());
        registration.setStatus("ACTIVE");
        registration.setRegisteredAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        registrationMapper.insert(registration);
        activity.setCurrentParticipants(1);
        activityMapper.updateById(activity);
        return registration;
    }
}