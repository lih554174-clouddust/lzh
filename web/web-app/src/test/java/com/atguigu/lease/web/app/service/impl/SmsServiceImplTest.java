package com.atguigu.lease.web.app.service.impl;

import com.atguigu.lease.web.app.service.SmsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "RUN_SMS_TEST", matches = "true")
class SmsServiceImplTest {

    @Autowired
    private SmsService service;

    @Test
    void sendSms() {
        service.sendSms(java.util.Objects.requireNonNull(System.getenv("SMS_TEST_PHONE")), "123456");
    }

}
