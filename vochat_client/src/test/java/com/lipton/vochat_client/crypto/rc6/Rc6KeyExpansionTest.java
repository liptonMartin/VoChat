package com.lipton.vochat_client.crypto.rc6;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class Rc6KeyExpansionTest {

    private final Rc6KeyExpansion keyExpansion =
            new Rc6KeyExpansion();

    private static final int KEY_SIZE = 16;
    private static final int ROUND_KEYS_COUNT = 44;

    private static final byte[] TEST_KEY = {
            0x01, 0x23, 0x45, 0x67,
            (byte) 0x89, (byte) 0xAB,
            (byte) 0xCD, (byte) 0xEF,
            0x01, 0x12, 0x23, 0x34,
            0x45, 0x56, 0x67, 0x78
    };

    @Test
    @DisplayName("Ключ длиной 16 байт должен приниматься")
    void shouldAcceptValidKey() {
        assertDoesNotThrow(
                () -> keyExpansion.expandKey(new byte[KEY_SIZE])
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 4, 8, 15, 17, 24, 32, 64, 255})
    @DisplayName("Ключи неправильной длины должны отклоняться")
    void shouldRejectInvalidKeySize(int keySize) {
        byte[] key = new byte[keySize];

        assertThrows(
                IllegalArgumentException.class,
                () -> keyExpansion.expandKey(key)
        );
    }

    @Test
    @DisplayName("Должно генерироваться 44 раундовых ключа")
    void shouldGenerate44RoundKeys() {
        int[] roundKeys =
                keyExpansion.expandKey(new byte[KEY_SIZE]);

        assertNotNull(roundKeys);
        assertEquals(ROUND_KEYS_COUNT, roundKeys.length);
    }

    @Test
    @DisplayName("Корректное расширение нулевого ключа")
    void shouldExpandZeroKeyCorrectly() {
        byte[] key = new byte[KEY_SIZE];

        int[] expected = {
                0x2A66311C, 0x9B17852D, 0x8108B207, 0x39D14185,
                0x9C64DF5F, 0x4BED6BCD, 0xB1D88726, 0x4E6EE8C6,
                0x66F7FA9C, 0x429C2724, 0xC955B6BF, 0x9306E49A,
                0x75524DD9, 0x56F4DA3C, 0x5EC06B9B, 0xABBC779B,
                0x15EE39A1, 0x66E7755F, 0x0025068D, 0x7CB6D760,
                0xA6B4A4BE, 0x11B98FB8, 0x512B019F, 0x5A199FCE,
                0xBD468F9E, 0x1DB66D3A, 0x61B5D390, 0x84BFED42,
                0x8690AEE8, 0x774B9EE5, 0x9FD534B1, 0x848939E0,
                0x62A03756, 0xFD977349, 0x59ABCDCA, 0xC8AF1E91,
                0x8E6D2107, 0x359B2C7D, 0x63018004, 0xC7B27AE3,
                0x55FCC1B3, 0xC5BD8DB7, 0x05B4016A, 0x4B38AC83
        };

        int[] actual = keyExpansion.expandKey(key);

        assertArrayEquals(expected, actual);
    }

    @Test
    @DisplayName("Корректное расширение ненулевого ключа")
    void shouldExpandNonZeroKeyCorrectly() {
        int[] expected = {
                0x05479D38, 0xE4A3E582, 0xFBCC7A4B, 0xE878FAA4,
                0x8ED14980, 0x5F5873FD, 0xAEC05AE6, 0xAAFFFE1D,
                0x6BF8B7E3, 0x64E27682, 0x23C4D46F, 0xDA521C4B,
                0x662B9392, 0xC51AE971, 0xBE84587A, 0x473C1481,
                0xAB246684, 0xB9770047, 0x98327B6A, 0x529BE229,
                0xB992809A, 0x79C1FA56, 0x617CD18D, 0x1BCB9A08,
                0x8BABBBB3, 0x0DD061BD, 0x8C1EC8A2, 0x20F286D0,
                0xFAF8EFF4, 0x46B87C92, 0xC5096B01, 0xDBDCC9B0,
                0xD1B212B4, 0xDD0F3D38, 0x27C02DF3, 0x0FB21526,
                0x46E0FAA6, 0xE9D9748F, 0xE274FDCC, 0x09AE3F8E,
                0x95F85E40, 0xA9F90A40, 0xF0E51469, 0x45F060D1
        };

        int[] actual = keyExpansion.expandKey(TEST_KEY.clone());

        assertArrayEquals(expected, actual);
    }

    @Test
    @DisplayName("Расширение ключа должно быть детерминированным")
    void shouldBeDeterministic() {
        int[] first = keyExpansion.expandKey(TEST_KEY.clone());
        int[] second = keyExpansion.expandKey(TEST_KEY.clone());

        assertArrayEquals(first, second);
    }

    @Test
    @DisplayName("Разные ключи должны давать разные результаты")
    void shouldProduceDifferentRoundKeysForDifferentKeys() {
        byte[] firstKey = new byte[KEY_SIZE];
        byte[] secondKey = firstKey.clone();

        secondKey[15] = 1;

        int[] first = keyExpansion.expandKey(firstKey);
        int[] second = keyExpansion.expandKey(secondKey);

        assertFalse(Arrays.equals(first, second));
    }

    @Test
    @DisplayName("Исходный ключ не должен изменяться")
    void shouldNotModifyInputKey() {
        byte[] key = TEST_KEY.clone();
        byte[] original = key.clone();

        keyExpansion.expandKey(key);

        assertArrayEquals(original, key);
    }

    @Test
    @DisplayName("Результаты разных вызовов должны быть независимыми")
    void shouldReturnIndependentArrays() {
        int[] first = keyExpansion.expandKey(TEST_KEY.clone());
        int[] second = keyExpansion.expandKey(TEST_KEY.clone());

        assertNotSame(first, second);

        int originalValue = second[0];

        first[0] ^= 1;

        assertEquals(originalValue, second[0]);
    }

    @ParameterizedTest
    @ValueSource(ints = {
            0, 1, 2, 3, 4, 5, 6, 7,
            8, 9, 10, 11, 12, 13, 14, 15
    })
    @DisplayName("Каждый байт исходного ключа влияет на результат")
    void shouldUseEveryKeyByte(int byteIndex) {
        byte[] original = new byte[KEY_SIZE];
        byte[] modified = original.clone();

        modified[byteIndex] = 1;

        int[] first = keyExpansion.expandKey(original);
        int[] second = keyExpansion.expandKey(modified);

        assertFalse(
                Arrays.equals(first, second),
                "Ignored key byte at index " + byteIndex
        );
    }
}
