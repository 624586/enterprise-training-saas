package com.saas.message.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.message.domain.dto.NoticeFormDTO;
import com.saas.message.domain.po.Notice;
import com.saas.message.domain.vo.NoticeVO;

/**
 * 公告业务接口。
 */
public interface INoticeService extends IService<Notice> {

    /** 创建公告并向目标员工发送站内信 */
    Long createNotice(NoticeFormDTO dto);

    /** 分页查询当前企业公告 */
    PageDTO<NoticeVO> pageNotices(PageQuery query);
}