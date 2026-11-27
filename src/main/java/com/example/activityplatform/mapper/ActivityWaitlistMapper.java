package com.example.activityplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.pojo.entity.ActivityWaitlist;
import com.example.activityplatform.pojo.vo.WaitlistVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 活动候补队列数据访问接口。
 */
public interface ActivityWaitlistMapper extends BaseMapper<ActivityWaitlist> {

    /**
     * 锁定当前用户在指定活动中的候补记录，支持安全防重与重新排队。
     */
    @Select("SELECT * FROM activity_waitlist WHERE activity_id = #{activityId} AND user_id = #{userId} FOR UPDATE")
    ActivityWaitlist selectByActivityIdAndUserIdForUpdate(
            @Param("activityId") Long activityId, @Param("userId") Long userId);

    /**
     * 锁定指定活动最早一条 WAITING 状态的候补记录（按 id 升序即先到先得），供取消报名时自动递补。
     */
    @Select("SELECT * FROM activity_waitlist WHERE activity_id = #{activityId} AND status = 'WAITING' " +
            "ORDER BY id ASC LIMIT 1 FOR UPDATE")
    ActivityWaitlist selectFirstWaitingForUpdate(@Param("activityId") Long activityId);

    /**
     * 计算某条 WAITING 候补记录在当前活动队列中的位次（从 1 开始）。
     */
    @Select("SELECT COUNT(*) FROM activity_waitlist WHERE activity_id = #{activityId} " +
            "AND status = 'WAITING' AND id <= #{waitlistId}") // AND id <= #{waitlistId} 只数排在自己前面（含自己）的人。
    long countPositionInQueue(@Param("activityId") Long activityId, @Param("waitlistId") Long waitlistId);

    /**
     * 将队首 WAITING 候补记录标记为 PROMOTED（已自动转正）。
     */
    @Update("UPDATE activity_waitlist SET status = 'PROMOTED', promoted_at = UTC_TIMESTAMP(), " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'WAITING'")
    int markPromoted(@Param("id") Long id);

    /**
     * 将用户当前 WAITING 候补记录取消。
     */
    @Update("UPDATE activity_waitlist SET status = 'CANCELED', canceled_at = UTC_TIMESTAMP(), " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'WAITING'")
    int markCanceled(@Param("id") Long id);

    /**
     * 将用户历史已取消/过期的候补记录重新激活为 WAITING（重新排队）。
     */
    @Update("UPDATE activity_waitlist SET status = 'WAITING', canceled_at = NULL, promoted_at = NULL, " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status IN ('CANCELED', 'EXPIRED')")
    int reactivateAsWaiting(@Param("id") Long id);

    /**
     * 活动取消时，批量将该活动下所有 WAITING 候补记录标记为 CANCELED。
     */
    @Update("UPDATE activity_waitlist SET status = 'CANCELED', canceled_at = UTC_TIMESTAMP(), " +
            "updated_at = UTC_TIMESTAMP() WHERE activity_id = #{activityId} AND status = 'WAITING'")
    int cancelAllWaitingByActivityId(@Param("activityId") Long activityId);

    /**
     * 查询当前用户的全部候补记录及关联活动摘要，按创建时间倒序排列。
     */
    @Select("SELECT w.id AS waitlistId, w.activity_id AS activityId, a.title AS activityTitle, " +
            "a.start_at AS activityStartAt, a.status AS activityStatus, w.status AS waitlistStatus, " +
            "w.created_at AS createdAt, w.promoted_at AS promotedAt " +
            "FROM activity_waitlist w JOIN activities a ON a.id = w.activity_id " +
            "WHERE w.user_id = #{userId} ORDER BY w.created_at DESC, w.id DESC")
    List<WaitlistVO> selectMyWaitlist(@Param("userId") Long userId);
}
