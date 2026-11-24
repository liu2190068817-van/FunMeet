package com.example.activityplatform.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.activityplatform.cache.ActivityCacheService;
import com.example.activityplatform.exception.CategoryNameAlreadyExistsException;
import com.example.activityplatform.exception.CategoryNotFoundException;
import com.example.activityplatform.exception.InvalidCategoryRequestException;
import com.example.activityplatform.mapper.ActivityCategoryMapper;
import com.example.activityplatform.pojo.dto.CreateActivityCategoryDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityCategoryDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityCategoryStatusDTO;
import com.example.activityplatform.pojo.entity.ActivityCategory;
import com.example.activityplatform.pojo.vo.AdminActivityCategoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivityCategoryServiceImplTest {

    @Mock
    private ActivityCategoryMapper categoryMapper;

    @Mock
    private ActivityCacheService activityCacheService;

    private ActivityCategoryServiceImpl categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new ActivityCategoryServiceImpl(categoryMapper, activityCacheService);
    }

    @Test
    void createCategoryTrimsNameDefaultsStatusAndAppendsSortOrder() {
        CreateActivityCategoryDTO request = new CreateActivityCategoryDTO();
        request.setName("  摄影交流  ");
        request.setDescription("摄影主题活动");

        ActivityCategory highestCategory = new ActivityCategory();
        highestCategory.setSortOrder(60);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(categoryMapper.selectOne(any())).thenReturn(highestCategory);
        doAnswer(invocation -> {
            ActivityCategory insertedCategory = invocation.getArgument(0);
            insertedCategory.setId(99L);
            return 1;
        }).when(categoryMapper).insert(any(ActivityCategory.class));

        AdminActivityCategoryVO result = categoryService.createCategory(request);

        assertEquals(99L, result.getId());
        assertEquals("摄影交流", result.getName());
        assertEquals("摄影主题活动", result.getDescription());
        assertEquals(70, result.getSortOrder());
        assertEquals("ACTIVE", result.getStatus());
        verify(categoryMapper).insert(any(ActivityCategory.class));
    }

    @Test
    void createCategoryUsesRequestedSortOrder() {
        CreateActivityCategoryDTO request = new CreateActivityCategoryDTO();
        request.setName("指定排序");
        request.setSortOrder(5);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        doAnswer(invocation -> {
            ActivityCategory insertedCategory = invocation.getArgument(0);
            insertedCategory.setId(100L);
            return 1;
        }).when(categoryMapper).insert(any(ActivityCategory.class));

        AdminActivityCategoryVO result = categoryService.createCategory(request);

        assertEquals(5, result.getSortOrder());
        verify(categoryMapper).insert(any(ActivityCategory.class));
    }

    @Test
    void createCategoryRejectsExistingName() {
        CreateActivityCategoryDTO request = new CreateActivityCategoryDTO();
        request.setName("运动健身");
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        assertThrows(CategoryNameAlreadyExistsException.class,
                () -> categoryService.createCategory(request));
    }

    @Test
    void createCategoryTranslatesConcurrentDuplicateInsert() {
        CreateActivityCategoryDTO request = new CreateActivityCategoryDTO();
        request.setName("新分类");
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(categoryMapper.selectOne(any())).thenReturn(null);
        doThrow(new DuplicateKeyException("duplicate"))
                .when(categoryMapper).insert(any(ActivityCategory.class));

        assertThrows(CategoryNameAlreadyExistsException.class,
                () -> categoryService.createCategory(request));
    }

    @Test
    void updateCategoryChangesOnlyProvidedFieldsAndPreservesStatus() {
        ActivityCategory existingCategory = new ActivityCategory();
        existingCategory.setId(7L);
        existingCategory.setName("Board games");
        existingCategory.setDescription("Original description");
        existingCategory.setSortOrder(70);
        existingCategory.setStatus("ACTIVE");
        when(categoryMapper.selectById(7L)).thenReturn(existingCategory);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(categoryMapper.updateById(any(ActivityCategory.class))).thenReturn(1);

        UpdateActivityCategoryDTO request = new UpdateActivityCategoryDTO();
        request.setName("  Board meetup  ");
        request.setSortOrder(80);

        AdminActivityCategoryVO result = categoryService.updateCategory(7L, request);

        assertEquals(7L, result.getId());
        assertEquals("Board meetup", result.getName());
        assertEquals("Original description", result.getDescription());
        assertEquals(80, result.getSortOrder());
        assertEquals("ACTIVE", result.getStatus());
        verify(categoryMapper).updateById(existingCategory);
    }

    @Test
    void updateCategoryAllowsKeepingItsCurrentName() {
        ActivityCategory existingCategory = new ActivityCategory();
        existingCategory.setId(7L);
        existingCategory.setName("Board games");
        existingCategory.setDescription("Original description");
        existingCategory.setSortOrder(70);
        existingCategory.setStatus("DISABLED");
        when(categoryMapper.selectById(7L)).thenReturn(existingCategory);
        when(categoryMapper.updateById(any(ActivityCategory.class))).thenReturn(1);

        UpdateActivityCategoryDTO request = new UpdateActivityCategoryDTO();
        request.setName("Board games");

        AdminActivityCategoryVO result = categoryService.updateCategory(7L, request);

        assertEquals("Board games", result.getName());
        assertEquals("DISABLED", result.getStatus());
        verify(categoryMapper, org.mockito.Mockito.never()).selectCount(any());
    }

    @Test
    void updateCategoryRejectsDuplicateName() {
        ActivityCategory existingCategory = new ActivityCategory();
        existingCategory.setId(7L);
        existingCategory.setName("Board games");
        when(categoryMapper.selectById(7L)).thenReturn(existingCategory);
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        UpdateActivityCategoryDTO request = new UpdateActivityCategoryDTO();
        request.setName("Photography");

        assertThrows(CategoryNameAlreadyExistsException.class,
                () -> categoryService.updateCategory(7L, request));
    }

    @Test
    void updateCategoryRejectsMissingCategory() {
        when(categoryMapper.selectById(404L)).thenReturn(null);

        assertThrows(CategoryNotFoundException.class,
                () -> categoryService.updateCategory(404L, new UpdateActivityCategoryDTO()));
    }

    @Test
    void updateCategoryRejectsEmptyPatch() {
        ActivityCategory existingCategory = new ActivityCategory();
        existingCategory.setId(7L);
        when(categoryMapper.selectById(7L)).thenReturn(existingCategory);

        assertThrows(InvalidCategoryRequestException.class,
                () -> categoryService.updateCategory(7L, new UpdateActivityCategoryDTO()));
    }

    @Test
    void updateCategoryTranslatesConcurrentDuplicateName() {
        ActivityCategory existingCategory = new ActivityCategory();
        existingCategory.setId(7L);
        existingCategory.setName("Board games");
        when(categoryMapper.selectById(7L)).thenReturn(existingCategory);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        doThrow(new DuplicateKeyException("duplicate"))
                .when(categoryMapper).updateById(any(ActivityCategory.class));

        UpdateActivityCategoryDTO request = new UpdateActivityCategoryDTO();
        request.setName("Photography");

        assertThrows(CategoryNameAlreadyExistsException.class,
                () -> categoryService.updateCategory(7L, request));
    }

    @Test
    void updateCategoryStatusDisablesCategory() {
        ActivityCategory category = new ActivityCategory();
        category.setId(7L);
        category.setName("Board games");
        category.setDescription("Board game meetup");
        category.setSortOrder(70);
        category.setStatus("ACTIVE");
        when(categoryMapper.selectById(7L)).thenReturn(category);
        when(categoryMapper.updateById(any(ActivityCategory.class))).thenReturn(1);

        UpdateActivityCategoryStatusDTO request = new UpdateActivityCategoryStatusDTO();
        request.setStatus("DISABLED");

        AdminActivityCategoryVO result = categoryService.updateCategoryStatus(7L, request);

        assertEquals("DISABLED", result.getStatus());
        verify(categoryMapper).updateById(category);
    }

    @Test
    void updateCategoryStatusEnablesCategory() {
        ActivityCategory category = new ActivityCategory();
        category.setId(7L);
        category.setName("Board games");
        category.setStatus("DISABLED");
        when(categoryMapper.selectById(7L)).thenReturn(category);
        when(categoryMapper.updateById(any(ActivityCategory.class))).thenReturn(1);

        UpdateActivityCategoryStatusDTO request = new UpdateActivityCategoryStatusDTO();
        request.setStatus("ACTIVE");

        AdminActivityCategoryVO result = categoryService.updateCategoryStatus(7L, request);

        assertEquals("ACTIVE", result.getStatus());
        verify(categoryMapper).updateById(category);
    }

    @Test
    void updateCategoryStatusIsIdempotentWhenStatusAlreadyMatches() {
        ActivityCategory category = new ActivityCategory();
        category.setId(7L);
        category.setName("Board games");
        category.setStatus("ACTIVE");
        when(categoryMapper.selectById(7L)).thenReturn(category);

        UpdateActivityCategoryStatusDTO request = new UpdateActivityCategoryStatusDTO();
        request.setStatus("ACTIVE");

        AdminActivityCategoryVO result = categoryService.updateCategoryStatus(7L, request);

        assertEquals("ACTIVE", result.getStatus());
        verify(categoryMapper, org.mockito.Mockito.never()).updateById(any(ActivityCategory.class));
    }

    @Test
    void updateCategoryStatusRejectsInvalidStatus() {
        UpdateActivityCategoryStatusDTO request = new UpdateActivityCategoryStatusDTO();
        request.setStatus("PENDING");

        assertThrows(InvalidCategoryRequestException.class,
                () -> categoryService.updateCategoryStatus(7L, request));
    }

    @Test
    void updateCategoryStatusRejectsMissingCategory() {
        when(categoryMapper.selectById(404L)).thenReturn(null);
        UpdateActivityCategoryStatusDTO request = new UpdateActivityCategoryStatusDTO();
        request.setStatus("DISABLED");

        assertThrows(CategoryNotFoundException.class,
                () -> categoryService.updateCategoryStatus(404L, request));
    }
}