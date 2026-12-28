package com.saas.media.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.media.domain.vo.MediaVO;
import com.saas.media.service.IMediaService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 媒体文件接口。
 */
@Api(tags = "媒体文件")
@RestController
@RequestMapping("/media")
@RequiredArgsConstructor
public class MediaController {

    private final IMediaService mediaService;

    @ApiOperation("上传媒体文件")
    @PostMapping("/upload")
    public R<MediaVO> upload(@RequestParam("file") MultipartFile file,
                             @RequestParam(value = "type", required = false) String type,
                             @RequestParam(value = "duration", required = false) Integer duration) {
        return R.ok(mediaService.upload(file, type, duration));
    }

    @ApiOperation("分页查询媒体文件")
    @GetMapping("/page")
    public R<PageDTO<MediaVO>> page(PageQuery query,
                                    @RequestParam(value = "type", required = false) String type,
                                    @RequestParam(value = "keyword", required = false) String keyword) {
        return R.ok(mediaService.pageMedia(query, type, keyword));
    }

    @ApiOperation("媒体文件详情")
    @GetMapping("/{id}")
    public R<MediaVO> detail(@PathVariable("id") Long id) {
        return R.ok(mediaService.detail(id));
    }

    @ApiOperation("删除媒体文件")
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@PathVariable("id") Long id) {
        return R.ok(mediaService.deleteMedia(id));
    }
}