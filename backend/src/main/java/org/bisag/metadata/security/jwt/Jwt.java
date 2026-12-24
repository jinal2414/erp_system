package org.bisag.metadata.security.jwt;

public record Jwt(String subject, String fp, long timestamp, long loginTimestamp) {
}
