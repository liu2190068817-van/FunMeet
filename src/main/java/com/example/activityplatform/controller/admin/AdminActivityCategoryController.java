package com.example.activityplatform.controller.admin;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.pojo.dto.CreateActivityCategoryDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityCategoryDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityCategoryStatusDTO;
import com.example.activityplatform.pojo.vo.AdminActivityCategoryVO;
import com.example.activityplatform.service.ActivityCategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
public class AdminActivityCategoryController {

    private final ActivityCategoryService categoryService;

    /**
     * 查询全部活动分类，供管理员查看启用和停用的分类。
     *
     * @return 活动分类列表，包含分类状态
     * @folder 管理端
     */
    @GetMapping
    public Result<List<AdminActivityCategoryVO>> listAllCategories() {
        return Result.success(categoryService.listAllCategories());
    }

    /**
     * 新增活动分类；创建后默认启用，供用户端选择。
     *
     * @param request 分类名称、说明和可选排序值
     * @return 创建成功的分类信息
     * @folder 管理端
     */
    @PostMapping
    public Result<AdminActivityCategoryVO> createCategory(@Valid @RequestBody CreateActivityCategoryDTO request) {
        return Result.success(categoryService.createCategory(request));
    }

    /**
     * 修改活动分类资料；只更新请求中提供的字段，不改变分类启用状态。
     *
     * @param id 分类 ID
     * @param request 分类名称、说明和排序值（均可选，但至少提供一项）
     * @return 修改后的分类信息
     * @folder 管理端
     */
    @PatchMapping("/{id}")
    public Result<AdminActivityCategoryVO> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody UpdateActivityCategoryDTO request) {
        return Result.success(categoryService.updateCategory(id, request));
    }

    /**
     * 启用或停用指定活动分类；状态只能设置为 ACTIVE 或 DISABLED。
     *
     * @param id 分类 ID
     * @param request 目标分类状态
     * @return 更新后的分类信息
     * @folder 管理端
     */
    @PatchMapping("/{id}/status")
    public Result<AdminActivityCategoryVO> updateCategoryStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateActivityCategoryStatusDTO request) {
        return Result.success(categoryService.updateCategoryStatus(id, request));
    }
}
