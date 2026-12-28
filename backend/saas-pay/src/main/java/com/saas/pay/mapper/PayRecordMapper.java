package com.saas.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.saas.pay.domain.po.PayRecord;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 支付记录 Mapper。
 */
public interface PayRecordMapper extends BaseMapper<PayRecord> {

    /** 仅允许一个并发回调把待支付记录推进为成功。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE pay_record SET status = 1, pay_time = #{payTime}, update_time = #{payTime} " +
            "WHERE id = #{id} AND tenant_id = #{tenantId} AND status = 0")
    int markPaidIfPending(@Param("id") Long id,
                          @Param("tenantId") Long tenantId,
                          @Param("payTime") java.time.LocalDateTime payTime);
}
