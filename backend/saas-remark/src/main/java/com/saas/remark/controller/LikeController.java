package com.saas.remark.controller;

import com.saas.common.domain.R;
import com.saas.remark.domain.dto.LikeFormDTO;
import com.saas.remark.service.ILikeService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 点赞接口：切换点赞状态、查询点赞数、查询当前用户是否已点赞。
 */
@Api(tags = "点赞")
@RestController
@RequestMapping("/likes")
@RequiredArgsConstructor
public class LikeController {

    private final ILikeService likeService;

    /** 返回切换后的状态：true 为已点赞，false 为已取消。 */
    @ApiOperation("点赞或取消点赞")
    @PostMapping("/toggle")
    public R<Boolean> toggle(@Valid @RequestBody LikeFormDTO dto) {
        return R.ok(likeService.toggle(dto));
    }

    @ApiOperation("点赞数")
    @GetMapping("/count")
    public R<Long> count(@RequestParam("bizType") String bizType,
                         @RequestParam("bizId") Long bizId) {
        return R.ok(likeService.count(bizType, bizId));
    }

    @ApiOperation("当前用户是否已点赞")
    @GetMapping("/liked")
    public R<Boolean> liked(@RequestParam("bizType") String bizType,
                            @RequestParam("bizId") Long bizId) {
        return R.ok(likeService.liked(bizType, bizId));
    }
}
