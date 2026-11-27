package com.example.activityplatform.registration.service;

import com.example.activityplatform.registration.pojo.entity.ActivityRegistration;
import com.example.activityplatform.registration.pojo.entity.ActivityWaitlist;

/**
 * 报名与候补写操作服务接口（U15 / U16 / V2.0 候补）。
 */
public interface RegistrationCommandService {

    /**
     * U15 报名活动（通过 ActivityInternalClient 校验活动快照并原子占位）。
     */
    ActivityRegistration register(Long activityId, Long userId);

    /**
     * U16 取消自己的报名，并释放名额与触发候补自动递补。
     */
    void cancelRegistration(Long activityId, Long userId);

    /**
     * 加入活动候补队列。
     */
    ActivityWaitlist joinWaitlist(Long activityId, Long userId);

    /**
     * 取消自己的候补记录。
     */
    void cancelWaitlist(Long activityId, Long userId);
}
