package com.example.activityplatform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.activityplatform.cache.ActivityCacheService;
import com.example.activityplatform.exception.CategoryNameAlreadyExistsException;
import com.example.activityplatform.exception.CategoryNotFoundException;
import com.example.activityplatform.exception.InvalidCategoryRequestException;
import com.example.activityplatform.mapper.ActivityCategoryMapper;
import com.example.activityplatform.pojo.dto.CreateActivityCategoryDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityCategoryDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityCategoryStatusDTO;
import com.example.activityplatform.pojo.entity.ActivityCategory;
import com.example.activityplatform.pojo.vo.ActivityCategoryVO;
import com.example.activityplatform.pojo.vo.AdminActivityCategoryVO;
import com.example.activityplatform.service.ActivityCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ActivityCategoryServiceImpl implements ActivityCategoryService {

    private final ActivityCategoryMapper categoryMapper;
    private final ActivityCacheService activityCacheService;

    /**
     * 查询状态为 ACTIVE 的分类，并按排序值和 ID 升序返回。
     *
     * @return 启用的活动分类列表
     */
    @Override
    public List<ActivityCategoryVO> listEnabledCategories() {
        QueryWrapper<ActivityCategory> query = new QueryWrapper<>();
        query.eq("status", "ACTIVE")
                .orderByAsc("sort_order")
                .orderByAsc("id");

        return categoryMapper.selectList(query).stream()
                .map(category -> new ActivityCategoryVO(
                        category.getId(),
                        category.getName(),
                        category.getDescription(),
                        category.getSortOrder()))
                .toList();
    }

    /**
     * 新增分类并返回保存结果；重复名称由事前检查和数据库唯一约束共同防护。
     *
     * @param request 分类名称、说明和可选排序值
     * @return 已创建且默认启用的分类
     */
    @Override
    @Transactional
    public AdminActivityCategoryVO createCategory(CreateActivityCategoryDTO request) {
        String normalizedName = request.getName().trim();
        // 检查分类名称是否已存在
        Long duplicateCount = categoryMapper.selectCount(Wrappers.<ActivityCategory>lambdaQuery()
                .eq(ActivityCategory::getName, normalizedName));
        if (duplicateCount != null && duplicateCount > 0) {
            throw new CategoryNameAlreadyExistsException();
        }
        // 创建分类
        ActivityCategory category = new ActivityCategory();
        // 设置分类名称
        category.setName(normalizedName);
        // 设置分类说明
        category.setDescription(request.getDescription());
        // 设置分类排序值
        category.setSortOrder(request.getSortOrder() == null ? findNextSortOrder() : request.getSortOrder());
        // 设置分类状态为启用
        category.setStatus("ACTIVE");

        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException exception) {
            throw new CategoryNameAlreadyExistsException();
        }

        activityCacheService.evictListAfterCommit();

        return new AdminActivityCategoryVO(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getSortOrder(),
                category.getStatus());
    }

    /**
     * 按需更新分类资料；名称重复由检查和数据库唯一约束共同防护，分类状态保持不变。
     *
     * @param id 分类 ID
     * @param request 分类修改请求
     * @return 修改后的分类信息
     */
    @Override
    @Transactional
    public AdminActivityCategoryVO updateCategory(Long id, UpdateActivityCategoryDTO request) {
        ActivityCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new CategoryNotFoundException();
        }
        // 检查请求是否为空
        if (request.getName() == null && request.getDescription() == null && request.getSortOrder() == null) {
            throw new InvalidCategoryRequestException();
        }
        // 更新分类名称
        if (request.getName() != null) {
            String normalizedName = request.getName().trim();
            if (normalizedName.isEmpty()) {
                throw new InvalidCategoryRequestException();
            }
            // 检查分类名称是否发生改变，如果改变了，那就走进入if逻辑
            if (!normalizedName.equals(category.getName())) {
                // 检查要修改的分类名称是否与其他已经存在的分离名称重名
                Long duplicateCount = categoryMapper.selectCount(Wrappers.<ActivityCategory>lambdaQuery()
                        .eq(ActivityCategory::getName, normalizedName)
                        .ne(ActivityCategory::getId, id));  //冗余
                if (duplicateCount != null && duplicateCount > 0) {
                    throw new CategoryNameAlreadyExistsException();
                }
                category.setName(normalizedName);
            }
        }

        if (request.getDescription() != null) {
            category.setDescription(request.getDescription());
        }
        if (request.getSortOrder() != null) {
            category.setSortOrder(request.getSortOrder());
        }

        try {
            int updatedRows = categoryMapper.updateById(category);
            if (updatedRows == 0) {
                throw new CategoryNotFoundException();
            }
        } catch (DuplicateKeyException exception) {
            throw new CategoryNameAlreadyExistsException();
        }

        activityCacheService.evictListAfterCommit();

        return new AdminActivityCategoryVO(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getSortOrder(),
                category.getStatus());
    }

    /**
     * 计算未指定排序值时的默认值，使新分类排在现有分类之后。
     *
     * @return 最大排序值加 10；分类为空时返回 10
     */
    private Integer findNextSortOrder() {
        QueryWrapper<ActivityCategory> query = new QueryWrapper<>();
        // 拿到排序值最大的分类
        query.select("sort_order")
                .orderByDesc("sort_order")
                .orderByDesc("id")
                .last("LIMIT 1");
        // 查询排序值最大的分类
        ActivityCategory lastCategory = categoryMapper.selectOne(query);
        if (lastCategory == null) {
            return 10;
        }
        // 如果排序值最大分类的排序值大于等于 Integer.MAX_VALUE - 10，则返回 Integer.MAX_VALUE
        if (lastCategory.getSortOrder() >= Integer.MAX_VALUE - 10) {
            return Integer.MAX_VALUE;
        }
        return lastCategory.getSortOrder() + 10;
    }

    /**
     * 更新分类启用状态；重复提交相同状态视为成功，不影响已使用该分类的活动。
     *
     * @param id 分类 ID
     * @param request 分类状态修改请求
     * @return 修改后的分类信息
     */
    @Override
    @Transactional
    public AdminActivityCategoryVO updateCategoryStatus(Long id, UpdateActivityCategoryStatusDTO request) {
        if (request == null) {
            throw new InvalidCategoryRequestException();
        }
        String status = request.getStatus();
        // 检查状态是否合法
        if (!"ACTIVE".equals(status) && !"DISABLED".equals(status)) {
            throw new InvalidCategoryRequestException();
        }

        ActivityCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new CategoryNotFoundException();
        }
        // 检查分类状态是否发生改变，如果改变了，那就走进入if逻辑
        if (!status.equals(category.getStatus())) {
            category.setStatus(status);
            int updatedRows = categoryMapper.updateById(category);
            if (updatedRows == 0) {
                throw new CategoryNotFoundException();
            }
        }

        activityCacheService.evictListAfterCommit();

        return new AdminActivityCategoryVO(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getSortOrder(),
                category.getStatus());
    }
    /**
     * 查询所有状态的分类，并按排序值和 ID 升序返回。
     *
     * @return 包含启用和停用状态的活动分类列表
     */
    @Override
    public List<AdminActivityCategoryVO> listAllCategories() {
        QueryWrapper<ActivityCategory> query = new QueryWrapper<>();
        query.orderByAsc("sort_order")
                .orderByAsc("id");

        return categoryMapper.selectList(query).stream()
                .map(category -> new AdminActivityCategoryVO(
                        category.getId(),
                        category.getName(),
                        category.getDescription(),
                        category.getSortOrder(),
                        category.getStatus()))
                .toList();
    }
}
