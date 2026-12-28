package com.saas.search.controller;

import com.saas.common.domain.R;
import com.saas.search.domain.vo.SearchResultVO;
import com.saas.search.service.ISearchService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识库搜索接口。
 */
@Api(tags = "知识库搜索")
@RestController
@RequestMapping("/search")
@RequiredArgsConstructor
public class SearchController {

    private final ISearchService searchService;

    @ApiOperation("搜索课程与知识小节")
    @GetMapping("/knowledge")
    public R<List<SearchResultVO>> knowledge(
            @RequestParam("keyword") String keyword,
            @RequestParam(value = "limit", required = false) Integer limit) {
        return R.ok(searchService.search(keyword, limit));
    }
}