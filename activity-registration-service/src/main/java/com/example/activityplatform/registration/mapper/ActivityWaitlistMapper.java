package com.example.activityplatform.registration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.registration.pojo.entity.ActivityWaitlist;
import org.apache.ibatis.annotations.Mapper;

/**
 * 活动候补队列数据访问接口。
 */
@Mapper
public interface ActivityWaitlistMapper extends BaseMapper<ActivityWaitlist> {
}
