package com.example.activityplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.pojo.entity.Activity;
import com.example.activityplatform.pojo.vo.AdminActivityListVO;
import com.example.activityplatform.pojo.vo.OrganizedActivityListVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.time.LocalDateTime;
import com.example.activityplatform.pojo.vo.PublicActivityListVO;
import com.example.activityplatform.pojo.vo.PublicActivityDetailVO;

/**
 * 活动数据访问接口，提供活动记录的基础查询与管理端列表查询能力。
 */
public interface ActivityMapper extends BaseMapper<Activity> {

    /**
     * 统计符合公开范围和筛选条件的活动总数。
     */
    long countPublic(@Param("keyword") String keyword, @Param("categoryId") Long categoryId,
                     @Param("fromUtc") LocalDateTime from, @Param("toUtc") LocalDateTime to);

    /**
     * 按开始时间、ID 升序读取一页公开活动摘要。
     */
    List<PublicActivityListVO> selectPublicPage(@Param("keyword") String keyword, @Param("categoryId") Long categoryId,
            @Param("fromUtc") LocalDateTime from, @Param("toUtc") LocalDateTime to,
            @Param("offset") long offset, @Param("size") int size);

    /**
     * 按 ID 查询已发布活动的公开详情和分类名称。
     */
    PublicActivityDetailVO selectPublicActivityDetail(@Param("id") Long id);

    /**
     * 锁定指定活动记录，串行化活动修改与后续报名操作。
     *
     * @param id 活动 ID
     * @return 活动记录；不存在时返回 null
     */
    // 执行悲观行锁，防超卖
    @Select("SELECT * FROM activities WHERE id = #{id} FOR UPDATE")
    Activity selectByIdForUpdate(@Param("id") Long id);

    /**
     * 查询当前发起人自己的活动及其状态，不限制活动生命周期状态。
     *
     * @param organizerId 当前登录发起人 ID
     * @return 按创建时间倒序排列的本人活动列表
     */
    List<OrganizedActivityListVO> selectOrganizedActivities(@Param("organizerId") Long organizerId);

    /**
     * 查询管理端活动列表及分类、发起人展示信息；未指定状态时返回全部活动。
     *
     * @param status 可选活动状态
     * @return 按创建时间倒序排列的活动列表
     */
    List<AdminActivityListVO> selectAdminActivities(@Param("status") ActivityStatus status);

    /**
     * 仅将待审核活动原子更新为已发布，并写入审核人和 UTC 审核时间。
     *
     * @param id 活动 ID
     * @param reviewerId 审核管理员 ID
     * @return 更新行数；状态已被其他请求改变时为 0
     */
    @Update("UPDATE activities SET status = 'PUBLISHED', reviewed_by = #{reviewerId}, " +
            "reviewed_at = UTC_TIMESTAMP(), updated_at = UTC_TIMESTAMP() " +
            "WHERE id = #{id} AND status = 'PENDING_REVIEW'")
    int approvePendingActivity(@Param("id") Long id, @Param("reviewerId") Long reviewerId);

    /**
     * 仅将待审核活动原子更新为已拒绝，并写入拒绝原因、审核人和 UTC 审核时间。
     *
     * @param id 活动 ID
     * @param reviewerId 审核管理员 ID
     * @param reason 拒绝原因
     * @return 更新行数；状态已改变时为 0
     */
    @Update("UPDATE activities SET status = 'REJECTED', review_reason = #{reason}, " +
            "reviewed_by = #{reviewerId}, reviewed_at = UTC_TIMESTAMP(), updated_at = UTC_TIMESTAMP() " +
            "WHERE id = #{id} AND status = 'PENDING_REVIEW'")
    int rejectPendingActivity(@Param("id") Long id, @Param("reviewerId") Long reviewerId,
                              @Param("reason") String reason);

    /**
     * 将发起人自己的已拒绝活动重新提交审核，并清除上一次审核信息。
     *
     * @param id 活动 ID
     * @param organizerId 当前发起人 ID
     * @return 更新行数；活动不属于该发起人或不处于 REJECTED 时为 0
     */
    @Update("UPDATE activities SET status = 'PENDING_REVIEW', review_reason = NULL, reviewed_by = NULL, " +
            "reviewed_at = NULL, updated_at = UTC_TIMESTAMP() " +
            "WHERE id = #{id} AND organizer_id = #{organizerId} AND status = 'REJECTED'")
    int resubmitRejectedActivity(@Param("id") Long id, @Param("organizerId") Long organizerId);

    /**
     * 仅允许发起人取消自己的待审核或已发布活动，并保留活动及报名记录。
     *
     * @param id 活动 ID
     * @param organizerId 当前发起人 ID
     * @return 更新行数；身份或活动状态不符时为 0
     */
    @Update("UPDATE activities SET status = 'CANCELED', canceled_at = UTC_TIMESTAMP(), " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND organizer_id = #{organizerId} " +
            "AND status IN ('PENDING_REVIEW', 'PUBLISHED')")
    int cancelOrganizedActivity(@Param("id") Long id, @Param("organizerId") Long organizerId);

    /**
     * 查询数据库当前 UTC 时间，用于与活动开始时间比较。
     *
     * @return 数据库 UTC 当前时间
     */
    @Select("SELECT UTC_TIMESTAMP()")
    LocalDateTime selectUtcNow();

    /**
     * 将发起人自己的已发布且已开始活动标记为完成。
     *
     * @param id 活动 ID
     * @param organizerId 当前发起人 ID
     * @return 更新行数；活动尚未开始或状态/身份不符时为 0
     */
    @Update("UPDATE activities SET status = 'COMPLETED', completed_at = UTC_TIMESTAMP(), " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND organizer_id = #{organizerId} " +
            "AND status = 'PUBLISHED' AND start_at <= UTC_TIMESTAMP()")
    int completeStartedActivity(@Param("id") Long id, @Param("organizerId") Long organizerId);

    /**
     * 仅取消已发布的活动，记录取消时间并保留活动及其关联记录。
     *
     * @param id 活动 ID
     * @return 更新行数；活动不处于已发布状态时为 0
     */
    @Update("UPDATE activities SET status = 'CANCELED', canceled_at = UTC_TIMESTAMP(), " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'PUBLISHED'")
    int cancelPublishedActivity(@Param("id") Long id);

    /**
     * 在数据库 UTC 时间、活动状态和剩余名额均允许时原子占用一个活动名额。
     *
     * @param id 活动 ID
     * @return 更新行数；已不能报名时为 0
     */
    @Update("UPDATE activities SET current_participants = current_participants + 1, " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'PUBLISHED' " +
            "AND signup_deadline > UTC_TIMESTAMP() AND start_at > UTC_TIMESTAMP() " +
            "AND current_participants < max_participants")
    int incrementParticipantCountForRegistration(@Param("id") Long id);

    /**
     * 释放指定活动的一个报名名额，避免当前人数被扣减到负数。
     *
     * @param id 活动 ID
     * @return 更新行数；活动不存在或当前人数为 0 时为 0
     */
    @Update("UPDATE activities SET current_participants = current_participants - 1, " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND current_participants > 0")
    int decrementParticipantCountForCancellation(@Param("id") Long id);
}
