package com.example.activityplatform.registration.service;

import com.example.activityplatform.registration.pojo.vo.ActivityRegistrationListVO;
import com.example.activityplatform.registration.pojo.vo.MyActivityRegistrationVO;
import java.util.List;

/**
 * 报名服务跨服务聚合查询接口。
 */
public interface RegistrationAggregationService {

    /**
     * U14 查询指定活动的有效报名名单（校验发起人或管理员权限，并批量聚合用户资料）。
     */
    List<ActivityRegistrationListVO> listActivityRegistrations(Long activityId, Long currentUserId, String roleCode);

    /**
     * U17 查询当前登录用户的报名记录（批量聚合活动摘要）。
     */
    List<MyActivityRegistrationVO> listMyRegistrations(Long currentUserId);
}
