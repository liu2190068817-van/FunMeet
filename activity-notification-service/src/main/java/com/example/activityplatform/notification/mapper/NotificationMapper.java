package com.example.activityplatform.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.notification.pojo.entity.Notification;
import org.apache.ibatis.annotations.Mapper;

/**
 * 站内通知数据访问接口。
 */
@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {
}
