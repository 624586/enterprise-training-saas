package com.saas.pay.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.pay.domain.po.PayOutboxMessage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 支付 Outbox Mapper。后台投递器跨企业领取消息时显式使用 tenant_id，不依赖请求线程上下文。
 */
public interface PayOutboxMapper extends BaseMapper<PayOutboxMessage> {

    /** 按消息 ID 加锁领取可重试消息；跳过其他投递器正在处理的记录。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM pay_outbox_message " +
            "WHERE id = #{id} AND deleted = 0 " +
            "AND ((status = 0 AND next_retry_time <= #{now}) " +
            "OR (status = 1 AND locked_until <= #{now})) " +
            "FOR UPDATE SKIP LOCKED")
    PayOutboxMessage lockClaimableById(@Param("id") Long id,
                                       @Param("now") LocalDateTime now);

    /** 加锁领取一条到期或租约过期的消息。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM pay_outbox_message " +
            "WHERE deleted = 0 " +
            "AND ((status = 0 AND next_retry_time <= #{now}) " +
            "OR (status = 1 AND locked_until <= #{now})) " +
            "ORDER BY COALESCE(next_retry_time, locked_until), id " +
            "LIMIT 1 FOR UPDATE SKIP LOCKED")
    PayOutboxMessage lockNextClaimable(@Param("now") LocalDateTime now);

    /** 完成与退款状态更新共用一笔本地事务。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM pay_outbox_message WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    PayOutboxMessage lockById(@Param("id") Long id);

    /** 领取消息并增加尝试代数，旧投递器不能覆盖更新一轮的结果。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE pay_outbox_message " +
            "SET status = 1, attempts = COALESCE(attempts, 0) + 1, locked_until = #{lockedUntil}, update_time = #{now} " +
            "WHERE id = #{id} AND deleted = 0 " +
            "AND ((status = 0 AND next_retry_time <= #{now}) " +
            "OR (status = 1 AND locked_until <= #{now}))")
    int markProcessing(@Param("id") Long id,
                       @Param("now") LocalDateTime now,
                       @Param("lockedUntil") LocalDateTime lockedUntil);

    /** 投递成功。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE pay_outbox_message " +
            "SET status = 2, locked_until = NULL, next_retry_time = NULL, last_error = NULL, " +
            "completed_time = #{now}, update_time = #{now} " +
            "WHERE id = #{id} AND status = 1 AND attempts = #{attempts} AND deleted = 0")
    int markCompleted(@Param("id") Long id,
                      @Param("attempts") Integer attempts,
                      @Param("now") LocalDateTime now);

    /** 投递失败后安排下一次重试。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE pay_outbox_message " +
            "SET status = 0, locked_until = NULL, next_retry_time = #{nextRetryTime}, " +
            "last_error = #{lastError}, update_time = #{now} " +
            "WHERE id = #{id} AND status = 1 AND attempts = #{attempts} AND deleted = 0")
    int markRetry(@Param("id") Long id,
                  @Param("attempts") Integer attempts,
                  @Param("nextRetryTime") LocalDateTime nextRetryTime,
                  @Param("lastError") String lastError,
                  @Param("now") LocalDateTime now);
}
