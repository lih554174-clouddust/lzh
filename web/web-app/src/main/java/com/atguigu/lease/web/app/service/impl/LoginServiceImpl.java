package com.atguigu.lease.web.app.service.impl;

import com.atguigu.lease.common.constant.RedisConstant;
import com.atguigu.lease.common.exception.LeaseException;
import com.atguigu.lease.common.result.ResultCodeEnum;
import com.atguigu.lease.common.utils.CodeUtil;
import com.atguigu.lease.common.utils.JwtUtil;
import com.atguigu.lease.model.entity.UserInfo;
import com.atguigu.lease.model.enums.BaseStatus;
import com.atguigu.lease.web.app.mapper.UserInfoMapper;
import com.atguigu.lease.web.app.service.LoginService;
import com.atguigu.lease.web.app.service.SmsService;
import com.atguigu.lease.web.app.vo.user.LoginVo;
import com.atguigu.lease.web.app.vo.user.UserInfoVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.dao.DuplicateKeyException;
import com.atguigu.lease.web.app.vo.user.AccountVo;

@Service
public class LoginServiceImpl implements LoginService {

    @Autowired
    private SmsService smsService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private UserInfoMapper userInfoMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);
    private final String dummyHash = passwordEncoder.encode("not-a-real-account-password");

    private String validateAccount(AccountVo account) {
        if (account == null || account.getUsername() == null
                || !account.getUsername().matches("[A-Za-z][A-Za-z0-9_]{3,31}")) {
            throw new LeaseException(202, "账号需为4—32位字母、数字或下划线，且以字母开头");
        }
        String password = account.getPassword();
        if (password == null || password.length() < 8 || password.length() > 64
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new LeaseException(202, "密码需为8—64位，UTF-8编码不超过72字节");
        }
        return account.getUsername().toLowerCase(Locale.ROOT);
    }

    @Override
    public String register(AccountVo account) {
        String username = validateAccount(account);
        String nickname = account.getNickname() == null ? "" : account.getNickname().trim();
        if (nickname.isEmpty()) nickname = username.substring(0, Math.min(username.length(), 20));
        if (nickname.length() > 20) throw new LeaseException(202, "昵称不能超过20个字符");
        if (userInfoMapper.selectCount(new LambdaQueryWrapper<UserInfo>().eq(UserInfo::getUsername, username)) > 0) {
            throw new LeaseException(409, "账号已存在，请直接登录或使用其他账号");
        }
        UserInfo user = new UserInfo();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(account.getPassword()));
        user.setNickname(nickname);
        user.setStatus(BaseStatus.ENABLE);
        try { userInfoMapper.insert(user); }
        catch (DuplicateKeyException e) { throw new LeaseException(409, "账号已存在，请使用其他账号"); }
        return JwtUtil.createToken(user.getId(), "account:" + username);
    }

    @Override
    public String passwordLogin(AccountVo account) {
        String username = validateAccount(account);
        String key = "app:password:attempts:" + username;
        Long attempts = stringRedisTemplate.opsForValue().increment(key);
        if (Long.valueOf(1).equals(attempts)) stringRedisTemplate.expire(key, 10, TimeUnit.MINUTES);
        if (attempts != null && attempts > 10) throw new LeaseException(429, "尝试过于频繁，请10分钟后重试");
        UserInfo user = userInfoMapper.selectOne(new LambdaQueryWrapper<UserInfo>()
                .select(UserInfo::getId, UserInfo::getUsername, UserInfo::getPassword, UserInfo::getStatus)
                .eq(UserInfo::getUsername, username));
        String hash = user == null || user.getPassword() == null ? dummyHash : user.getPassword();
        boolean matches = passwordEncoder.matches(account.getPassword(), hash);
        if (user == null || !matches) throw new LeaseException(508, "账号或密码错误");
        if (user.getStatus() != BaseStatus.ENABLE) throw new LeaseException(ResultCodeEnum.APP_ACCOUNT_DISABLED_ERROR);
        stringRedisTemplate.delete(key);
        return JwtUtil.createToken(user.getId(), "account:" + username);
    }

    @Override
    public void sendCode(String phone) {
        if (phone == null || !phone.matches("1\\d{10}")) throw new LeaseException(202, "请输入有效手机号");
        String code = CodeUtil.getRandomCode(6);
        String key = RedisConstant.APP_LOGIN_PREFIX + phone;

        Boolean hasKey = stringRedisTemplate.hasKey(key);
        if (Boolean.TRUE.equals(hasKey)) {
            Long ttl = stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
            if (ttl != null && ttl > RedisConstant.APP_LOGIN_CODE_TTL_SEC - RedisConstant.APP_LOGIN_CODE_RESEND_TIME_SEC) {
                throw new LeaseException(ResultCodeEnum.APP_SEND_SMS_TOO_OFTEN);
            }
        }

        smsService.sendSms(phone, code);
        stringRedisTemplate.opsForValue().set(key, code, RedisConstant.APP_LOGIN_CODE_TTL_SEC, TimeUnit.SECONDS);
    }

    @Override
    public String login(LoginVo loginVo) {

        if (!StringUtils.hasLength(loginVo.getPhone())) {
            throw new LeaseException(ResultCodeEnum.APP_LOGIN_PHONE_EMPTY);
        }

        if (!StringUtils.hasLength(loginVo.getCode())) {
            throw new LeaseException(ResultCodeEnum.APP_LOGIN_CODE_EMPTY);
        }


        String key = RedisConstant.APP_LOGIN_PREFIX + loginVo.getPhone();
        String code = stringRedisTemplate.opsForValue().get(key);

        if (!StringUtils.hasLength(code)) {
            throw new LeaseException(ResultCodeEnum.APP_LOGIN_CODE_EXPIRED);
        }

        if (!loginVo.getCode().equals(code)) {
            throw new LeaseException(ResultCodeEnum.APP_LOGIN_CODE_ERROR);
        }

        LambdaQueryWrapper<UserInfo> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserInfo::getPhone, loginVo.getPhone());
        UserInfo userInfo = userInfoMapper.selectOne(queryWrapper);

        if (userInfo == null) {
            //注册
            userInfo = new UserInfo();
            userInfo.setPhone(loginVo.getPhone());
            userInfo.setNickname("尚庭公寓-" + loginVo.getPhone().substring(7));
            userInfo.setStatus(BaseStatus.ENABLE);
            userInfoMapper.insert(userInfo);
        } else {
            //禁用？
            if (userInfo.getStatus() == BaseStatus.DISABLE) {
                throw new LeaseException(ResultCodeEnum.APP_ACCOUNT_DISABLED_ERROR);
            }
        }

        stringRedisTemplate.delete(key);
        return JwtUtil.createToken(userInfo.getId(), userInfo.getPhone());
    }

    @Override
    public UserInfoVo getLoginUserInfoById(Long userId) {
        UserInfo userInfo = userInfoMapper.selectById(userId);
        return  new UserInfoVo(userInfo.getNickname(),userInfo.getAvatarUrl());
    }
}
