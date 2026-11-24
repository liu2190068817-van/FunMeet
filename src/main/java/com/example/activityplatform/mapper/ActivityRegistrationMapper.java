package com.example.activityplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.pojo.entity.ActivityRegistration;
import com.example.activityplatform.pojo.vo.ActivityRegistrationListVO;
import com.example.activityplatform.pojo.vo.MyActivityRegistrationVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 报名记录数据访问接口，提供活动有效报名数量与名单查询能力。
 */
public interface ActivityRegistrationMapper extends BaseMapper<ActivityRegistration> {

    /**
     * 统计指定活动当前仍有效的报名记录。
     *
     * @param activityId 活动 ID
     * @return ACTIVE 状态报名数
     */
    @Select("SELECT COUNT(*) FROM activity_registrations WHERE activity_id = #{activityId} AND status = 'ACTIVE'")
    long countActiveByActivityId(@Param("activityId") Long activityId);

    /**
     * 查询活动当前有效报名者的公开资料，不返回账号和密码信息。
     *
     * @param activityId 活动 ID
     * @return 按报名时间排序的有效报名名单
     */
    List<ActivityRegistrationListVO> selectActiveParticipants(@Param("activityId") Long activityId);

    /**
     * 锁定当前用户在指定活动中的历史报名记录，支持安全地防重和重新报名。
     *
     * @param activityId 活动 ID
     * @param userId 当前用户 ID
     * @return 历史报名；从未报名时返回 null
     */
    @Select("SELECT * FROM activity_registrations WHERE activity_id = #{activityId} " +
            "AND user_id = #{userId} FOR UPDATE")
    ActivityRegistration selectByActivityIdAndUserIdForUpdate(
            @Param("activityId") Long activityId, @Param("userId") Long userId);

    /**
     * 将用户已取消的历史报名重新激活并刷新报名时间。
     *
     * @param id 报名记录 ID
     * @return 更新行数
     */
    @Update("UPDATE activity_registrations SET status = 'ACTIVE', registered_at = UTC_TIMESTAMP(), " +
            "canceled_at = NULL, updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'CANCELED'")
    int reactivateCanceledRegistration(@Param("id") Long id);

    /**
     * 将指定的有效报名记录标记为已取消并记录 UTC 取消时间。
     *
     * @param id 报名记录 ID
     * @return 更新行数；记录已取消或不存在时为 0
     */
    @Update("UPDATE activity_registrations SET status = 'CANCELED', canceled_at = UTC_TIMESTAMP(), " +
            "updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'ACTIVE'")
    int cancelActiveRegistration(@Param("id") Long id);

    /**
     * 查询指定活动当前所有有效报名用户的 ID，用于 Redis 报名库存懒加载初始化。
     *
     * @param activityId 活动 ID
     * @return ACTIVE 状态用户 ID 列表
     */
    @Select("SELECT user_id FROM activity_registrations WHERE activity_id = #{activityId} AND status = 'ACTIVE'")
    List<Long> selectActiveUserIdsByActivityId(@Param("activityId") Long activityId);

    /**
     * 查询当前用户的所有报名及活动摘要，不过滤报名或活动状态。
     *
     * @param userId 当前用户 ID
     * @return 按最近报名时间倒序排列的报名历史
     */
    List<MyActivityRegistrationVO> selectMyRegistrations(@Param("userId") Long userId);
}