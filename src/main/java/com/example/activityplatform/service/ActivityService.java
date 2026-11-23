package com.example.activityplatform.service;

import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.common.PageResult;
import com.example.activityplatform.pojo.dto.ActivityQueryDTO;
import com.example.activityplatform.pojo.dto.CreateActivityDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityDTO;
import com.example.activityplatform.pojo.vo.PublicActivityListVO;
import com.example.activityplatform.pojo.vo.PublicActivityDetailVO;
import com.example.activityplatform.pojo.vo.ActivitySubmittedVO;
import com.example.activityplatform.pojo.vo.ActivityUpdatedVO;
import com.example.activityplatform.pojo.vo.AdminActivityListVO;
import com.example.activityplatform.pojo.vo.OrganizedActivityListVO;

import java.util.List;

public interface ActivityService {

    /**
     * 按筛选条件分页查询已发布的活动。
     */
    PageResult<PublicActivityListVO> listPublicActivities(ActivityQueryDTO query);

    /**
     * 查询已发布活动的公开详情，并附带当前报名状态。
     *
     * @param id 活动 ID
     * @return 活动详情
     */
    PublicActivityDetailVO getPublicActivityDetail(Long id);

    /**
     * 创建活动并提交审核；发起人身份从当前认证主体取得。
     *
     * @param organizerId 当前登录用户 ID
     * @param request 活动创建请求
     * @return 新活动的提交结果
     */
    ActivitySubmittedVO createActivity(Long organizerId, CreateActivityDTO request);

    /**
     * 修改当前用户自己发起的活动；发起人身份由认证主体提供。
     *
     * @param organizerId 当前登录用户 ID
     * @param id 活动 ID
     * @param request 活动修改字段
     * @return 修改后的活动信息
     */
    ActivityUpdatedVO updateOrganizedActivity(Long organizerId, Long id, UpdateActivityDTO request);

    /**
     * 查询当前用户发起的全部活动及状态，不限制活动生命周期状态。
     *
     * @param organizerId 当前登录发起人 ID
     * @return 本人发起的活动列表
     */
    List<OrganizedActivityListVO> listOrganizedActivities(Long organizerId);
    /**
     * 查询管理端活动列表，可按活动状态筛选。
     *
     * @param status 可选活动状态；为空时查询全部状态
     * @return 活动列表
     */
    List<AdminActivityListVO> listAdminActivities(ActivityStatus status);

    /**
     * 将指定的待审核活动批准为已发布，并记录审核管理员。
     *
     * @param id 活动 ID
     * @param reviewerId 当前管理员 ID
     */
    void approveActivity(Long id, Long reviewerId);

    /**
     * 将待审核活动拒绝，并保存拒绝原因及审核管理员。
     *
     * @param id 活动 ID
     * @param reviewerId 当前管理员 ID
     * @param reason 拒绝原因
     */
    void rejectActivity(Long id, Long reviewerId, String reason);

    /**
     * 将当前发起人自己的已拒绝活动重新提交审核。
     *
     * @param organizerId 当前登录用户 ID
     * @param id 活动 ID
     * @return 重新提交后的活动状态
     */
    ActivitySubmittedVO resubmitRejectedActivity(Long organizerId, Long id);

    /**
     * 取消当前发起人自己的待审核或已发布活动，并保留活动及报名历史。
     *
     * @param organizerId 当前登录用户 ID
     * @param id 活动 ID
     */
    void cancelOrganizedActivity(Long organizerId, Long id);

    /**
     * 将当前发起人自己的已发布且已开始活动标记为完成。
     *
     * @param organizerId 当前登录用户 ID
     * @param id 活动 ID
     */
    void completeOrganizedActivity(Long organizerId, Long id);

    /**
     * 取消违规的已发布活动并记录取消时间。
     *
     * @param id 活动 ID
     */
    void cancelActivity(Long id);
}
