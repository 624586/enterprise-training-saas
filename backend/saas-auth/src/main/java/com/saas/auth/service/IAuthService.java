package com.saas.auth.service;

import com.saas.api.dto.auth.TenantAccessDTO;
import com.saas.api.dto.auth.UserAccessContextDTO;
import com.saas.auth.domain.dto.LoginDTO;
import com.saas.auth.domain.vo.LoginVO;

import java.util.List;

/**
 * 认证业务接口。
 */
public interface IAuthService {

    LoginVO login(LoginDTO dto);

    void logout();

    UserAccessContextDTO context();

    List<TenantAccessDTO> myTenants();
}