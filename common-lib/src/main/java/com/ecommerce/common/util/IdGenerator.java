package com.ecommerce.common.util;

import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lightweight ULID-style id generator. Good enough for prefixed IDs
 * like order_XYZ, pay_XYZ without pulling in a full ULID dependency.
 */
public final class IdGenerator {
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final AtomicLong MONOTONIC = new AtomicLong();

    private IdGenerator() {}

    public static String generate(String prefix) {
        long ts = System.currentTimeMillis();
        long seq = MONOTONIC.incrementAndGet() & 0xFFFF;
        byte[] rand = new byte[6];
        RANDOM.nextBytes(rand);
        StringBuilder sb = new StringBuilder(prefix);
        if (!prefix.isEmpty()) sb.append('_');
        encode(sb, ts, 10);
        encode(sb, seq, 4);
        for (byte b : rand) {
            sb.append(ALPHABET[(b & 0xFF) % ALPHABET.length]);
        }
        return sb.toString();
    }

    private static void encode(StringBuilder sb, long value, int chars) {
        char[] buf = new char[chars];
        for (int i = chars - 1; i >= 0; i--) {
            buf[i] = ALPHABET[(int) (value & 31)];
            value >>>= 5;
        }
        sb.append(buf);
    }
}
