package com.atguigu.lease.web.app.service.impl;

import com.atguigu.lease.model.entity.ViewAppointment;
import com.atguigu.lease.web.app.mapper.ViewAppointmentMapper;
import com.atguigu.lease.web.app.service.ApartmentInfoService;
import com.atguigu.lease.web.app.service.ViewAppointmentService;
import com.atguigu.lease.web.app.vo.apartment.ApartmentItemVo;
import com.atguigu.lease.web.app.vo.appointment.AppointmentDetailVo;
import com.atguigu.lease.web.app.vo.appointment.AppointmentItemVo;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Date;
import java.util.Objects;
import com.atguigu.lease.common.exception.LeaseException;
import com.atguigu.lease.common.login.LoginUserHolder;
import com.atguigu.lease.model.enums.AppointmentStatus;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.transaction.annotation.Transactional;

/**
 * @author liubo
 * @description 针对表【view_appointment(预约看房信息表)】的数据库操作Service实现
 * @createDate 2023-07-26 11:12:39
 */
@Service
public class ViewAppointmentServiceImpl extends ServiceImpl<ViewAppointmentMapper, ViewAppointment>
        implements ViewAppointmentService {

    @Autowired
    private ViewAppointmentMapper viewAppointmentMapper;

    @Autowired
    private ApartmentInfoService apartmentInfoService;

    @Override
    @Transactional
    public void saveForCurrentUser(ViewAppointment appointment) {
        Long userId = LoginUserHolder.getLoginUser().getUserId();
        if (appointment.getId() != null) {
            ViewAppointment original = viewAppointmentMapper.selectById(appointment.getId());
            requireOwner(original, userId);
            if (original.getAppointmentStatus() != AppointmentStatus.WAITING
                    || appointment.getAppointmentStatus() != AppointmentStatus.CANCELED) {
                throw new LeaseException(202, "仅可取消待看房预约");
            }
            int changed = viewAppointmentMapper.update(null, new LambdaUpdateWrapper<ViewAppointment>()
                    .eq(ViewAppointment::getId, original.getId())
                    .eq(ViewAppointment::getUserId, userId)
                    .eq(ViewAppointment::getAppointmentStatus, AppointmentStatus.WAITING)
                    .set(ViewAppointment::getAppointmentStatus, AppointmentStatus.CANCELED));
            if (changed != 1) throw new LeaseException(202, "预约状态已变化，请刷新");
            return;
        }
        if (appointment.getApartmentId() == null || apartmentInfoService.getById(appointment.getApartmentId()) == null
                || appointment.getName() == null || appointment.getName().isBlank()
                || appointment.getPhone() == null || !appointment.getPhone().matches("1\\d{10}")
                || appointment.getAppointmentTime() == null || !appointment.getAppointmentTime().after(new Date())) {
            throw new LeaseException(202, "请填写有效公寓、姓名、手机号和未来预约时间");
        }
        ViewAppointment created = new ViewAppointment();
        created.setUserId(userId);
        created.setApartmentId(appointment.getApartmentId());
        created.setName(appointment.getName().trim());
        created.setPhone(appointment.getPhone());
        created.setAppointmentTime(appointment.getAppointmentTime());
        created.setAdditionalInfo(appointment.getAdditionalInfo());
        created.setAppointmentStatus(AppointmentStatus.WAITING);
        viewAppointmentMapper.insert(created);
    }

    private void requireOwner(ViewAppointment appointment, Long userId) {
        if (appointment == null || !Objects.equals(appointment.getUserId(), userId)) {
            throw new LeaseException(403, "无权访问该预约");
        }
    }

    @Override
    public List<AppointmentItemVo> listItem(Long userId) {
        return viewAppointmentMapper.listItem(userId);
    }

    @Override
    public AppointmentDetailVo getDetailById(Long id) {
        ViewAppointment viewAppointment = viewAppointmentMapper.selectById(id);
        requireOwner(viewAppointment, LoginUserHolder.getLoginUser().getUserId());
        ApartmentItemVo apartmentItemVo = apartmentInfoService.selectApartmentItemVoById(viewAppointment.getApartmentId());

        AppointmentDetailVo appointmentDetailVo = new AppointmentDetailVo();
        BeanUtils.copyProperties(viewAppointment, appointmentDetailVo);
        appointmentDetailVo.setApartmentItemVo(apartmentItemVo);
        return appointmentDetailVo;
    }
}




