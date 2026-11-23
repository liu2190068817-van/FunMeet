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
class ActivityRegistrationListIntegrationTest {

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
    void organizerCanSeeOnlyActiveParticipantsWithSafeProfileFields() throws Exception {
        User organizer = createUser("USER", "U14 Organizer");
        User activeParticipantOne = createUser("USER", "U14 Participant One");
        User activeParticipantTwo = createUser("USER", "U14 Participant Two");
        User canceledParticipant = createUser("USER", "U14 Canceled Participant");
        Activity activity = createActivity(organizer, ActivityStatus.PENDING_REVIEW);
        createRegistration(activity, activeParticipantOne, "ACTIVE");
        createRegistration(activity, activeParticipantTwo, "ACTIVE");
        createRegistration(activity, canceledParticipant, "CANCELED");

        MvcResult result = mockMvc.perform(get("/api/v1/organizer/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        assertTrue(responseBody.contains("U14 Participant One"));
        assertTrue(responseBody.contains("U14 Participant Two"));
        assertFalse(responseBody.contains("U14 Canceled Participant"));
        assertFalse(responseBody.contains(activeParticipantOne.getUsername()));
        assertFalse(responseBody.contains("passwordHash"));
    }

    @Test
    void administratorCanSeeRosterForAnActivityTheyDoNotOrganize() throws Exception {
        User organizer = createUser("USER", "U14 Organizer");
        User administrator = createUser("ADMIN", "U14 Admin");
        User participant = createUser("USER", "U14 Participant");
        Activity activity = createActivity(organizer, ActivityStatus.CANCELED);
        createRegistration(activity, participant, "ACTIVE");

        mockMvc.perform(get("/api/v1/organizer/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(administrator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].nickname").value("U14 Participant"));
    }

    @Test
    void otherUserCannotSeeRosterEvenIfTheyAreRegistered() throws Exception {
        User organizer = createUser("USER", "U14 Organizer");
        User participant = createUser("USER", "U14 Participant");
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);
        createRegistration(activity, participant, "ACTIVE");

        mockMvc.perform(get("/api/v1/organizer/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.msg").value("FORBIDDEN"));
    }

    @Test
    void rosterEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/organizer/activities/{id}/registrations", 1L))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void missingActivityReturnsNotFound() throws Exception {
        User organizer = createUser("USER", "U14 Organizer");

        mockMvc.perform(get("/api/v1/organizer/activities/{id}/registrations", Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    @Test
    void activityWithoutActiveRegistrationsReturnsEmptyList() throws Exception {
        User organizer = createUser("USER", "U14 Organizer");
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);

        mockMvc.perform(get("/api/v1/organizer/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    private User createUser(String roleCode, String nickname) {
        User user = new User();
        user.setUsername("u14_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("unused-test-hash");
        user.setNickname(nickname);
        user.setRoleCode(roleCode);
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
        category.setName("U14 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U14 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U14 integration test activity description");
        activity.setSignupDeadline(now.plusDays(3));
        activity.setStartAt(now.plusDays(4));
        activity.setEndAt(now.plusDays(4).plusHours(2));
        activity.setVenueName("U14 test venue");
        activity.setAddress("U14 test address");
        activity.setMaxParticipants(10);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        activityMapper.insert(activity);
        return activity;
    }

    private void createRegistration(Activity activity, User participant, String status) {
        ActivityRegistration registration = new ActivityRegistration();
        registration.setActivityId(activity.getId());
        registration.setUserId(participant.getId());
        registration.setStatus(status);
        registrationMapper.insert(registration);
    }
}