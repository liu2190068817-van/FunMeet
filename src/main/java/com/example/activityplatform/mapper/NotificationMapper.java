package com.example.activityplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.pojo.entity.Notification;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 站内通知数据访问接口。
 */
public interface NotificationMapper extends BaseMapper<Notification> {

    /**
     * 按创建时间倒序、ID 倒序查询指定用户的站内通知。
     *
     * @param userId 当前用户 ID
     * @return 通知实体列表
     */
    @Select("SELECT * FROM notifications WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC")
    List<Notification> selectByUserIdOrderByCreatedDesc(@Param("userId") Long userId);

    /**
     * 统计指定用户当前未读通知数。
     *
     * @param userId 当前用户 ID
     * @return 未读数
     */
    @Select("SELECT COUNT(*) FROM notifications WHERE user_id = #{userId} AND read_at IS NULL")
    long countUnreadByUserId(@Param("userId") Long userId);

    /**
     * 将属于当前用户的单条未读通知标记为已读。
     *
     * @param id 通知 ID
     * @param userId 当前用户 ID
     * @return 更新行数
     */
    @Update("UPDATE notifications SET read_at = UTC_TIMESTAMP() " +
            "WHERE id = #{id} AND user_id = #{userId} AND read_at IS NULL")
    int markAsRead(@Param("id") Long id, @Param("userId") Long userId);
}
