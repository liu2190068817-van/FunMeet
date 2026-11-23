package com.example.activityplatform.service;

import com.example.activityplatform.pojo.vo.ActivityRegistrationListVO;
import com.example.activityplatform.pojo.vo.ActivityRegistrationVO;
import com.example.activityplatform.pojo.vo.MyActivityRegistrationVO;

import java.util.List;

public interface ActivityRegistrationService {

    /**
     * 查询活动有效报名名单；仅活动发起人或管理员可查看。
     *
     * @param activityId 活动 ID
     * @param requesterId 当前登录用户 ID
     * @param administrator 当前用户是否为管理员
     * @return 活动有效报名者列表
     */
    List<ActivityRegistrationListVO> listActivityRegistrations(
            Long activityId, Long requesterId, boolean administrator);

    /**
     * 为当前用户报名指定活动，验证活动条件并原子占用一个名额。
     *
     * @param activityId 活动 ID
     * @param userId 当前登录用户 ID
     * @return 报名成功信息
     */
    ActivityRegistrationVO registerActivity(Long activityId, Long userId);

    /**
     * 取消当前用户在指定活动中的有效报名；仅允许活动开始前退出，并释放一个名额。
     *
     * @param activityId 活动 ID
     * @param userId 当前登录用户 ID
     */
    void cancelRegistration(Long activityId, Long userId);

    /**
     * 查询当前用户的全部报名历史，不按报名状态或活动状态过滤。
     *
     * @param userId 当前登录用户 ID
     * @return 当前用户的报名历史及活动摘要
     */
    List<MyActivityRegistrationVO> listMyRegistrations(Long userId);
}
