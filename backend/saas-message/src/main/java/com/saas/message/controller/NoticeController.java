package com.saas.message.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.message.domain.dto.NoticeFormDTO;
import com.saas.message.domain.dto.RemindDTO;
import com.saas.message.domain.vo.NoticeVO;
import com.saas.message.domain.vo.RemindResultVO;
import com.saas.message.service.IMessageService;
import com.saas.message.service.INoticeService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 公告与提醒接口：发布企业公告、分页查看公告、发送学习或考试提醒。
 * <p>“/notices”与“/notices/page”两个地址的分页查询功能相同，保留两者以兼容前端调用。</p>
 */
@Api(tags = "公告与提醒")
@RestController
@RequestMapping("/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final INoticeService noticeService;
    private final IMessageService messageService;

    @ApiOperation("创建公告")
    @PostMapping
    public R<Long> createNotice(@Valid @RequestBody NoticeFormDTO dto) {
        return R.ok(noticeService.createNotice(dto));
    }

    @ApiOperation("分页查询公告")
    @GetMapping({"", "/page"})
    public R<PageDTO<NoticeVO>> page(PageQuery query) {
        return R.ok(noticeService.pageNotices(query));
    }

    @ApiOperation("发送学习或考试提醒")
    @PostMapping("/remind")
    public R<RemindResultVO> remind(@Valid @RequestBody RemindDTO dto) {
        return R.ok(messageService.remind(dto));
    }
}
