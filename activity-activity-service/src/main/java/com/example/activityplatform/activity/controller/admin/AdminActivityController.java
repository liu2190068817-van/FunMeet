package com.example.activityplatform.activity.controller.admin;

import com.example.activityplatform.activity.pojo.dto.CategoryOrReviewDTO;
import com.example.activityplatform.activity.pojo.entity.Activity;
import com.example.activityplatform.activity.service.ActivityBusinessService;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.common.constant.InternalHeaders;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端活动审核与管理控制器（A01-A04）。
 *
 * @folder 管理端/活动管理
 */
@RestController
@RequestMapping("/api/v1/admin/activities")
@RequiredArgsConstructor
public class AdminActivityController {

    private final ActivityBusinessService activityService;

    /**
     * A01 查询后台活动列表。
     */
    @GetMapping
    public Result<List<Activity>> listAll(@RequestParam(value = "status", required = false) String status) {
        return Result.success(activityService.listAdminActivities(status));
    }

    /**
     * A02 审核通过活动。
     */
    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable("id") Long id,
                                @RequestHeader(InternalHeaders.USER_ID) Long adminId) {
        activityService.approveActivity(id, adminId);
        return Result.success();
    }

    /**
     * A03 审核拒绝活动。
     */
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable("id") Long id,
                               @RequestHeader(InternalHeaders.USER_ID) Long adminId,
                               @RequestBody CategoryOrReviewDTO request) {
        activityService.rejectActivity(id, adminId, request == null ? null : request.getReason());
        return Result.success();
    }

    /**
     * A04 管理员取消已发布活动。
     */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable("id") Long id) {
        activityService.cancelByAdmin(id);
        return Result.success();
    }
}
