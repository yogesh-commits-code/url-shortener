package com.shortener.codegen;

import org.springframework.stereotype.Component;

/**
 * Encodes non-negative 64-bit IDs into Base62 strings [0-9a-zA-Z] in O(log_62(id)) time.
 */
@Component
public class Base62CodeGenerator implements CodeGenerator {

    private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int BASE = ALPHABET.length();

    @Override
    public String encode(long id) {
        if (id < 0) {
            throw new IllegalArgumentException("ID must be non-negative, got: " + id);
        }
        if (id == 0) {
            return "0";
        }

        StringBuilder sb = new StringBuilder();
        long current = id;
        while (current > 0) {
            int remainder = (int) (current % BASE);
            sb.append(ALPHABET.charAt(remainder));
            current /= BASE;
        }
        return sb.reverse().toString();
    }

    @Override
    public long decode(String code) {
        if (code == null || code.isEmpty()) {
            throw new IllegalArgumentException("Short code must not be null or empty");
        }

        long result = 0;
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            int digit = ALPHABET.indexOf(c);
            if (digit == -1) {
                throw new IllegalArgumentException("Invalid Base62 character: " + c);
            }
            result = result * BASE + digit;
        }
        return result;
    }
}
