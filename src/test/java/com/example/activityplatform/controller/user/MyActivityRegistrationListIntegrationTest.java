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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class MyActivityRegistrationListIntegrationTest {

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
    void userCanSeeAllOwnRegistrationAndActivityStatuses() throws Exception {
        User participant = createUser("U17 Participant");
        User otherUser = createUser("U17 Other User");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);

        Activity activeActivity = createActivity(ActivityStatus.PUBLISHED, "U17 Active Activity", null);
        Activity canceledRegistrationActivity = createActivity(
                ActivityStatus.PUBLISHED, "U17 Canceled Registration Activity", null);
        Activity canceledActivity = createActivity(
                ActivityStatus.CANCELED, "U17 Canceled Activity", now.minusMinutes(30));
        Activity otherUsersActivity = createActivity(ActivityStatus.PUBLISHED, "U17 Other User Activity", null);

        createRegistration(activeActivity, participant, "ACTIVE", now.minusHours(1), null);
        createRegistration(canceledRegistrationActivity, participant, "CANCELED",
                now.minusHours(3), now.minusHours(2));
        createRegistration(canceledActivity, participant, "ACTIVE", now.minusHours(2), null);
        createRegistration(otherUsersActivity, otherUser, "ACTIVE", now.minusMinutes(10), null);

        MvcResult result = mockMvc.perform(get("/api/v1/users/me/registrations")
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].activityTitle").value("U17 Active Activity"))
                .andExpect(jsonPath("$.data[0].registrationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data[0].activityStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.data[1].activityTitle").value("U17 Canceled Activity"))
                .andExpect(jsonPath("$.data[1].registrationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data[1].activityStatus").value("CANCELED"))
                .andExpect(jsonPath("$.data[1].activityCanceledAt").isNotEmpty())
                .andExpect(jsonPath("$.data[2].activityTitle").value("U17 Canceled Registration Activity"))
                .andExpect(jsonPath("$.data[2].registrationStatus").value("CANCELED"))
                .andExpect(jsonPath("$.data[2].registrationCanceledAt").isNotEmpty())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        assertFalse(responseBody.contains("U17 Other User Activity"));
        assertFalse(responseBody.contains(participant.getUsername()));
        assertFalse(responseBody.contains("passwordHash"));
        assertTrue(responseBody.contains("U17 Canceled Activity"));
    }

    @Test
    void userWithoutRegistrationHistoryReceivesEmptyList() throws Exception {
        User user = createUser("U17 Empty User");

        mockMvc.perform(get("/api/v1/users/me/registrations")
                        .header("Authorization", "Bearer " + createToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void registrationHistoryRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/me/registrations"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    private User createUser(String nickname) {
        User user = new User();
        user.setUsername("u17_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("unused-test-hash");
        user.setNickname(nickname);
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        return user;
    }

    private String createToken(User user) {
        return JwtUtil.createJWT(jwtSecret, 3_600_000L,
                Map.of("sub", user.getId().toString(), "role", user.getRoleCode()));
    }

    private Activity createActivity(ActivityStatus status, String title, LocalDateTime canceledAt) {
        ActivityCategory category = new ActivityCategory();
        category.setName("U17 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = new Activity();
        activity.setOrganizerId(createUser("U17 Organizer").getId());
        activity.setCategoryId(category.getId());
        activity.setTitle(title);
        activity.setDescription("U17 integration test activity description");
        activity.setSignupDeadline(now.plusDays(1));
        activity.setStartAt(now.plusDays(2));
        activity.setEndAt(now.plusDays(2).plusHours(2));
        activity.setVenueName("U17 test venue");
        activity.setAddress("U17 test address");
        activity.setMaxParticipants(10);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        activity.setCanceledAt(canceledAt);
        activityMapper.insert(activity);
        return activity;
    }

    private ActivityRegistration createRegistration(Activity activity, User participant, String status,
                                                    LocalDateTime registeredAt, LocalDateTime canceledAt) {
        ActivityRegistration registration = new ActivityRegistration();
        registration.setActivityId(activity.getId());
        registration.setUserId(participant.getId());
        registration.setStatus(status);
        registration.setRegisteredAt(registeredAt);
        registration.setCanceledAt(canceledAt);
        registrationMapper.insert(registration);
        return registration;
    }
}