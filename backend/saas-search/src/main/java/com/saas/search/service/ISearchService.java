package com.saas.search.service;

import com.saas.search.domain.vo.SearchResultVO;

import java.util.List;

/**
 * 搜索业务接口。
 */
public interface ISearchService {

    List<SearchResultVO> search(String keyword, Integer limit);
}