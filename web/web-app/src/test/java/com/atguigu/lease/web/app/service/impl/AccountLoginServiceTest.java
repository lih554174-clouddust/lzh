package com.atguigu.lease.web.app.service.impl;

import com.atguigu.lease.common.exception.LeaseException;
import com.atguigu.lease.model.entity.UserInfo;
import com.atguigu.lease.model.enums.BaseStatus;
import com.atguigu.lease.web.app.mapper.UserInfoMapper;
import com.atguigu.lease.web.app.vo.user.AccountVo;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class AccountLoginServiceTest {
    @Mock UserInfoMapper mapper;
    @Mock StringRedisTemplate redis;
    @Mock ValueOperations<String,String> values;
    @InjectMocks LoginServiceImpl service;
    @BeforeEach void metadata() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(), "test"), UserInfo.class);
    }
    AccountVo account(String password) { AccountVo a=new AccountVo();a.setUsername("DemoUser");a.setPassword(password);return a; }
    void attempts() { when(redis.opsForValue()).thenReturn(values);when(values.increment(anyString())).thenReturn(1L); }
    UserInfo user(BaseStatus status) { UserInfo u=new UserInfo();u.setId(1L);u.setUsername("demouser");u.setStatus(status);u.setPassword(new BCryptPasswordEncoder().encode("Correct123!"));return u; }
    @Test void shortPasswordRejected() {
        assertEquals(202,assertThrows(LeaseException.class,()->service.register(account("short"))).getCode());verifyNoInteractions(mapper);
    }
    @Test void duplicateRejected() {
        when(mapper.selectCount(any())).thenReturn(1L);
        assertEquals(409,assertThrows(LeaseException.class,()->service.register(account("Correct123!"))).getCode());verify(mapper,never()).insert(any());
    }
    @Test void registrationHashesPasswordAndDoesNotBindPhone() {
        when(mapper.selectCount(any())).thenReturn(0L);
        when(mapper.insert(any())).thenAnswer(i->{((UserInfo)i.getArgument(0)).setId(1L);return 1;});
        assertNotNull(service.register(account("Correct123!")));
        ArgumentCaptor<UserInfo> cap=ArgumentCaptor.forClass(UserInfo.class);verify(mapper).insert(cap.capture());
        assertNotEquals("Correct123!",cap.getValue().getPassword());
        assertTrue(new BCryptPasswordEncoder().matches("Correct123!",cap.getValue().getPassword()));
        assertEquals("demouser",cap.getValue().getUsername());assertNull(cap.getValue().getPhone());
    }
    @Test void wrongPasswordRejected() {
        attempts();when(mapper.selectOne(any())).thenReturn(user(BaseStatus.ENABLE));
        assertEquals(508,assertThrows(LeaseException.class,()->service.passwordLogin(account("Wrong123!"))).getCode());
    }
    @Test void disabledAccountRejected() {
        attempts();when(mapper.selectOne(any())).thenReturn(user(BaseStatus.DISABLE));
        assertEquals(507,assertThrows(LeaseException.class,()->service.passwordLogin(account("Correct123!"))).getCode());
    }
    @Test void correctPasswordLogsIn() {
        attempts();when(mapper.selectOne(any())).thenReturn(user(BaseStatus.ENABLE));
        assertNotNull(service.passwordLogin(account("Correct123!")));verify(redis).delete("app:password:attempts:demouser");
    }
    @Test void excessiveAttemptsBlocked() {
        when(redis.opsForValue()).thenReturn(values);when(values.increment(anyString())).thenReturn(11L);
        assertEquals(429,assertThrows(LeaseException.class,()->service.passwordLogin(account("Correct123!"))).getCode());verifyNoInteractions(mapper);
    }
}
