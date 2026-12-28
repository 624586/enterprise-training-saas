package com.saas.common.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 分页结果。
 * <p>total 为总条数，pages 为总页数，list 为当前页数据。</p>
 *
 * @param <T> 列表元素类型
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageDTO<T> {

    /** 总条数 */
    private Long total;

    /** 总页数 */
    private Long pages;

    /** 当前页数据 */
    private List<T> list;

    /** 返回一个没有数据的空分页结果。 */
    public static <T> PageDTO<T> empty() {
        return new PageDTO<>(0L, 0L, new ArrayList<>());
    }
}
