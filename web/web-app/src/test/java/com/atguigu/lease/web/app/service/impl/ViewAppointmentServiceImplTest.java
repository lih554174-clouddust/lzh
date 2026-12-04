package com.atguigu.lease.web.app.service.impl;

import com.atguigu.lease.common.exception.LeaseException;
import com.atguigu.lease.common.login.LoginUser;
import com.atguigu.lease.common.login.LoginUserHolder;
import com.atguigu.lease.model.entity.ViewAppointment;
import com.atguigu.lease.model.enums.AppointmentStatus;
import com.atguigu.lease.web.app.mapper.ViewAppointmentMapper;
import com.atguigu.lease.web.app.service.ApartmentInfoService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ViewAppointmentServiceImplTest {
    @Mock ViewAppointmentMapper mapper;
    @Mock ApartmentInfoService apartments;
    @InjectMocks ViewAppointmentServiceImpl service;
    @BeforeEach void login() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(
                        new com.baomidou.mybatisplus.core.MybatisConfiguration(), "test"), ViewAppointment.class);
        LoginUserHolder.setLoginUser(new LoginUser(1L, "19900001135"));
    }
    @AfterEach void clear() { LoginUserHolder.clear(); }
    ViewAppointment existing(long owner, AppointmentStatus status) {
        ViewAppointment a = new ViewAppointment(); a.setId(10L); a.setUserId(owner); a.setAppointmentStatus(status); return a;
    }
    @Test void foreignDetailDenied() {
        when(mapper.selectById(10L)).thenReturn(existing(2, AppointmentStatus.WAITING));
        assertEquals(403, assertThrows(LeaseException.class, () -> service.getDetailById(10L)).getCode());
        verifyNoInteractions(apartments);
    }
    @Test void missingDetailDenied() {
        assertEquals(403, assertThrows(LeaseException.class, () -> service.getDetailById(10L)).getCode());
    }
    @Test void foreignCancellationDenied() {
        when(mapper.selectById(10L)).thenReturn(existing(2, AppointmentStatus.WAITING));
        assertThrows(LeaseException.class, () -> service.saveForCurrentUser(existing(1, AppointmentStatus.CANCELED)));
        verify(mapper, never()).update(any(), any());
    }
    @Test void repeatCancellationDenied() {
        when(mapper.selectById(10L)).thenReturn(existing(1, AppointmentStatus.CANCELED));
        assertThrows(LeaseException.class, () -> service.saveForCurrentUser(existing(1, AppointmentStatus.CANCELED)));
        verify(mapper, never()).update(any(), any());
    }
    @Test void validCancellationUsesConditionalUpdate() {
        when(mapper.selectById(10L)).thenReturn(existing(1, AppointmentStatus.WAITING));
        when(mapper.update(isNull(), any())).thenReturn(1);
        service.saveForCurrentUser(existing(1, AppointmentStatus.CANCELED));
        verify(mapper).update(isNull(), any());
    }
    @Test void concurrentStatusChangeRejected() {
        when(mapper.selectById(10L)).thenReturn(existing(1, AppointmentStatus.WAITING));
        assertThrows(LeaseException.class, () -> service.saveForCurrentUser(existing(1, AppointmentStatus.CANCELED)));
    }
    @Test void invalidCreationRejected() {
        assertThrows(LeaseException.class, () -> service.saveForCurrentUser(new ViewAppointment()));
        verify(mapper, never()).insert(any());
    }
}
