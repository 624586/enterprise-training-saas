package com.saas.remark.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.remark.domain.dto.PrivateMessageSendDTO;
import com.saas.remark.domain.vo.PrivateConversationVO;
import com.saas.remark.domain.vo.PrivateMessageVO;
import com.saas.remark.service.IPrivateMessageService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 私信接口：发送、会话消息、会话列表、未读数与已读标记。
 */
@Api(tags = "私信")
@RestController
@RequestMapping("/private-messages")
@RequiredArgsConstructor
public class PrivateMessageController {

    private final IPrivateMessageService privateMessageService;

    @ApiOperation("发送私信")
    @PostMapping
    public R<Long> send(@Valid @RequestBody PrivateMessageSendDTO dto) {
        return R.ok(privateMessageService.send(dto));
    }

    @ApiOperation("查询会话消息")
    @GetMapping("/conversation")
    public R<PageDTO<PrivateMessageVO>> conversation(@RequestParam("peerUserId") Long peerUserId,
                                                     PageQuery query) {
        return R.ok(privateMessageService.conversation(peerUserId, query));
    }

    @ApiOperation("会话列表")
    @GetMapping("/conversations")
    public R<List<PrivateConversationVO>> conversations() {
        return R.ok(privateMessageService.conversations());
    }

    @ApiOperation("未读私信数")
    @GetMapping("/unread/count")
    public R<Long> unreadCount() {
        return R.ok(privateMessageService.unreadCount());
    }

    /** 把对方发来的未读消息标记为已读，返回标记条数。 */
    @ApiOperation("标记与指定用户的私信已读")
    @PutMapping("/read")
    public R<Integer> markRead(@RequestParam("peerUserId") Long peerUserId) {
        return R.ok(privateMessageService.markRead(peerUserId));
    }
}
