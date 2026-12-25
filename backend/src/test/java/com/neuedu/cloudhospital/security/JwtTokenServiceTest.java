package com.neuedu.cloudhospital.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import org.junit.jupiter.api.Test;

/** 令牌签发与验签：声明还原、篡改拒绝、缺少密钥时快速失败。 */
class JwtTokenServiceTest {

    private static final String SECRET = "test-only-secret-0123456789abcdef-32bytes";

    private JwtTokenService service(String secret) {
        JwtProperties properties = new JwtProperties();
        properties.setIssuer("cloud-hospital");
        properties.setTtlSeconds(3600);
        properties.setSecret(secret);
        return new JwtTokenService(properties);
    }

    @Test
    void issuedTokenRestoresTrustedIdentity() {
        JwtTokenService service = service(SECRET);
        CurrentUserDTO user = new CurrentUserDTO(1301L, Role.DOCTOR, null, 201L);

        CurrentUserDTO principal = service.verify(service.issue(user));

        assertThat(principal.userId()).isEqualTo(1301L);
        assertThat(principal.role()).isEqualTo(Role.DOCTOR);
        assertThat(principal.doctorId()).isEqualTo(201L);
        assertThat(principal.patientId()).isNull();
        assertThat(CurrentUsers.authority(principal.role())).isEqualTo("ROLE_DOCTOR");
        assertThat(service.ttlSeconds()).isEqualTo(3600);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = service(SECRET).issue(new CurrentUserDTO(1201L, Role.PATIENT, 101L, null));

        assertThatThrownBy(() -> service("another-secret-0123456789abcdef-32bytes").verify(token))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void malformedTokenIsRejected() {
        assertThatThrownBy(() -> service(SECRET).verify("not-a-jwt"))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> service("too-short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }
}
