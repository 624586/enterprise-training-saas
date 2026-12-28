package com.saas.media.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.media.domain.vo.MediaPlaybackVO;
import com.saas.media.domain.vo.MediaVO;
import com.saas.media.service.IMediaService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

    @ApiOperation("查询视频转码状态并获取短时播放地址")
    @GetMapping("/{id}/playback")
    public R<MediaPlaybackVO> playback(@PathVariable("id") Long id) {
        return R.ok(mediaService.playback(id));
    }

    @ApiOperation("生成加密 HLS 播放文件")
    @PostMapping("/{id}/transcode")
    public R<MediaVO> transcode(@PathVariable("id") Long id) {
        return R.ok(mediaService.transcode(id));
    }

    /** 播放器凭短期签名读取重写后的播放列表。 */
    @GetMapping("/{id}/playback/manifest")
    public ResponseEntity<String> playbackManifest(
            @PathVariable("id") Long id,
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("expiresAt") Long expiresAt,
            @RequestParam("signature") String signature) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.apple.mpegurl"))
                .cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer")
                .header("X-Content-Type-Options", "nosniff")
                .body(mediaService.playbackManifest(id, tenantId, expiresAt, signature));
    }

    /** 密钥文件保存在静态资源目录之外，只能用已签名播放地址读取。 */
    @GetMapping("/{id}/playback/key")
    public ResponseEntity<byte[]> playbackKey(
            @PathVariable("id") Long id,
            @RequestParam("tenantId") Long tenantId,
            @RequestParam("expiresAt") Long expiresAt,
            @RequestParam("signature") String signature) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer")
                .header("X-Content-Type-Options", "nosniff")
                .body(mediaService.playbackKey(id, tenantId, expiresAt, signature));
    }

    @ApiOperation("删除媒体文件")
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@PathVariable("id") Long id) {
        return R.ok(mediaService.deleteMedia(id));
    }
}
