package com.saas.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.saas.pay.domain.po.Refund;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 退款 Mapper。
 */
public interface RefundMapper extends BaseMapper<Refund> {

    /** 只允许一个并发审核通过待审核退款。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE refund SET status = 1, update_time = #{now} " +
            "WHERE id = #{refundId} AND tenant_id = #{tenantId} AND status = 0")
    int approveIfPending(@Param("refundId") Long refundId,
                         @Param("tenantId") Long tenantId,
                         @Param("now") LocalDateTime now);

    /** 只允许一个并发审核驳回待审核退款。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE refund SET status = 2, update_time = #{now} " +
            "WHERE id = #{refundId} AND tenant_id = #{tenantId} AND status = 0")
    int rejectIfPending(@Param("refundId") Long refundId,
                        @Param("tenantId") Long tenantId,
                        @Param("now") LocalDateTime now);

    /** Outbox 投递成功后才把同意中的退款标记为完成。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE refund SET status = 3, update_time = #{now} " +
            "WHERE id = #{refundId} AND tenant_id = #{tenantId} AND status = 1")
    int completeApprovedRefund(@Param("refundId") Long refundId,
                               @Param("tenantId") Long tenantId,
                               @Param("now") LocalDateTime now);

    /** 检查重复投递时退款是否已由先前尝试完成。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT status FROM refund WHERE id = #{refundId} AND tenant_id = #{tenantId} LIMIT 1")
    Integer selectStatusForOutbox(@Param("refundId") Long refundId,
                                  @Param("tenantId") Long tenantId);
}
