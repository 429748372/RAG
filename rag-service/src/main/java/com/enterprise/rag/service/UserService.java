package com.enterprise.rag.service;

import com.enterprise.rag.domain.dto.LoginDTO;
import com.enterprise.rag.domain.vo.LoginVO;

/**
 * 用户服务
 */
public interface UserService {

    LoginVO login(LoginDTO dto);

    void logout(String token);
}
