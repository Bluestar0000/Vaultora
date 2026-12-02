package com.banking.security;

import com.banking.entity.AppUser;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;

@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final long ttlMinutes;

    public JwtService(SecretKey jwtKey, @Value("${app.jwt.ttl-minutes:60}") long ttlMinutes) {
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
        this.ttlMinutes = ttlMinutes;
    }

    public long ttlSeconds() {
        return ttlMinutes * 60;
    }

    public String issue(AppUser user) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("vaultora")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttlSeconds()))
                .subject(user.getEmail())
                .claim("role", user.getRole().name());
        if (user.getCustomerId() != null) {
            claims.claim("customerId", user.getCustomerId());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}