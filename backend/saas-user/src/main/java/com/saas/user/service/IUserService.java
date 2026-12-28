package com.saas.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.platform.PlatformUserDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.user.domain.dto.RegisterDTO;
import com.saas.user.domain.po.User;
import com.saas.user.domain.vo.UserVO;

/**
 * 用户业务接口。
 */
public interface IUserService extends IService<User> {
    Long register(RegisterDTO dto);
    User getByPhone(String phone);
    UserVO getUserVO(Long id);
    boolean resetPassword(Long userId, String password);
    com.saas.api.dto.user.UserAuthDTO getAuthInfoByPhone(String phone);
    PageDTO<PlatformUserDTO> platformUsers(PageQuery query, String keyword);
    boolean updatePlatformRole(Long userId, String platformRole);
    boolean updateUserStatus(Long userId, Integer status);
}
