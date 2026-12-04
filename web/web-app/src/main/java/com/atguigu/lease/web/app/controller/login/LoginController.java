package com.atguigu.lease.web.app.controller.login;


import com.atguigu.lease.common.login.LoginUserHolder;
import com.atguigu.lease.common.result.Result;
import com.atguigu.lease.web.app.service.LoginService;
import com.atguigu.lease.web.app.vo.user.LoginVo;
import com.atguigu.lease.web.app.vo.user.UserInfoVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@Tag(name = "登录管理")
@RestController
@RequestMapping("/app/")
public class LoginController {

    @Autowired
    private LoginService service;

    @PostMapping("login/register")
    @Operation(summary = "账号密码注册")
    public Result<String> register(@RequestBody com.atguigu.lease.web.app.vo.user.AccountVo account) {
        return Result.ok(service.register(account));
    }

    @PostMapping("login/password")
    @Operation(summary = "账号密码登录")
    public Result<String> passwordLogin(@RequestBody com.atguigu.lease.web.app.vo.user.AccountVo account) {
        return Result.ok(service.passwordLogin(account));
    }

    @GetMapping("login/getCode")
    @Operation(summary = "获取短信验证码")
    public Result getCode(@RequestParam String phone) {
        service.sendCode(phone);
        return Result.ok();
    }

    @PostMapping("login")
    @Operation(summary = "登录")
    public Result<String> login(@RequestBody LoginVo loginVo) {
        String token = service.login(loginVo);
        return Result.ok(token);
    }

    @GetMapping("info")
    @Operation(summary = "获取登录用户信息")
    public Result<UserInfoVo> info() {
        UserInfoVo userInfoVo = service.getLoginUserInfoById(LoginUserHolder.getLoginUser().getUserId());
        return Result.ok(userInfoVo);
    }
}

