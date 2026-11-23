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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityCancelIntegrationTest {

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
    void organizerCanCancelPendingActivityAndCancellationTimeIsRecorded() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PENDING_REVIEW);

        mockMvc.perform(post("/api/v1/activities/{id}/cancel", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1));

        Activity canceled = activityMapper.selectById(activity.getId());
        assertEquals(ActivityStatus.CANCELED, canceled.getStatus());
        assertNotNull(canceled.getCanceledAt());
    }

    @Test
    void organizerCanCancelPublishedActivityWithoutDeletingRegistrationHistory() throws Exception {
        User organizer = createUser();
        User participant = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);
        createActiveRegistration(activity, participant);

        mockMvc.perform(post("/api/v1/activities/{id}/cancel", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1));

        Activity canceled = activityMapper.selectById(activity.getId());
        assertEquals(ActivityStatus.CANCELED, canceled.getStatus());
        assertNotNull(canceled.getCanceledAt());
        assertEquals(1L, registrationMapper.countActiveByActivityId(activity.getId()));
    }

    @Test
    void cancellationRequiresAuthentication() throws Exception {
        Activity activity = createActivity(createUser(), ActivityStatus.PENDING_REVIEW);

        mockMvc.perform(post("/api/v1/activities/{id}/cancel", activity.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void anotherUserCannotCancelTheActivity() throws Exception {
        User organizer = createUser();
        User caller = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/activities/{id}/cancel", activity.getId())
                        .header("Authorization", "Bearer " + createToken(caller)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.msg").value("FORBIDDEN"));

        assertEquals(ActivityStatus.PUBLISHED, activityMapper.selectById(activity.getId()).getStatus());
    }

    @Test
    void onlyPendingOrPublishedActivityCanBeCanceled() throws Exception {
        User organizer = createUser();
        String token = createToken(organizer);
        ActivityStatus[] unavailableStatuses = {
                ActivityStatus.REJECTED, ActivityStatus.CANCELED, ActivityStatus.COMPLETED
        };

        for (ActivityStatus activityStatus : unavailableStatuses) {
            Activity activity = createActivity(organizer, activityStatus);
            mockMvc.perform(post("/api/v1/activities/{id}/cancel", activity.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_CANCELLABLE"));
            assertEquals(activityStatus, activityMapper.selectById(activity.getId()).getStatus());
        }
    }

    @Test
    void missingActivityReturnsNotFound() throws Exception {
        User organizer = createUser();

        mockMvc.perform(post("/api/v1/activities/{id}/cancel", Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    private User createUser() {
        User user = new User();
        user.setUsername("u11_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("unused-test-hash");
        user.setNickname("U11 user");
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        return user;
    }

    private String createToken(User user) {
        return JwtUtil.createJWT(jwtSecret, 3_600_000L,
                Map.of("sub", user.getId().toString(), "role", user.getRoleCode()));
    }

    private Activity createActivity(User organizer, ActivityStatus status) {
        ActivityCategory category = new ActivityCategory();
        category.setName("U11 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U11 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U11 integration test activity description");
        activity.setSignupDeadline(now.plusDays(3));
        activity.setStartAt(now.plusDays(4));
        activity.setEndAt(now.plusDays(4).plusHours(2));
        activity.setVenueName("U11 test venue");
        activity.setAddress("U11 test address");
        activity.setMaxParticipants(10);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        activityMapper.insert(activity);
        return activity;
    }

    private void createActiveRegistration(Activity activity, User participant) {
        ActivityRegistration registration = new ActivityRegistration();
        registration.setActivityId(activity.getId());
        registration.setUserId(participant.getId());
        registration.setStatus("ACTIVE");
        registrationMapper.insert(registration);
    }
}
