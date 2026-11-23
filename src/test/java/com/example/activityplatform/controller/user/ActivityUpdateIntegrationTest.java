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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ActivityUpdateIntegrationTest {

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
    void organizerCanPartiallyUpdateRejectedActivityWithoutChangingServerManagedFields() throws Exception {
        User organizer = createUser();
        User anotherUser = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.REJECTED, 0, 10);

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  新活动标题  \",\"organizerId\":" + anotherUser.getId()
                                + ",\"status\":\"PUBLISHED\",\"currentParticipants\":9}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.title").value("新活动标题"))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.currentParticipants").doesNotExist())
                .andExpect(jsonPath("$.data.organizerId").doesNotExist());

        Activity updated = activityMapper.selectById(activity.getId());
        assertEquals(organizer.getId(), updated.getOrganizerId());
        assertEquals(ActivityStatus.REJECTED, updated.getStatus());
        assertEquals(0, updated.getCurrentParticipants());
        assertEquals(activity.getDescription(), updated.getDescription());
        assertEquals(activity.getStartAt(), updated.getStartAt());
        assertEquals(activity.getVenueName(), updated.getVenueName());
    }

    @Test
    void anotherUserCannotUpdateTheActivity() throws Exception {
        User organizer = createUser();
        User caller = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED, 0, 10);

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(caller))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"forbidden change\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.msg").value("FORBIDDEN"));

        assertEquals(activity.getTitle(), activityMapper.selectById(activity.getId()).getTitle());
    }

    @Test
    void updateRequiresAuthenticationAndAnEditableField() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED, 0, 10);

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"no token\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_UPDATE"));
    }

    @Test
    void activityTimeAndVenueCannotChangeAfterActiveRegistration() throws Exception {
        User organizer = createUser();
        User participant = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED, 1, 10);
        createActiveRegistration(activity, participant);
        String laterStart = OffsetDateTime.of(activity.getStartAt().plusHours(1), ZoneOffset.UTC).toString();

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"venueName\":\"changed venue\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_HAS_ACTIVE_REGISTRATIONS"));

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startAt\":\"" + laterStart + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_HAS_ACTIVE_REGISTRATIONS"));
    }

    @Test
    void maxParticipantsCannotBeLowerThanActiveRegistrations() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED, 2, 10);
        createActiveRegistration(activity, createUser());
        createActiveRegistration(activity, createUser());

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxParticipants\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_CAPACITY_BELOW_REGISTRATIONS"));
    }

    @Test
    void maxParticipantsMayEqualActiveRegistrationCount() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED, 2, 10);
        createActiveRegistration(activity, createUser());
        createActiveRegistration(activity, createUser());

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxParticipants\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maxParticipants").value(2));
    }

    @Test
    void rejectsInvalidTimeSequenceInactiveCategoryAndUnknownActivity() throws Exception {
        User organizer = createUser();
        Activity activity = createActivity(organizer, ActivityStatus.PUBLISHED, 0, 10);
        ActivityCategory disabledCategory = createCategory("DISABLED");

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endAt\":\"" + activity.getStartAt().toString() + "Z\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_UPDATE"));

        mockMvc.perform(patch("/api/v1/activities/{id}", activity.getId())
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":" + disabledCategory.getId() + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_UPDATE"));

        mockMvc.perform(patch("/api/v1/activities/{id}", Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + createToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"missing\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    private User createUser() {
        User user = new User();
        user.setUsername("u09_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("unused-test-hash");
        user.setNickname("U09 user");
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        return user;
    }

    private String createToken(User user) {
        return JwtUtil.createJWT(jwtSecret, 3_600_000L,
                Map.of("sub", user.getId().toString(), "role", user.getRoleCode()));
    }

    private ActivityCategory createCategory(String status) {
        ActivityCategory category = new ActivityCategory();
        category.setName("U09 category " + UUID.randomUUID().toString().substring(0, 8));
        category.setSortOrder(10);
        category.setStatus(status);
        categoryMapper.insert(category);
        return category;
    }

    private Activity createActivity(User organizer, ActivityStatus status, int currentParticipants, int maxParticipants) {
        ActivityCategory category = createCategory("ACTIVE");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Activity activity = new Activity();
        activity.setOrganizerId(organizer.getId());
        activity.setCategoryId(category.getId());
        activity.setTitle("U09 activity " + UUID.randomUUID().toString().substring(0, 8));
        activity.setDescription("U09 integration test activity description");
        activity.setSignupDeadline(now.plusDays(3));
        activity.setStartAt(now.plusDays(4));
        activity.setEndAt(now.plusDays(4).plusHours(2));
        activity.setVenueName("U09 test venue");
        activity.setAddress("U09 test address");
        activity.setMaxParticipants(maxParticipants);
        activity.setCurrentParticipants(currentParticipants);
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
