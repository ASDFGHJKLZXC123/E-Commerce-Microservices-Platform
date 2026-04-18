package com.ecommerce.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "security.jwt")
public class JwtProperties {
    private String secret = "change-me-change-me-change-me-change-me-change-me-change-me-12";
    private int accessTtlMinutes = 15;
    private int refreshTtlDays = 7;
    private String issuer = "ecommerce-platform";

    public String getSecret() { return secret; }
    public void setSecret(String secret) { this.secret = secret; }
    public int getAccessTtlMinutes() { return accessTtlMinutes; }
    public void setAccessTtlMinutes(int accessTtlMinutes) { this.accessTtlMinutes = accessTtlMinutes; }
    public int getRefreshTtlDays() { return refreshTtlDays; }
    public void setRefreshTtlDays(int refreshTtlDays) { this.refreshTtlDays = refreshTtlDays; }
    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }
}
