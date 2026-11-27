package com.example.activityplatform.activity.controller.user;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.activityplatform.activity.mapper.ActivityCategoryMapper;
import com.example.activityplatform.activity.pojo.entity.ActivityCategory;
import com.example.activityplatform.common.Result;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端启用分类查询控制器（U05）。
 *
 * @folder 用户端/活动分类
 */
@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class ActivityCategoryController {

    private final ActivityCategoryMapper categoryMapper;

    /**
     * U05 查询所有已启用的活动分类。
     */
    @GetMapping
    public Result<List<ActivityCategory>> listEnabledCategories() {
        List<ActivityCategory> list = categoryMapper.selectList(
                new LambdaQueryWrapper<ActivityCategory>()
                        .eq(ActivityCategory::getEnabled, true)
                        .orderByAsc(ActivityCategory::getId));
        return Result.success(list);
    }
}
