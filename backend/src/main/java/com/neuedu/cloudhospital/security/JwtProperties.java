package com.neuedu.cloudhospital.security;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 令牌配置。密钥只从环境变量 JWT_SECRET 注入，禁止写进仓库或前端。
 * 装配该组件的 profile 与需要连库的安全链一致（mysql / test）。
 */
@Component
@Profile({"mysql", "test"})
@ConfigurationProperties(prefix = "hospital.security")
public class JwtProperties {

    /** 签发者，校验时要求一致。 */
    private String issuer = "cloud-hospital";

    /** 令牌有效秒数，对应 LoginResult.expiresIn。 */
    private long ttlSeconds = 3600;

    /** HS256 密钥，长度至少 32 字节。 */
    private String secret = "";

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }

    public void setTtlSeconds(long ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    /** 校验并返回密钥字节，配置不合法时启动即失败，不把问题留到运行期。 */
    public byte[] requireSecretBytes() {
        String value = secret == null ? "" : secret.trim();
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "hospital.security.secret 未配置或不足 32 字节，请设置环境变量 JWT_SECRET（至少 32 个字符）");
        }
        return bytes;
    }
}
