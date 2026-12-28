package com.saas.push.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.push.domain.dto.PushFormDTO;
import com.saas.push.domain.po.PushTask;
import com.saas.push.domain.vo.PushProgressVO;
import com.saas.push.domain.vo.PushTaskVO;

/**
 * 推送任务业务接口。
 */
public interface IPushTaskService extends IService<PushTask> {

    Long createTask(PushFormDTO dto);

    PushProgressVO progress(Long taskId);

    PageDTO<PushTaskVO> pageTasks(PageQuery query);

    /** 暂停任务，消费者收到暂停信号后延迟回队。 */
    void pause(Long taskId);

    /** 恢复任务并重新投递待处理明细。 */
    void resume(Long taskId);

    /** 撤回任务，尚未处理的明细不再投递。 */
    void withdraw(Long taskId);

    /** 重推失败和待处理明细，返回重新投递数量。 */
    int retry(Long taskId);
}
