package com.example.activityplatform.activity.controller.user;

import com.example.activityplatform.activity.pojo.dto.ActivityCommandDTO;
import com.example.activityplatform.activity.pojo.entity.Activity;
import com.example.activityplatform.activity.service.ActivityBusinessService;
import com.example.activityplatform.common.PageResult;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.common.constant.InternalHeaders;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端活动控制器（U06-U13）。
 *
 * @folder 用户端/活动管理
 */
@RestController
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityBusinessService activityService;

    /**
     * U06 查询公开活动列表。
     */
    @GetMapping("/api/v1/activities")
    public Result<PageResult<Activity>> listPublic(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "categoryId", required = false) Long categoryId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize) {
        return Result.success(activityService.listPublicActivities(keyword, categoryId, page, pageSize));
    }

    /**
     * U07 查询公开活动详情。
     */
    @GetMapping("/api/v1/activities/{id}")
    public Result<Activity> getDetail(@PathVariable("id") Long id) {
        return Result.success(activityService.getPublicDetail(id));
    }

    /**
     * U08 创建活动并提交审核。
     */
    @PostMapping("/api/v1/activities")
    public Result<Activity> create(@RequestHeader(InternalHeaders.USER_ID) Long organizerId,
                                   @RequestBody ActivityCommandDTO request) {
        return Result.success(activityService.createActivity(organizerId, request));
    }

    /**
     * U09 修改我发起的活动。
     */
    @PatchMapping("/api/v1/activities/{id}")
    public Result<Activity> update(@PathVariable("id") Long id,
                                   @RequestHeader(InternalHeaders.USER_ID) Long organizerId,
                                   @RequestBody ActivityCommandDTO request) {
        return Result.success(activityService.updateActivity(id, organizerId, request));
    }

    /**
     * U10 重新提交审核。
     */
    @PostMapping("/api/v1/activities/{id}/resubmit")
    public Result<Activity> resubmit(@PathVariable("id") Long id,
                                     @RequestHeader(InternalHeaders.USER_ID) Long organizerId) {
        return Result.success(activityService.resubmitActivity(id, organizerId));
    }

    /**
     * U11 取消我发起的活动。
     */
    @PostMapping("/api/v1/activities/{id}/cancel")
    public Result<Void> cancel(@PathVariable("id") Long id,
                               @RequestHeader(InternalHeaders.USER_ID) Long organizerId) {
        activityService.cancelByOrganizer(id, organizerId);
        return Result.success();
    }

    /**
     * U12 标记活动完成。
     */
    @PostMapping("/api/v1/activities/{id}/complete")
    public Result<Void> complete(@PathVariable("id") Long id,
                                 @RequestHeader(InternalHeaders.USER_ID) Long organizerId) {
        activityService.completeActivity(id, organizerId);
        return Result.success();
    }

    /**
     * U13 查看我发起的活动。
     */
    @GetMapping("/api/v1/users/me/organized-activities")
    public Result<List<Activity>> listMine(@RequestHeader(InternalHeaders.USER_ID) Long organizerId) {
        return Result.success(activityService.listOrganizedActivities(organizerId));
    }
}
