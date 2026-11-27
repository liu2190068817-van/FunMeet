package com.example.activityplatform.registration.controller.user;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.common.constant.InternalHeaders;
import com.example.activityplatform.registration.pojo.entity.ActivityRegistration;
import com.example.activityplatform.registration.pojo.entity.ActivityWaitlist;
import com.example.activityplatform.registration.service.RegistrationCommandService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端报名与候补写操作控制器（U15 / U16 / V2.0 候补）。
 *
 * @folder 用户端/报名管理
 */
@RestController
@RequiredArgsConstructor
public class RegistrationCommandController {

    private final RegistrationCommandService commandService;

    /**
     * U15 报名活动。
     */
    @PostMapping("/api/v1/activities/{id}/registrations")
    public Result<ActivityRegistration> register(@PathVariable("id") Long activityId,
                                                 @RequestHeader(InternalHeaders.USER_ID) Long userId) {
        return Result.success(commandService.register(activityId, userId));
    }

    /**
     * U16 取消自己的报名。
     */
    @DeleteMapping("/api/v1/activities/{id}/registrations/me")
    public Result<Void> cancel(@PathVariable("id") Long activityId,
                               @RequestHeader(InternalHeaders.USER_ID) Long userId) {
        commandService.cancelRegistration(activityId, userId);
        return Result.success();
    }

    /**
     * 加入活动候补队列。
     */
    @PostMapping("/api/v1/activities/{id}/waitlist")
    public Result<ActivityWaitlist> joinWaitlist(@PathVariable("id") Long activityId,
                                                 @RequestHeader(InternalHeaders.USER_ID) Long userId) {
        return Result.success(commandService.joinWaitlist(activityId, userId));
    }

    /**
     * 取消自己的候补记录。
     */
    @DeleteMapping("/api/v1/activities/{id}/waitlist/me")
    public Result<Void> cancelWaitlist(@PathVariable("id") Long activityId,
                                       @RequestHeader(InternalHeaders.USER_ID) Long userId) {
        commandService.cancelWaitlist(activityId, userId);
        return Result.success();
    }
}
