package com.saas.common.domain.query;

import lombok.Data;

/**
 * 分页查询基础参数，所有分页接口共用。
 * <p>页码从 1 开始；每页条数默认 20。调用方传入的页码或条数不合法时，由各业务服务自行兜底。</p>
 */
@Data
public class PageQuery {

    /** 页码，从 1 开始 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 是否升序 */
    private Boolean isAsc = true;

    /** 排序字段 */
    private String sortBy;

    /** 计算 SQL 偏移量：(页码 - 1) × 每页条数。 */
    public int from() {
        return (pageNo - 1) * pageSize;
    }
}
