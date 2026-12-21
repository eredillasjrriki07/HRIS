package com.rdev.hris.identity.domain.shared;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Minimal UUID v7 generator (placeholder until the UUID v7 library decision in spec 12.2 is made).
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {
    }

    public static UUID next() {
        long timestamp = System.currentTimeMillis() & 0xFFFFFFFFFFFFL; // 48 bits
        byte[] r = new byte[10];
        RANDOM.nextBytes(r);

        long msb = (timestamp << 16)
                | 0x7000L                          // version 7
                | ((r[0] & 0x0FL) << 8)
                | (r[1] & 0xFFL);

        long lsb = 0;
        for (int i = 2; i < 10; i++) {
            lsb = (lsb << 8) | (r[i] & 0xFFL);
        }
        lsb = (lsb & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L; // variant 10

        return new UUID(msb, lsb);
    }
}