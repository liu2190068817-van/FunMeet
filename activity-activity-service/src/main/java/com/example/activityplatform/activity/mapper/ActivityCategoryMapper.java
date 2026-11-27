package com.example.activityplatform.activity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.activity.pojo.entity.ActivityCategory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 活动分类数据访问接口。
 */
@Mapper
public interface ActivityCategoryMapper extends BaseMapper<ActivityCategory> {
}
