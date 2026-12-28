package com.neuedu.cloudhospital.modules.triage.service;

import java.util.regex.Pattern;

/** Opaque client keys are case-sensitive ASCII and are never trimmed or normalized. */
final class TriageIdempotencyKeys {
    private static final Pattern ALLOWED = Pattern.compile("^[A-Za-z0-9_-]{1,128}$");

    private TriageIdempotencyKeys() {
    }

    static boolean isValid(String key) {
        return key != null && ALLOWED.matcher(key).matches();
    }
}
