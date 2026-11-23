package com.example.activityplatform.controller.user;

import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.mapper.ActivityCategoryMapper;
import com.example.activityplatform.mapper.ActivityMapper;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.entity.ActivityCategory;
import com.example.activityplatform.pojo.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityDetailIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ActivityMapper activityMapper;

    @Autowired
    private ActivityCategoryMapper categoryMapper;

    @Autowired
    private UserMapper userMapper;

    @Test
    void publishedActivityDetailIsAvailableAnonymouslyAndContainsPublicFields() throws Exception {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Activity activity = createActivity(ActivityStatus.PUBLISHED, now.plusDays(1), now.plusDays(2), 20, 7);
        activity.setTitle("U07公开活动详情");
        activity.setDescription("用于验证活动详情接口返回完整介绍的测试活动。");
        activityMapper.updateById(activity);

        mockMvc.perform(get("/api/v1/activities/{id}", activity.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.id").value(activity.getId()))
                .andExpect(jsonPath("$.data.title").value("U07公开活动详情"))
                .andExpect(jsonPath("$.data.description").value("用于验证活动详情接口返回完整介绍的测试活动。"))
                .andExpect(jsonPath("$.data.categoryId").value(activity.getCategoryId()))
                .andExpect(jsonPath("$.data.categoryName").exists())
                .andExpect(jsonPath("$.data.venueName").value("U07测试场地"))
                .andExpect(jsonPath("$.data.address").value("U07测试地址"))
                .andExpect(jsonPath("$.data.maxParticipants").value(20))
                .andExpect(jsonPath("$.data.currentParticipants").value(7))
                .andExpect(jsonPath("$.data.registrationStatus").value("OPEN"))
                .andExpect(jsonPath("$.data.reviewReason").doesNotExist())
                .andExpect(jsonPath("$.data.reviewedBy").doesNotExist())
                .andExpect(jsonPath("$.data.organizerId").doesNotExist());
    }

    @Test
    void publishedActivityDetailShowsFullAndClosedRegistrationStatuses() throws Exception {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Activity fullActivity = createActivity(ActivityStatus.PUBLISHED, now.plusDays(1), now.plusDays(2), 5, 5);
        Activity closedActivity = createActivity(ActivityStatus.PUBLISHED, now.minusMinutes(1), now.plusHours(2), 5, 2);

        mockMvc.perform(get("/api/v1/activities/{id}", fullActivity.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.registrationStatus").value("FULL"));

        mockMvc.perform(get("/api/v1/activities/{id}", closedActivity.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.registrationStatus").value("CLOSED"));
    }

    @Test
    void missingAndNonPublishedActivitiesReturnSameNotFoundResponse() throws Exception {
        for (ActivityStatus activityStatus : ActivityStatus.values()) {
            if (activityStatus == ActivityStatus.PUBLISHED) {
                continue;
            }
            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            Activity hiddenActivity = createActivity(activityStatus, now.plusDays(1), now.plusDays(2), 10, 0);

            mockMvc.perform(get("/api/v1/activities/{id}", hiddenActivity.getId()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
        }

        mockMvc.perform(get("/api/v1/activities/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    @Test
    void nonNumericActivityIdReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/activities/{id}", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_ID"));
    }

    private Activity createActivity(ActivityStatus activityStatus, LocalDateTime signupDeadline,
                                    LocalDateTime startAt, int maxParticipants, int currentParticipants) {
        User organizer = new User();
        organizer.setUsername("u07_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        organizer.setPasswordHash("not-used-by-this-test");
        organizer.setNickname("U07 organizer");
        organizer.setRoleCode("USER");
        organizer.setStatus("ACTIVE");
        userMapper.insert(organizer);

        ActivityCategory category = new ActivityCategory();
        category.setName("U07 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U07 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U07 integration test description");
        activity.setStartAt(startAt);
        activity.setEndAt(startAt.plusHours(2));
        activity.setSignupDeadline(signupDeadline);
        activity.setVenueName("U07测试场地");
        activity.setAddress("U07测试地址");
        activity.setMaxParticipants(maxParticipants);
        activity.setCurrentParticipants(currentParticipants);
        activity.setStatus(activityStatus);
        activityMapper.insert(activity);
        return activity;
    }
}