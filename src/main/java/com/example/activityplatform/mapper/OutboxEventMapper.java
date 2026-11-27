package com.example.activityplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.activityplatform.pojo.entity.OutboxEvent;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 事务发件箱事件数据访问接口。
 */
public interface OutboxEventMapper extends BaseMapper<OutboxEvent> {

    /**
     * 拉取到期且待投递的发件箱事件，按 ID 升序批量处理。
     *
     * @param limit 单批最大条数
     * @return 待投递事件列表
     */
    @Select("SELECT * FROM outbox_events WHERE status = 'PENDING' AND next_retry_at <= UTC_TIMESTAMP() " +
            "ORDER BY id ASC LIMIT #{limit}")
    List<OutboxEvent> selectDuePendingEvents(@Param("limit") int limit);

    /**
     * 将发件箱事件标记为已成功处理。
     *
     * @param id 事件主键 ID
     * @return 更新行数
     */
    @Update("UPDATE outbox_events SET status = 'PROCESSED', processed_at = UTC_TIMESTAMP(), " +
            "last_error = NULL, updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'PENDING'")
    int markProcessed(@Param("id") Long id);

    /**
     * 记录一次投递失败并按退避时间延后下次重试。
     *
     * @param id 事件主键 ID
     * @param retryCount 更新后的重试次数
     * @param nextRetryAt 下次重试 UTC 时间
     * @param lastError 错误摘要
     * @return 更新行数
     */
    @Update("UPDATE outbox_events SET retry_count = #{retryCount}, next_retry_at = #{nextRetryAt}, " +
            "last_error = #{lastError}, updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'PENDING'")
    int scheduleRetry(@Param("id") Long id,
                      @Param("retryCount") int retryCount,
                      @Param("nextRetryAt") LocalDateTime nextRetryAt,
                      @Param("lastError") String lastError);

    /**
     * 超过最大重试次数后将事件转入 DEAD 死信状态，等待人工排查与重放。
     *
     * @param id 事件主键 ID
     * @param retryCount 最终重试次数
     * @param lastError 最后一次错误摘要
     * @return 更新行数
     */
    @Update("UPDATE outbox_events SET status = 'DEAD', retry_count = #{retryCount}, " +
            "last_error = #{lastError}, updated_at = UTC_TIMESTAMP() WHERE id = #{id} AND status = 'PENDING'")
    int markDead(@Param("id") Long id,
                 @Param("retryCount") int retryCount,
                 @Param("lastError") String lastError);

    /**
     * 重放指定死信事件：重置状态为 PENDING、重试次数归零并立即到期。
     *
     * @param eventId 业务事件唯一标识
     * @return 更新行数
     */
    @Update("UPDATE outbox_events SET status = 'PENDING', retry_count = 0, next_retry_at = UTC_TIMESTAMP(), " +
            "last_error = NULL, updated_at = UTC_TIMESTAMP() WHERE event_id = #{eventId} AND status = 'DEAD'")
    int replayDeadEvent(@Param("eventId") String eventId);
}
