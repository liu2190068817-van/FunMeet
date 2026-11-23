package com.example.activityplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.pojo.entity.ActivityCategory;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 活动分类数据访问接口，提供分类表的基础查询和维护能力。
 */
public interface ActivityCategoryMapper extends BaseMapper<ActivityCategory> {

    /**
     * 锁定待用于创建活动的分类记录，避免分类校验期间被并发停用。
     */
    @Select("SELECT * FROM activity_categories WHERE id = #{id} FOR UPDATE")
    ActivityCategory selectByIdForUpdate(@Param("id") Long id);
}
