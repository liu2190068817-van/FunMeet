package com.example.activityplatform.activity.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.activityplatform.activity.mapper.ActivityCategoryMapper;
import com.example.activityplatform.activity.pojo.dto.CategoryOrReviewDTO;
import com.example.activityplatform.activity.pojo.entity.ActivityCategory;
import com.example.activityplatform.common.Result;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * 管理端分类管理控制器（A05 / A06 / A07 / A10）。
 *
 * @folder 管理端/分类管理
 */
@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
public class AdminActivityCategoryController {

    private final ActivityCategoryMapper categoryMapper;

    /**
     * A10 查询全部分类（含停用）。
     */
    @GetMapping
    public Result<List<ActivityCategory>> listAllCategories() {
        return Result.success(categoryMapper.selectList(
                new LambdaQueryWrapper<ActivityCategory>().orderByAsc(ActivityCategory::getId)));
    }

    /**
     * A05 新增活动分类。
     */
    @PostMapping
    public Result<ActivityCategory> createCategory(@RequestBody CategoryOrReviewDTO request) {
        if (request == null || request.getName() == null || request.getName().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_CATEGORY_REQUEST");
        }
        ActivityCategory category = new ActivityCategory();
        category.setName(request.getName().trim());
        category.setEnabled(true);
        categoryMapper.insert(category);
        return Result.success(category);
    }

    /**
     * A06 修改分类名称。
     */
    @PatchMapping("/{id}")
    public Result<ActivityCategory> updateCategory(@PathVariable("id") Long id,
                                                   @RequestBody CategoryOrReviewDTO request) {
        ActivityCategory existing = categoryMapper.selectById(id);
        if (existing == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND");
        }
        if (request == null || request.getName() == null || request.getName().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_CATEGORY_REQUEST");
        }
        existing.setName(request.getName().trim());
        categoryMapper.updateById(existing);
        return Result.success(existing);
    }

    /**
     * A07 启用或停用分类。
     */
    @PatchMapping("/{id}/status")
    public Result<ActivityCategory> updateStatus(@PathVariable("id") Long id,
                                                 @RequestBody CategoryOrReviewDTO request) {
        ActivityCategory existing = categoryMapper.selectById(id);
        if (existing == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND");
        }
        if (request == null || request.getEnabled() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_CATEGORY_REQUEST");
        }
        existing.setEnabled(request.getEnabled());
        categoryMapper.updateById(existing);
        return Result.success(existing);
    }
}
