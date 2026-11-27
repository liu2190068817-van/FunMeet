package com.example.activityplatform.registration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.registration.pojo.entity.ActivityRegistration;
import org.apache.ibatis.annotations.Mapper;

/**
 * 活动报名记录数据访问接口。
 */
@Mapper
public interface ActivityRegistrationMapper extends BaseMapper<ActivityRegistration> {
}
