package com.enterprise.rag.admin.controller;

import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.common.constant.CommonConstants;
import com.enterprise.rag.domain.dto.LoginDTO;
import com.enterprise.rag.domain.vo.LoginVO;
import com.enterprise.rag.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

/**
 * 认证 Controller
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    @Resource
    private UserService userService;

    @PostMapping("/login")
    public CommonResult<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return CommonResult.success(userService.login(dto));
    }

    @PostMapping("/logout")
    public CommonResult<Void> logout(HttpServletRequest request) {
        String token = request.getHeader(CommonConstants.TOKEN_HEADER);
        if (token != null && token.startsWith(CommonConstants.TOKEN_PREFIX)) {
            token = token.substring(CommonConstants.TOKEN_PREFIX.length());
        }
        userService.logout(token);
        return CommonResult.success();
    }
}
