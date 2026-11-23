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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityRegistrationCreateIntegrationTest {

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
    void userCanRegisterForPublishedActivityAndCapacityIsIncremented() throws Exception {
        User organizer = createUser("organizer");
        User participant = createUser("participant");
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.activityId").value(activity.getId()))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.currentParticipants").value(1))
                .andExpect(jsonPath("$.data.registrationId").isNumber());

        ActivityRegistration registration = registrationMapper.selectByActivityIdAndUserIdForUpdate(
                activity.getId(), participant.getId());
        assertNotNull(registration);
        assertEquals("ACTIVE", registration.getStatus());
        assertNotNull(registration.getRegisteredAt());
        assertEquals(1, activityMapper.selectById(activity.getId()).getCurrentParticipants());
        mockMvc.perform(get("/api/v1/organizer/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].nickname").value("U15 participant"));
    }
    @Test
    void canceledRegistrationCanRejoinAndReusesHistoryRecord() throws Exception {
        User organizer = createUser("organizer");
        User participant = createUser("participant");
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);
        ActivityRegistration oldRegistration = createRegistration(activity, participant, "CANCELED");
        oldRegistration.setCanceledAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        registrationMapper.updateById(oldRegistration);

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.registrationId").value(oldRegistration.getId()))
                .andExpect(jsonPath("$.data.currentParticipants").value(1));

        ActivityRegistration rejoined = registrationMapper.selectById(oldRegistration.getId());
        assertEquals("ACTIVE", rejoined.getStatus());
        assertNull(rejoined.getCanceledAt());
        assertNotNull(rejoined.getRegisteredAt());
        assertEquals(1, activityMapper.selectById(activity.getId()).getCurrentParticipants());
    }

    @Test
    void duplicateActiveRegistrationIsRejectedWithoutChangingCount() throws Exception {
        User organizer = createUser("organizer");
        User participant = createUser("participant");
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);
        createRegistration(activity, participant, "ACTIVE");
        activity.setCurrentParticipants(1);
        activityMapper.updateById(activity);

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ALREADY_REGISTERED"));

        assertEquals(1, activityMapper.selectById(activity.getId()).getCurrentParticipants());
    }

    @Test
    void organizerCannotRegisterForOwnActivity() throws Exception {
        User organizer = createUser("organizer");
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("CANNOT_REGISTER_OWN_ACTIVITY"));

        assertEquals(0, activityMapper.selectById(activity.getId()).getCurrentParticipants());
        assertEquals(0, registrationMapper.countActiveByActivityId(activity.getId()));
    }

    @Test
    void fullActivityRejectsRegistrationWithoutChangingCount() throws Exception {
        User organizer = createUser("organizer");
        User participant = createUser("participant");
        User existingParticipant = createUser("existing");
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED);
        activity.setMaxParticipants(1);
        activity.setCurrentParticipants(1);
        activityMapper.updateById(activity);
        createRegistration(activity, existingParticipant, "ACTIVE");

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_FULL"));

        assertEquals(1, activityMapper.selectById(activity.getId()).getCurrentParticipants());
        assertEquals(1, registrationMapper.countActiveByActivityId(activity.getId()));
    }

    @Test
    void onlyPublishedActivitiesAcceptRegistration() throws Exception {
        User organizer = createUser("organizer");
        User participant = createUser("participant");
        Activity activity = createActivity(organizer, ActivityStatus.PENDING_REVIEW);

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_PUBLISHED"));

        assertEquals(0, activityMapper.selectById(activity.getId()).getCurrentParticipants());
    }

    @Test
    void registrationAfterSignupDeadlineIsRejected() throws Exception {
        User organizer = createUser("organizer");
        User participant = createUser("participant");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                now.minusHours(2), now.plusHours(1), now.plusHours(2));

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("REGISTRATION_DEADLINE_PASSED"));

        assertEquals(0, activityMapper.selectById(activity.getId()).getCurrentParticipants());
    }

    @Test
    void registrationAfterActivityStartedIsRejected() throws Exception {
        User organizer = createUser("organizer");
        User participant = createUser("participant");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED,
                now.minusHours(1), now.minusMinutes(30), now.plusHours(1));

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", activity.getId())
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_ALREADY_STARTED"));
    }

    @Test
    void registrationRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/activities/{id}/registrations", 1L))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void missingActivityReturnsNotFound() throws Exception {
        User participant = createUser("participant");

        mockMvc.perform(post("/api/v1/activities/{id}/registrations", Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + createToken(participant)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    private User createUser(String suffix) {
        User user = new User();
        user.setUsername("u15_" + suffix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        user.setPasswordHash("unused-test-hash");
        user.setNickname("U15 " + suffix);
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
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        return createActivity(organizer, status, now.plusHours(1), now.plusDays(1), now.plusDays(1).plusHours(2));
    }

    private Activity createActivity(User organizer, ActivityStatus status,
                                    LocalDateTime signupDeadline, LocalDateTime startAt, LocalDateTime endAt) {
        ActivityCategory category = new ActivityCategory();
        category.setName("U15 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus("ACTIVE");
        categoryMapper.insert(category);

        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U15 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U15 integration test activity description");
        activity.setSignupDeadline(signupDeadline);
        activity.setStartAt(startAt);
        activity.setEndAt(endAt);
        activity.setVenueName("U15 test venue");
        activity.setAddress("U15 test address");
        activity.setMaxParticipants(10);
        activity.setCurrentParticipants(0);
        activity.setStatus(status);
        activityMapper.insert(activity);
        return activity;
    }

    private ActivityRegistration createRegistration(Activity activity, User participant, String status) {
        ActivityRegistration registration = new ActivityRegistration();
        registration.setActivityId(activity.getId());
        registration.setUserId(participant.getId());
        registration.setStatus(status);
        registration.setRegisteredAt(LocalDateTime.now(ZoneOffset.UTC).minusHours(1));
        registrationMapper.insert(registration);
        return registration;
    }
}