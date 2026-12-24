package com.neuedu.cloudhospital.security;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * 统一登录令牌：HS256 自签，声明 sub(账号)/role/pid/did/iss/exp。
 * 其他服务只需同一份验签密钥即可校验，无需回调登录服务。
 */
@Component
@Profile({"mysql", "test"})
public class JwtTokenService {

    static final String CLAIM_ROLE = "role";
    static final String CLAIM_PATIENT_ID = "pid";
    static final String CLAIM_DOCTOR_ID = "did";

    private final JwtProperties properties;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtTokenService(JwtProperties properties) {
        this.properties = properties;
        SecretKey key = new SecretKeySpec(properties.requireSecretBytes(), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        nimbus.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.getIssuer()));
        this.decoder = nimbus;
    }

    public long ttlSeconds() {
        return properties.getTtlSeconds();
    }

    public String issue(CurrentUserDTO user) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(properties.getIssuer())
                .subject(String.valueOf(user.userId()))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(properties.getTtlSeconds()))
                .claim(CLAIM_ROLE, user.role().name());
        if (user.patientId() != null) {
            claims.claim(CLAIM_PATIENT_ID, String.valueOf(user.patientId()));
        }
        if (user.doctorId() != null) {
            claims.claim(CLAIM_DOCTOR_ID, String.valueOf(user.doctorId()));
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    /** 校验签名、签发者与过期时间，并还原受信身份（principal 用契约里的 CurrentUserDTO）。 */
    public CurrentUserDTO verify(String token) {
        Jwt jwt;
        try {
            jwt = decoder.decode(token);
        } catch (JwtException | IllegalArgumentException ex) {
            throw BizException.unauthorized();
        }
        String role = jwt.getClaimAsString(CLAIM_ROLE);
        if (role == null || jwt.getSubject() == null) {
            throw BizException.unauthorized();
        }
        try {
            return new CurrentUserDTO(
                    Long.valueOf(jwt.getSubject()),
                    Role.valueOf(role),
                    parseId(jwt.getClaimAsString(CLAIM_PATIENT_ID)),
                    parseId(jwt.getClaimAsString(CLAIM_DOCTOR_ID)));
        } catch (IllegalArgumentException ex) {
            throw BizException.unauthorized();
        }
    }

    private Long parseId(String value) {
        return value == null || value.isBlank() ? null : Long.valueOf(value);
    }

    /** 令牌过期时间，便于测试断言。 */
    public Date expiresAt(CurrentUserDTO user) {
        return Date.from(Instant.now().plusSeconds(properties.getTtlSeconds()));
    }
}
