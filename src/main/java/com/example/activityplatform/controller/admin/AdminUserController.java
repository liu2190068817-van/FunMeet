package com.example.activityplatform.controller.admin;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.enumeration.UserStatus;
import com.example.activityplatform.pojo.dto.UpdateUserStatusDTO;
import com.example.activityplatform.pojo.vo.AdminUserListVO;
import com.example.activityplatform.pojo.vo.AdminUserStatusVO;
import com.example.activityplatform.service.AdminUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    /**
     * 查询平台用户及其账号状态；响应中不包含密码或密码哈希。
     *
     * @return 用户列表
     * @folder 管理端
     */
    @GetMapping
    public Result<List<AdminUserListVO>> listUsers() {
        return Result.success(adminUserService.listAdminUsers());
    }

    /**
     * 停用或恢复指定用户账号；不会删除账号及其活动、报名等历史数据。
     *
     * @param id 用户 ID
     * @param request 目标状态，只能为 ACTIVE 或 BANNED
     * @return 用户 ID 和更新后的状态
     * @folder 管理端
     */
    @PatchMapping("/{id}/status")
    public Result<AdminUserStatusVO> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusDTO request) {
        UserStatus status = request == null ? null : request.getStatus();
        return Result.success(adminUserService.updateUserStatus(id, status));
    }
}
