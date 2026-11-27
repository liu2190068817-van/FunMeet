package com.example.activityplatform.activity.service;

import com.example.activityplatform.activity.pojo.dto.ActivityCommandDTO;
import com.example.activityplatform.activity.pojo.entity.Activity;
import com.example.activityplatform.common.PageResult;
import java.util.List;

/**
 * 活动核心业务服务接口（U06-U13、A01-A04）。
 */
public interface ActivityBusinessService {

    /**
     * U06 分页查询已发布公开活动列表。
     */
    PageResult<Activity> listPublicActivities(String keyword, Long categoryId, int page, int pageSize);

    /**
     * U07 查询单个已发布公开活动详情。
     */
    Activity getPublicDetail(Long id);

    /**
     * U08 创建活动并提交审核。
     */
    Activity createActivity(Long organizerId, ActivityCommandDTO request);

    /**
     * U09 发起人局部修改活动（通过 RegistrationInternalClient 校验有效报名约束）。
     */
    Activity updateActivity(Long id, Long organizerId, ActivityCommandDTO request);

    /**
     * U10 发起人重新提交已拒绝活动。
     */
    Activity resubmitActivity(Long id, Long organizerId);

    /**
     * U11 发起人取消活动。
     */
    void cancelByOrganizer(Long id, Long organizerId);

    /**
     * U12 发起人标记已开始活动完成。
     */
    void completeActivity(Long id, Long organizerId);

    /**
     * U13 查询当前用户发起的全部活动。
     */
    List<Activity> listOrganizedActivities(Long organizerId);

    /**
     * A01 管理端按状态查询活动列表。
     */
    List<Activity> listAdminActivities(String status);

    /**
     * A02 管理端审核通过活动。
     */
    void approveActivity(Long id, Long adminId);

    /**
     * A03 管理端审核拒绝活动。
     */
    void rejectActivity(Long id, Long adminId, String reason);

    /**
     * A04 管理端强制取消已发布活动。
     */
    void cancelByAdmin(Long id);
}
