package com.shortener.codegen;

/**
 * Strategy interface for generating short URL codes from numeric IDs.
 * Allows swapping implementations (e.g., Base62, Feistel-obfuscated Base62, hash-based).
 */
public interface CodeGenerator {

    String encode(long id);

    long decode(String code);
}
