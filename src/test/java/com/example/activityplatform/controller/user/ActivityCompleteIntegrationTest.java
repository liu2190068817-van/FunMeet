package com.example.activityplatform.controller.user;

import com.example.activityplatform.common.utils.JwtUtil;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.mapper.ActivityCategoryMapper;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.entity.ActivityCategory;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityCompleteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ActivityMapper activityMapper;

    @Autowired
    private ActivityCategoryMapper categoryMapper;

    @Autowired
    private UserMapper userMapper;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    void organizerCanMarkStartedPublishedActivityCompleted() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5));

        mockMvc.perform(post("/api/v1/activities/{id}/complete", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1));

        Activity completed = activityMapper.selectById(activity.getId());
        assertEquals(ActivityStatus.COMPLETED, completed.getStatus());
        assertNotNull(completed.getCompletedAt());
        mockMvc.perform(get("/api/v1/activities/{id}", activity.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    @Test
    void activityDoesNotCompleteAutomaticallyBeforeOrganizerCallsEndpoint() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));

        assertEquals(ActivityStatus.PUBLISHED, activityMapper.selectById(activity.getId()).getStatus());
    }

    @Test
    void cannotCompleteActivityBeforeItsStartTime() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                LocalDateTime.now(ZoneOffset.UTC).plusHours(1));

        mockMvc.perform(post("/api/v1/activities/{id}/complete", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_STARTED"));

        assertEquals(ActivityStatus.PUBLISHED, activityMapper.selectById(activity.getId()).getStatus());
    }

    @Test
    void onlyPublishedActivityCanBeCompleted() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PENDING_REVIEW,
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));

        mockMvc.perform(post("/api/v1/activities/{id}/complete", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_PUBLISHED"));

        assertEquals(ActivityStatus.PENDING_REVIEW, activityMapper.selectById(activity.getId()).getStatus());
    }

    @Test
    void anotherUserCannotMarkActivityCompleted() throws Exception {
        User organizer = createUser();
        User caller = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));

        mockMvc.perform(post("/api/v1/activities/{id}/complete", activity.getId())
                        .header("Authorization", "Bearer " + createToken(caller)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.msg").value("FORBIDDEN"));

        assertEquals(ActivityStatus.PUBLISHED, activityMapper.selectById(activity.getId()).getStatus());
    }

    @Test
    void completionRequiresAuthenticationAndExistingActivity() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));

        mockMvc.perform(post("/api/v1/activities/{id}/complete", activity.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));

        mockMvc.perform(post("/api/v1/activities/{id}/complete", Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    private User createUser() {
        User user = new User();
        user.setUsername("u12_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("unused-test-hash");
        user.setNickname("U12 user");
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        return user;
    }

    private String createToken(User user) {
        return JwtUtil.createJWT(jwtSecret, 3_600_000L,
                Map.of("sub", user.getId().toString(), "role", user.getRoleCode()));
    }

    private Activity createActivity(User organizer, ActivityStatus status, LocalDateTime startAt) {
        ActivityCategory category = new ActivityCategory();
        category.setName("U12 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U12 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U12 integration test activity description");
        activity.setSignupDeadline(startAt.minusDays(1));
        activity.setStartAt(startAt);
        activity.setEndAt(startAt.plusHours(2));
        activity.setVenueName("U12 test venue");
        activity.setAddress("U12 test address");
        activity.setMaxParticipants(10);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        activityMapper.insert(activity);
        return activity;
    }
}
