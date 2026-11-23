package com.example.activityplatform.service;

import com.example.activityplatform.pojo.dto.CreateActivityCategoryDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityCategoryDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityCategoryStatusDTO;
import com.example.activityplatform.pojo.vo.ActivityCategoryVO;
import com.example.activityplatform.pojo.vo.AdminActivityCategoryVO;

import java.util.List;

public interface ActivityCategoryService {
    /**
     * 查询启用的活动分类，供用户端展示和选择。
     *
     * @return 启用的活动分类列表
     */
    List<ActivityCategoryVO> listEnabledCategories();

    /**
     * 创建活动分类；未指定排序值时追加到现有分类末尾，状态默认为启用。
     *
     * @param request 分类创建请求
     * @return 已创建的分类信息
     */
    AdminActivityCategoryVO createCategory(CreateActivityCategoryDTO request);

    /**
     * 按请求中非空字段修改分类名称、说明或排序值，不修改分类状态。
     *
     * @param id 分类 ID
     * @param request 分类修改请求
     * @return 修改后的分类信息
     */
    AdminActivityCategoryVO updateCategory(Long id, UpdateActivityCategoryDTO request);

    /**
     * 启用或停用活动分类，状态只能设置为 ACTIVE 或 DISABLED。
     *
     * @param id 分类 ID
     * @param request 分类状态修改请求
     * @return 修改后的分类信息
     */
    AdminActivityCategoryVO updateCategoryStatus(Long id, UpdateActivityCategoryStatusDTO request);

    /**
     * 查询全部活动分类，供管理端维护分类信息。
     *
     * @return 包含启用和停用状态的活动分类列表
     */
    List<AdminActivityCategoryVO> listAllCategories();
}