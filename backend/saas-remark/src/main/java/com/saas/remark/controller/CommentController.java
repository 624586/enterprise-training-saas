package com.saas.remark.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.remark.domain.dto.CommentFormDTO;
import com.saas.remark.domain.vo.CommentVO;
import com.saas.remark.service.ICommentService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 评论接口：发表评论或回复、按业务对象分页查询、删除自己的评论。
 */
@Api(tags = "评论")
@RestController
@RequestMapping("/comments")
@RequiredArgsConstructor
public class CommentController {

    private final ICommentService commentService;

    @ApiOperation("发表评论或回复")
    @PostMapping
    public R<Long> create(@Valid @RequestBody CommentFormDTO dto) {
        return R.ok(commentService.createComment(dto));
    }

    @ApiOperation("分页查询评论")
    @GetMapping("/page")
    public R<PageDTO<CommentVO>> page(@RequestParam("bizType") String bizType,
                                      @RequestParam("bizId") Long bizId,
                                      PageQuery query) {
        return R.ok(commentService.pageComments(bizType, bizId, query));
    }

    @ApiOperation("删除自己的评论")
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@PathVariable("id") Long id) {
        return R.ok(commentService.deleteComment(id));
    }
}
