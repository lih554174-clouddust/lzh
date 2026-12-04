package com.atguigu.lease.web.app.service;

import com.atguigu.lease.web.app.vo.user.LoginVo;
import com.atguigu.lease.web.app.vo.user.UserInfoVo;

public interface LoginService {
    String register(com.atguigu.lease.web.app.vo.user.AccountVo account);
    String passwordLogin(com.atguigu.lease.web.app.vo.user.AccountVo account);
    void sendCode(String phone);

    String login(LoginVo loginVo);

    UserInfoVo getLoginUserInfoById(Long userId);
}
