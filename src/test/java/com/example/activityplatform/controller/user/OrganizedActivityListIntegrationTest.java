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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class OrganizedActivityListIntegrationTest {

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
    void returnsAllOwnActivityStatusesAndDoesNotExposeOtherUsersActivities() throws Exception {
        User organizer = createUser("owner");
        User otherUser = createUser("other");
        ActivityStatus[] statuses = {
                ActivityStatus.PENDING_REVIEW,
                ActivityStatus.REJECTED,
                ActivityStatus.PUBLISHED,
                ActivityStatus.CANCELED,
                ActivityStatus.COMPLETED
        };

        for (ActivityStatus activityStatus : statuses) {
            createActivity(organizer, activityStatus);
        }
        Activity otherUsersActivity = createActivity(otherUser, ActivityStatus.PUBLISHED);

        MvcResult result = mockMvc.perform(get("/api/v1/users/me/organized-activities")
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .queryParam("organizerId", otherUser.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.length()").value(5))
                .andExpect(jsonPath("$.data[?(@.status == 'PENDING_REVIEW')]").isNotEmpty())
                .andExpect(jsonPath("$.data[?(@.status == 'REJECTED')]").isNotEmpty())
                .andExpect(jsonPath("$.data[?(@.status == 'PUBLISHED')]").isNotEmpty())
                .andExpect(jsonPath("$.data[?(@.status == 'CANCELED')]").isNotEmpty())
                .andExpect(jsonPath("$.data[?(@.status == 'COMPLETED')]").isNotEmpty())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        assertTrue(responseBody.contains("U13 rejection reason"));
        assertTrue(!responseBody.contains(otherUsersActivity.getTitle()));
        assertTrue(!responseBody.contains("reviewedBy"));
        assertTrue(!responseBody.contains("organizerId"));
    }

    @Test
    void returnsEmptyListWhenUserHasNotOrganizedActivities() throws Exception {
        User user = createUser("empty");

        mockMvc.perform(get("/api/v1/users/me/organized-activities")
                        .header("Authorization", "Bearer " + createToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void organizedActivityListRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/me/organized-activities"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    private User createUser(String suffix) {
        User user = new User();
        user.setUsername("u13_" + suffix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        user.setPasswordHash("unused-test-hash");
        user.setNickname("U13 " + suffix);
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
        category.setName("U13 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U13 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U13 integration test activity description");
        activity.setSignupDeadline(now.plusDays(3));
        activity.setStartAt(now.plusDays(4));
        activity.setEndAt(now.plusDays(4).plusHours(2));
        activity.setVenueName("U13 test venue");
        activity.setAddress("U13 test address");
        activity.setMaxParticipants(10);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        if (status == ActivityStatus.REJECTED) {
            activity.setReviewReason("U13 rejection reason");
        }
        activityMapper.insert(activity);
        return activity;
    }
}