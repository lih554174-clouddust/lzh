package com.atguigu.lease.web.app.service.impl;

import com.aliyun.dysmsapi20170525.Client;
import com.aliyun.dysmsapi20170525.models.SendSmsRequest;
import com.atguigu.lease.web.app.service.SmsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import com.atguigu.lease.common.exception.LeaseException;
import com.aliyun.dysmsapi20170525.models.SendSmsResponse;

@Service
public class SmsServiceImpl implements SmsService {

    @Autowired
    private Client client;

    @Value("${aliyun.sms.sign-name:}")
    private String signName;
    @Value("${aliyun.sms.template-code:}")
    private String templateCode;

    @Override
    public void sendSms(String phone, String code) {
        if (signName.isBlank() || templateCode.isBlank()) {
            throw new LeaseException(503, "短信服务尚未配置，请使用账号密码注册或登录");
        }
        SendSmsRequest smsRequest = new SendSmsRequest();
        smsRequest.setPhoneNumbers(phone);
        smsRequest.setTemplateCode(templateCode);
        smsRequest.setTemplateParam("{\"code\":\"" + code + "\"}");
        smsRequest.setSignName(signName);
        try {
            SendSmsResponse response = client.sendSms(smsRequest);
            if (response == null || response.getBody() == null || !"OK".equals(response.getBody().getCode())) {
                throw new LeaseException(503, "短信发送未成功，请稍后重试或使用账号密码登录");
            }
        } catch (LeaseException e) {
            throw e;
        } catch (Exception e) {
            throw new LeaseException(503, "短信服务暂不可用，请使用账号密码登录");
        }
    }
}
