package com.atguigu.lease.web.app.service.impl;

import com.aliyun.dysmsapi20170525.Client;
import com.aliyun.dysmsapi20170525.models.*;
import com.atguigu.lease.common.exception.LeaseException;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SmsDeliveryTest {
    Client client=Mockito.mock(Client.class);
    SmsServiceImpl service=new SmsServiceImpl();
    @BeforeEach void init() {
        ReflectionTestUtils.setField(service,"client",client);
        ReflectionTestUtils.setField(service,"signName","");
        ReflectionTestUtils.setField(service,"templateCode","");
    }
    void configured() {
        ReflectionTestUtils.setField(service,"signName","test-sign");
        ReflectionTestUtils.setField(service,"templateCode","test-template");
    }
    @Test void missingConfigDoesNotCallProvider() {
        assertEquals(503,assertThrows(LeaseException.class,()->service.sendSms("19900001135","123456")).getCode());verifyNoInteractions(client);
    }
    @Test void providerBusinessFailureRejected() throws Exception {
        configured();when(client.sendSms(any())).thenReturn(new SendSmsResponse().setBody(new SendSmsResponseBody().setCode("isv.BUSINESS_LIMIT_CONTROL")));
        assertThrows(LeaseException.class,()->service.sendSms("19900001135","123456"));
    }
    @Test void providerSuccessAccepted() throws Exception {
        configured();when(client.sendSms(any())).thenReturn(new SendSmsResponse().setBody(new SendSmsResponseBody().setCode("OK")));
        assertDoesNotThrow(()->service.sendSms("19900001135","123456"));
    }
}
