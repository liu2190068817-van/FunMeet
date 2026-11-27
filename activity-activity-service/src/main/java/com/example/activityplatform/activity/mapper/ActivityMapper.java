package com.example.activityplatform.activity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.activity.pojo.entity.Activity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 活动数据访问接口。
 */
@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {

    /**
     * 原子调整活动当前报名人数，保证结果不小于 0 且不超过人数上限。
     */
    @Update("UPDATE activities SET current_participants = current_participants + #{delta}, updated_at = UTC_TIMESTAMP() "
            + "WHERE id = #{id} AND current_participants + #{delta} >= 0 "
            + "AND current_participants + #{delta} <= max_participants")
    int adjustParticipants(@Param("id") Long id, @Param("delta") int delta);
}
