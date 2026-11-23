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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityCreateIntegrationTest {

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
    void authenticatedUserCreatesPendingActivityWithServerControlledFields() throws Exception {
        User organizer = createUser();
        User otherUser = createUser();
        ActivityCategory category = createCategory("ACTIVE");
        OffsetDateTime signupDeadline = OffsetDateTime.now(ZoneOffset.ofHours(8)).plusDays(3).withNano(0);
        OffsetDateTime startAt = signupDeadline.plusDays(1);
        OffsetDateTime endAt = startAt.plusHours(2);
        String title = "U08 create " + UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(post("/api/v1/activities")
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(title, category.getId(), signupDeadline, startAt, endAt, 20)
                                .replace("}", ",\"organizerId\":" + otherUser.getId()
                                        + ",\"status\":\"PUBLISHED\",\"currentParticipants\":19"
                                        + ",\"reviewedBy\":" + otherUser.getId() + "}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.title").value(title))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        Activity savedActivity = activityMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<Activity>lambdaQuery()
                        .eq(Activity::getTitle, title));
        assertEquals(organizer.getId(), savedActivity.getOrganizerId());
        assertEquals(category.getId(), savedActivity.getCategoryId());
        assertEquals(ActivityStatus.PENDING_REVIEW, savedActivity.getStatus());
        assertEquals(0, savedActivity.getCurrentParticipants());
        assertEquals(LocalDateTime.ofInstant(signupDeadline.toInstant(), ZoneOffset.UTC), savedActivity.getSignupDeadline());
        assertEquals(LocalDateTime.ofInstant(startAt.toInstant(), ZoneOffset.UTC), savedActivity.getStartAt());
        assertEquals(LocalDateTime.ofInstant(endAt.toInstant(), ZoneOffset.UTC), savedActivity.getEndAt());
        assertEquals(null, savedActivity.getReviewedBy());

        mockMvc.perform(get("/api/v1/activities").param("keyword", title))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void createActivityRequiresAuthentication() throws Exception {
        ActivityCategory category = createCategory("ACTIVE");
        OffsetDateTime signupDeadline = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);

        mockMvc.perform(post("/api/v1/activities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("U08 anonymous", category.getId(), signupDeadline,
                                signupDeadline.plusDays(1), signupDeadline.plusDays(1).plusHours(2), 10)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void createActivityRejectsMissingOrDisabledCategory() throws Exception {
        User organizer = createUser();
        String token = createToken(organizer);
        ActivityCategory disabledCategory = createCategory("DISABLED");
        OffsetDateTime signupDeadline = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
        OffsetDateTime startAt = signupDeadline.plusDays(1);
        OffsetDateTime endAt = startAt.plusHours(2);

        mockMvc.perform(post("/api/v1/activities")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("U08 disabled", disabledCategory.getId(), signupDeadline, startAt, endAt, 10)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_REQUEST"));

        mockMvc.perform(post("/api/v1/activities")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("U08 missing", Long.MAX_VALUE, signupDeadline, startAt, endAt, 10)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_REQUEST"));
    }

    @Test
    void createActivityRejectsInvalidRequiredFieldsTimeOrderAndCapacity() throws Exception {
        User organizer = createUser();
        ActivityCategory category = createCategory("ACTIVE");
        String token = createToken(organizer);
        OffsetDateTime signupDeadline = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
        OffsetDateTime startAt = signupDeadline.plusDays(1);
        OffsetDateTime endAt = startAt.plusHours(2);

        mockMvc.perform(post("/api/v1/activities")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_REQUEST"));

        mockMvc.perform(post("/api/v1/activities")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("U08 bad time", category.getId(), startAt, signupDeadline, endAt, 10)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_REQUEST"));

        mockMvc.perform(post("/api/v1/activities")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody("U08 bad capacity", category.getId(), signupDeadline, startAt, endAt, 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_REQUEST"));

        String tooLongTitle = "x".repeat(101);
        mockMvc.perform(post("/api/v1/activities")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(tooLongTitle, category.getId(), signupDeadline, startAt, endAt, 10)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_REQUEST"));
    }

    @Test
    void createActivityRejectsMalformedRequestBody() throws Exception {
        User organizer = createUser();

        mockMvc.perform(post("/api/v1/activities")
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{malformed-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_REQUEST"));
    }

    private User createUser() {
        User user = new User();
        user.setUsername("u08_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("unused-test-hash");
        user.setNickname("U08 organizer");
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        return user;
    }

    private String createToken(User user) {
        return JwtUtil.createJWT(jwtSecret, 3_600_000L,
                Map.of("sub", user.getId().toString(), "role", user.getRoleCode()));
    }

    private ActivityCategory createCategory(String categoryStatus) {
        ActivityCategory category = new ActivityCategory();
        category.setName("U08 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus(categoryStatus);
        categoryMapper.insert(category);
        return category;
    }

    private String requestBody(String title, Long categoryId, OffsetDateTime signupDeadline,
                               OffsetDateTime startAt, OffsetDateTime endAt, int maxParticipants) {
        return "{\"title\":\"" + title + "\","
                + "\"description\":\"U08 integration test activity description\","
                + "\"categoryId\":" + categoryId + ","
                + "\"startAt\":\"" + startAt + "\","
                + "\"endAt\":\"" + endAt + "\","
                + "\"signupDeadline\":\"" + signupDeadline + "\","
                + "\"venueName\":\"U08 test venue\","
                + "\"address\":\"U08 test address\","
                + "\"maxParticipants\":" + maxParticipants + "}";
    }
}