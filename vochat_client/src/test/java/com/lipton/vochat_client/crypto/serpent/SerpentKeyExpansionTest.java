package com.lipton.vochat_client.crypto.serpent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SerpentKeyExpansionTest {
    private static final int[] CHECKED_KEY_INDICES = {0, 1, 4, 31, 32};

    private final SerpentKeyExpansion keyExpansion = new SerpentKeyExpansion();

    @ParameterizedTest(name = "Ключ {0} байт")
    @ValueSource(ints = {16, 24, 32})
    @DisplayName("Разворачивает ключ в 33 раундовых ключа по четыре слова")
    void expandsTo33FourWordKeys(int keySize) {
        int[][] roundKeys = keyExpansion.expandKey2D(new byte[keySize]);

        assertEquals(33, roundKeys.length);
        for (int i = 0; i < roundKeys.length; i++) {
            assertEquals(4, roundKeys[i].length, "K" + i);
        }
    }

    @ParameterizedTest(name = "Ключ {0} байт")
    @MethodSource("expectedRoundKeys")
    @DisplayName("Раундовые ключи совпадают с контрольными значениями")
    void expandsToExpectedRoundKeys(int keySize, int[][] expected) {
        int[][] roundKeys = keyExpansion.expandKey2D(sequentialKey(keySize));

        assertAll(IntStream.range(0, CHECKED_KEY_INDICES.length).mapToObj(i -> () -> {
            int roundKeyIndex = CHECKED_KEY_INDICES[i];
            assertArrayEquals(expected[i], roundKeys[roundKeyIndex], "K" + roundKeyIndex);
        }));
    }

    @ParameterizedTest(name = "Ключ {0} байт")
    @ValueSource(ints = {0, 15, 17, 23, 25, 31, 33})
    @DisplayName("Отклоняет неподдерживаемые размеры ключа")
    void rejectsInvalidKeySize(int keySize) {
        assertThrows(IllegalArgumentException.class, () -> keyExpansion.expandKey2D(new byte[keySize]));
    }

    @ParameterizedTest(name = "Ключ {0} байт")
    @ValueSource(ints = {16, 24, 32})
    @DisplayName("Развёртка сохраняет исходный ключ")
    void preservesInputKey(int keySize) {
        byte[] key = sequentialKey(keySize);
        byte[] original = key.clone();

        keyExpansion.expandKey2D(key);

        assertArrayEquals(original, key);
    }

    private static byte[] sequentialKey(int size) {
        byte[] key = new byte[size];
        for (int i = 0; i < key.length; i++) {
            key[i] = (byte) i;
        }
        return key;
    }

    private static Stream<Arguments> expectedRoundKeys() {
        // Bitslice words in K0, K1, K4, K31 and K32 order, calculated from
        // Serpent specification §4 and A.5 for the keys of NESSIE Set 4, vector 0.
        return Stream.of(
                Arguments.of(16, new int[][]{
                        {0xd9acacc1, 0xf4b57314, 0x3225025c, 0x103119d9},
                        {0x24412a37, 0x871fadf4, 0xfa36e85a, 0xbdc91675},
                        {0xc3e20434, 0x1c441182, 0xa91eb08d, 0x70aff2a8},
                        {0xeaa1ebd1, 0xf7d3a188, 0xa177196d, 0x9eced7e0},
                        {0x2ef68e15, 0x81bf779d, 0x09579117, 0xf8cb72e1}
                }),
                Arguments.of(24, new int[][]{
                        {0x6a65a828, 0x3a0c1729, 0x1870e5a1, 0x0171d4a1},
                        {0x2a388a69, 0xc5e0f92f, 0xe455a5fb, 0xc0425a64},
                        {0x52acae1c, 0x3db9e353, 0x43ba829c, 0xaeedda09},
                        {0x231748ba, 0xb1aeafdb, 0x25a6b3ff, 0xe6b33875},
                        {0xdcb17da5, 0x1222239f, 0x403b2fd4, 0x50f8452a}
                }),
                Arguments.of(32, new int[][]{
                        {0xdbacecc3, 0xa6af294c, 0x626f0016, 0x50294189},
                        {0xc8dd62aa, 0xc68cf954, 0x66124123, 0xd1857613},
                        {0x4d065c25, 0x427ce711, 0x80939b0d, 0x76345e76},
                        {0xee74fed4, 0x4397f0b6, 0xcf202ca0, 0xfe0903b7},
                        {0x3f9ee37d, 0x9ea55daa, 0x6ab39117, 0x73f9c3e3}
                })
        );
    }
}
