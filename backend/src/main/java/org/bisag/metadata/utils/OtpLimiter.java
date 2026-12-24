package org.bisag.metadata.utils;

import org.springframework.stereotype.Component;

@Component
public class OtpLimiter {
    public boolean allowRequest(String key) {
        return true;
    }
}
