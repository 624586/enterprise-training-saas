package com.saas.message.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.utils.TenantContext;
import com.saas.message.domain.dto.MessageBatchSendDTO;
import com.saas.message.domain.dto.MessageQueryDTO;
import com.saas.message.domain.dto.MessageSendDTO;
import com.saas.message.domain.vo.MessageVO;
import com.saas.message.service.IMessageService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 消息中心接口：我的消息查询、已读管理，以及管理员手工发送站内信。
 * <p>“/messages”与“/messages/page”两个地址的分页查询功能相同，保留两者以兼容前端调用。</p>
 */
@Api(tags = "消息中心")
@RestController
@RequestMapping("/messages")
@RequiredArgsConstructor
public class MessageController {

    private final IMessageService messageService;

    @ApiOperation("分页查询我的消息")
    @GetMapping({"", "/page"})
    public R<PageDTO<MessageVO>> page(MessageQueryDTO query) {
        return R.ok(messageService.pageMessages(query));
    }

    @ApiOperation("查询我的未读消息数")
    @GetMapping("/unread/count")
    public R<Long> unreadCount() {
        return R.ok(messageService.unreadCount());
    }

    @ApiOperation("查询消息详情")
    @GetMapping("/{id}")
    public R<MessageVO> detail(@PathVariable("id") Long id) {
        return R.ok(messageService.detail(id));
    }

    @ApiOperation("标记消息已读")
    @PutMapping("/{id}/read")
    public R<Boolean> markRead(@PathVariable("id") Long id) {
        return R.ok(messageService.markRead(id));
    }

    @ApiOperation("全部标记已读")
    @PutMapping("/read-all")
    public R<Integer> markAllRead() {
        return R.ok(messageService.markAllRead());
    }

    @ApiOperation("发送单条站内信")
    @PostMapping
    public R<Long> send(@Valid @RequestBody MessageSendDTO dto) {
        return R.ok(messageService.send(dto));
    }

    /** 批量发送时企业上下文来自请求头 tenant-id，由拦截器写入 TenantContext。 */
    @ApiOperation("批量发送站内信")
    @PostMapping("/batch")
    public R<Integer> sendBatch(@Valid @RequestBody MessageBatchSendDTO dto) {
        Long tenantId = TenantContext.getTenant();
        return R.ok(messageService.sendBatch(tenantId, dto.getUserIds(), dto.getType(),
                dto.getTitle(), dto.getContent()));
    }
}
