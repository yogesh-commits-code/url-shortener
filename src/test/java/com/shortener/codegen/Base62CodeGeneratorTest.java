package com.shortener.codegen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Base62CodeGeneratorTest {

    private final Base62CodeGenerator generator = new Base62CodeGenerator();

    @Test
    void encodeZeroReturnsZero() {
        assertEquals("0", generator.encode(0));
    }

    @Test
    void encodeAndDecodeRoundTrip() {
        long[] ids = {1L, 61L, 62L, 12345L, 999_999_999L, Long.MAX_VALUE};
        for (long id : ids) {
            String code = generator.encode(id);
            assertEquals(id, generator.decode(code), "Failed round-trip for id=" + id);
        }
    }

    @Test
    void encodeNegativeIdThrows() {
        assertThrows(IllegalArgumentException.class, () -> generator.encode(-1));
    }

    @Test
    void decodeInvalidCharacterThrows() {
        assertThrows(IllegalArgumentException.class, () -> generator.decode("abc$123"));
    }

    @Test
    void decodeNullOrEmptyThrows() {
        assertThrows(IllegalArgumentException.class, () -> generator.decode(null));
        assertThrows(IllegalArgumentException.class, () -> generator.decode(""));
    }
}
