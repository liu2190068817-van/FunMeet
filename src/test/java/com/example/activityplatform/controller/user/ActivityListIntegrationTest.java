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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Month;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityListIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ActivityMapper activityMapper;

    @Autowired
    private ActivityCategoryMapper categoryMapper;

    @Autowired
    private UserMapper userMapper;

    @Test
    void publicActivityListFiltersSortsAndPaginatesWithoutAuthentication() throws Exception {
        User organizer = createOrganizer();
        ActivityCategory category = createCategory("U06 badminton");
        ActivityCategory otherCategory = createCategory("U06 other");
        Activity first = createActivity(organizer, category, "Badminton evening", ActivityStatus.PUBLISHED,
                LocalDateTime.of(2026, Month.DECEMBER, 10, 18, 0));
        Activity second = createActivity(organizer, category, "Badminton morning", ActivityStatus.PUBLISHED,
                LocalDateTime.of(2026, Month.DECEMBER, 5, 9, 0));
        createActivity(organizer, category, "Hidden review", ActivityStatus.PENDING_REVIEW,
                LocalDateTime.of(2026, Month.DECEMBER, 2, 9, 0));
        createActivity(organizer, category, "Hidden rejected", ActivityStatus.REJECTED,
                LocalDateTime.of(2026, Month.DECEMBER, 3, 9, 0));
        createActivity(organizer, category, "Hidden canceled", ActivityStatus.CANCELED,
                LocalDateTime.of(2026, Month.DECEMBER, 4, 9, 0));
        createActivity(organizer, category, "Hidden completed", ActivityStatus.COMPLETED,
                LocalDateTime.of(2026, Month.DECEMBER, 6, 9, 0));
        createActivity(organizer, otherCategory, "Badminton other category", ActivityStatus.PUBLISHED,
                LocalDateTime.of(2026, Month.DECEMBER, 7, 9, 0));

        category.setStatus("DISABLED");
        categoryMapper.updateById(category);

        mockMvc.perform(get("/api/v1/activities")
                        .param("keyword", "  Badminton  ")
                        .param("categoryId", category.getId().toString())
                        .param("from", "2026-12-01T00:00:00Z")
                        .param("to", "2026-12-11T00:00:00Z")
                        .param("page", "1")
                        .param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records.length()").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(second.getId()))
                .andExpect(jsonPath("$.data.records[0].categoryName").value(category.getName()))
                .andExpect(jsonPath("$.data.records[0].reviewReason").doesNotExist())
                .andExpect(jsonPath("$.data.records[0].description").doesNotExist());

        mockMvc.perform(get("/api/v1/activities")
                        .param("keyword", "Badminton")
                        .param("categoryId", category.getId().toString())
                        .param("page", "2")
                        .param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records.length()").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(first.getId()));
    }

    @Test
    void publicActivityListReturnsEmptyPageAndRejectsInvalidQuery() throws Exception {
        mockMvc.perform(get("/api/v1/activities")
                        .param("keyword", "no matching activity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.records.length()").value(0));

        mockMvc.perform(get("/api/v1/activities").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_QUERY"));

        mockMvc.perform(get("/api/v1/activities").param("pageSize", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_QUERY"));

        mockMvc.perform(get("/api/v1/activities")
                        .param("from", "2026-12-11T00:00:00Z")
                        .param("to", "2026-12-01T00:00:00Z"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_QUERY"));

        mockMvc.perform(get("/api/v1/activities").param("categoryId", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_QUERY"));
    }

    private User createOrganizer() {
        User user = new User();
        user.setUsername("u06_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("not-used-by-this-test");
        user.setNickname("U06 organizer");
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        return user;
    }

    private ActivityCategory createCategory(String prefix) {
        ActivityCategory category = new ActivityCategory();
        category.setName(prefix + " " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);
        return category;
    }

    private Activity createActivity(User organizer, ActivityCategory category, String title,
                                    ActivityStatus status, LocalDateTime startAt) {
        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle(title + " " + UUID.randomUUID().toString().substring(0, 6));
        activity.setDescription("U06 integration test activity");
        activity.setStartAt(startAt);
        activity.setEndAt(startAt.plusHours(2));
        activity.setSignupDeadline(startAt.minusDays(1));
        activity.setVenueName("Test venue");
        activity.setAddress("Test address");
        activity.setMaxParticipants(20);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        activityMapper.insert(activity);
        return activity;
    }
}