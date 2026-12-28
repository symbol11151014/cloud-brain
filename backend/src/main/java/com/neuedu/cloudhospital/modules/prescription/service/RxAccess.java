package com.neuedu.cloudhospital.modules.prescription.service;

import java.util.function.Supplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.api.*;
import com.neuedu.cloudhospital.shared.enums.*;
import static com.neuedu.cloudhospital.modules.prescription.service.RxFailure.require;

@Component
@Profile({"mysql","prod"})
public record RxAccess(ObjectProvider<EncounterApi> visits,
                       ObjectProvider<MedicalRecordQueryApi> records,
                       ObjectProvider<HealthProfileQueryApi> profiles,
                       ObjectProvider<ReceiptPort> receipts) {
    public static <T> T needed(ObjectProvider<T> provider) {
        var api=provider.getIfAvailable();
        require(api!=null,502,"联合服务尚未接入");
        return api;
    }
    public CurrentUserDTO doctor() {
        var auth=SecurityContextHolder.getContext().getAuthentication();
        require(auth!=null && auth.isAuthenticated() && auth.getPrincipal() instanceof CurrentUserDTO,
                401,"需要有效的登录身份");
        var user=(CurrentUserDTO)auth.getPrincipal();
        require(user.role()==Role.DOCTOR && user.doctorId()!=null,403,"需要医生权限");
        return user;
    }
    public EncounterDTO read(long id) {
        var user=doctor();
        var visit=encounterCall(() -> needed(visits).getEncounter(id));
        require(visit!=null && visit.encounterId()==id && user.doctorId().equals(visit.doctorId()),
                403,"非本次接诊医生");
        return visit;
    }
    public HealthProfileDTO profile(EncounterDTO visit) {
        var value=needed(profiles).getHealthProfile(visit.patientId());
        require(value!=null && visit.patientId().equals(value.patientId()),502,"健康资料缺失或归属不符");
        return value;
    }
    public <T> T locked(long id, Supplier<T> action) {
        var doctor=doctor();
        return encounterCall(() -> needed(visits).withWriteLock(id, visit -> {
            require(visit!=null && visit.encounterId()==id && doctor.doctorId().equals(visit.doctorId()),
                    403,"非本次接诊医生");
            require(visit.status()==EncounterStatus.IN_PROGRESS && !needed(records).isArchived(id),
                    409,"就诊未接诊、已归档或已结束");
            return action.get();
        }));
    }

    // EncounterApi 尚未定义公共异常。仅转换已知的就诊错误，其他异常原样传播。
    private static <T> T encounterCall(Supplier<T> call) {
        try {
            return call.get();
        } catch (RuntimeException ex) {
            var type=ex.getClass();
            if (!type.getName().equals("com.neuedu.cloudhospital.modules.triage.service.EncounterService$Failure"))
                throw ex;
            try {
                int status=type.getField("status").getInt(ex);
                int code=type.getField("code").getInt(ex);
                boolean known=switch (status) {
                    case 400 -> code==10001;
                    case 401 -> code==20001;
                    case 403 -> code==20003;
                    case 404 -> code==10004;
                    case 409 -> code==10009;
                    default -> false;
                };
                if (known) throw new RxFailure(status,ex.getMessage());
            } catch (ReflectiveOperationException | IllegalArgumentException ignored) {
                // 接口实现变化时保留原异常，避免将未知故障误报为业务拒绝。
            }
            throw ex;
        }
    }
}
