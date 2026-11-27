package com.example.activityplatform.service;

import com.example.activityplatform.pojo.vo.WaitlistVO;

import java.util.List;

/**
 * 活动候补排队业务接口。
 */
public interface ActivityWaitlistService {

    /**
     * 当已发布活动名额已满且未过报名截止时间时，加入候补队列（W01）。
     *
     * @param activityId 活动 ID
     * @param userId 当前登录用户 ID
     * @return 候补记录及当前排队位次
     */
    WaitlistVO joinWaitlist(Long activityId, Long userId);

    /**
     * 退出指定活动的候补队列，重复退出按幂等成功处理（W02）。
     *
     * @param activityId 活动 ID
     * @param userId 当前登录用户 ID
     */
    void cancelWaitlist(Long activityId, Long userId);

    /**
     * 查询当前登录用户的全部候补记录及排队位次（W03）。
     *
     * @param userId 当前登录用户 ID
     * @return 候补列表
     */
    List<WaitlistVO> listMyWaitlist(Long userId);
}
