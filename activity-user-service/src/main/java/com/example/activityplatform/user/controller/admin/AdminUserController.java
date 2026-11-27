package com.example.activityplatform.user.controller.admin;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.user.pojo.dto.UpdateUserStatusDTO;
import com.example.activityplatform.user.pojo.vo.UserProfileVO;
import com.example.activityplatform.user.service.UserAccountService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端用户管理控制器（A08 / A09）。
 *
 * @folder 管理端/用户管理
 */
@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserAccountService userAccountService;

    /**
     * A08 查询全部用户列表。
     */
    @GetMapping
    public Result<List<UserProfileVO>> listAllUsers() {
        return Result.success(userAccountService.listAllUsers());
    }

    /**
     * A09 停用或恢复指定用户账号。
     */
    @PatchMapping("/{id}/status")
    public Result<UserProfileVO> updateUserStatus(@PathVariable("id") Long id,
                                                  @RequestBody UpdateUserStatusDTO request) {
        return Result.success(userAccountService.updateUserStatus(id, request));
    }
}
