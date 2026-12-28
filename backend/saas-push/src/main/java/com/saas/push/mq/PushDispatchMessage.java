package com.saas.push.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 推送分发消息，一批最多 500 个明细 ID。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PushDispatchMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long tenantId;
    private Long taskId;
    private List<Long> detailIds;
    private Integer attempt;
}
