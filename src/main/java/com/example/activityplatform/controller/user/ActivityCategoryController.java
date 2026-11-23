package com.example.activityplatform.controller.user;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.service.ActivityCategoryService;
import com.example.activityplatform.pojo.vo.ActivityCategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class ActivityCategoryController {

    private final ActivityCategoryService categoryService;

    /**
     * 查询所有启用的活动分类，供用户浏览和创建活动时选择。
     *
     * @return 启用的活动分类列表
     * @folder 用户端
     */
    @GetMapping
    public Result<List<ActivityCategoryVO>> listEnabledCategories() {
        return Result.success(categoryService.listEnabledCategories());
    }
}