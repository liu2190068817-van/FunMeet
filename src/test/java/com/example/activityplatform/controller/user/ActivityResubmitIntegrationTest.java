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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityResubmitIntegrationTest {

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
    void organizerCanResubmitRejectedActivityAndOldReviewFieldsAreCleared() throws Exception {
        User organizer = createUser();
        User reviewer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.REJECTED);
        activity.setReviewReason("请补充活动说明");
        activity.setReviewedBy(reviewer.getId());
        activity.setReviewedAt(LocalDateTime.now(ZoneOffset.UTC).minusHours(1));
        activityMapper.updateById(activity);

        mockMvc.perform(post("/api/v1/activities/{id}/resubmit", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.id").value(activity.getId()))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        Activity resubmitted = activityMapper.selectById(activity.getId());
        assertEquals(ActivityStatus.PENDING_REVIEW, resubmitted.getStatus());
        assertNull(resubmitted.getReviewReason());
        assertNull(resubmitted.getReviewedBy());
        assertNull(resubmitted.getReviewedAt());

        mockMvc.perform(get("/api/v1/activities/{id}", activity.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    @Test
    void resubmitRequiresAuthentication() throws Exception {
        Activity activity = createActivity(createUser(), ActivityStatus.REJECTED);

        mockMvc.perform(post("/api/v1/activities/{id}/resubmit", activity.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void anotherUserCannotResubmitActivity() throws Exception {
        User organizer = createUser();
        User caller = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.REJECTED);

        mockMvc.perform(post("/api/v1/activities/{id}/resubmit", activity.getId())
                        .header("Authorization", "Bearer " + createToken(caller)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.msg").value("FORBIDDEN"));

        assertEquals(ActivityStatus.REJECTED, activityMapper.selectById(activity.getId()).getStatus());
    }

    @Test
    void onlyRejectedActivityCanBeResubmitted() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/activities/{id}/resubmit", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_REJECTED"));

        assertEquals(ActivityStatus.PUBLISHED, activityMapper.selectById(activity.getId()).getStatus());
    }

    @Test
    void missingActivityReturnsNotFound() throws Exception {
        User organizer = createUser();

        mockMvc.perform(post("/api/v1/activities/{id}/resubmit", Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    private User createUser() {
        User user = new User();
        user.setUsername("u10_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("unused-test-hash");
        user.setNickname("U10 user");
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
        category.setName("U10 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U10 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U10 integration test activity description");
        activity.setSignupDeadline(now.plusDays(3));
        activity.setStartAt(now.plusDays(4));
        activity.setEndAt(now.plusDays(4).plusHours(2));
        activity.setVenueName("U10 test venue");
        activity.setAddress("U10 test address");
        activity.setMaxParticipants(10);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        activityMapper.insert(activity);
        return activity;
    }
}
