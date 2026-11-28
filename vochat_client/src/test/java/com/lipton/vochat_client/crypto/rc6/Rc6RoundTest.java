
package com.lipton.vochat_client.crypto.rc6;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class Rc6RoundTest {

    private final Rc6Round round = new Rc6Round();

    private static final int BLOCK_SIZE = 16;

    @Test
    @DisplayName("Корректное шифрование нулевого блока")
    void shouldEncryptZeroBlockCorrectly() {
        ByteBuffer block = createBlock(0, 0, 0, 0);

        round.DoEncrypt(block, 0, 0);

        int[] expected = {0, 0, 0, 0};

        assertArrayEquals(expected, readBlock(block));
    }

    @Test
    @DisplayName("Корректное дешифрование нулевого блока")
    void shouldDecryptZeroBlockCorrectly() {
        ByteBuffer block = createBlock(0, 0, 0, 0);

        round.DoDecrypt(block, 0, 0);

        int[] expected = {0, 0, 0, 0};

        assertArrayEquals(expected, readBlock(block));
    }

    @Test
    @DisplayName("Корректное применение раундовых ключей при шифровании")
    void shouldApplyEncryptionRoundKeysCorrectly() {
        ByteBuffer block = createBlock(0, 0, 0, 0);

        round.DoEncrypt(block, 0x12345678, 0xABCDEF01);

        int[] expected = {
                0x00000000,
                0xABCDEF01,
                0x00000000,
                0x12345678
        };

        assertArrayEquals(expected, readBlock(block));
    }

    @Test
    @DisplayName("Корректное применение раундовых ключей при дешифровании")
    void shouldApplyDecryptionRoundKeysCorrectly() {
        ByteBuffer block = createBlock(
                0x00000000,
                0xABCDEF01,
                0x00000000,
                0x12345678
        );

        round.DoDecrypt(block, 0x12345678, 0xABCDEF01);

        int[] expected = {0, 0, 0, 0};

        assertArrayEquals(expected, readBlock(block));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("roundTestVectors")
    @DisplayName("Корректное шифрование одного раунда RC6")
    void shouldEncryptRoundCorrectly(
            String description,
            int[] plaintext,
            int roundKey1,
            int roundKey2,
            int[] ciphertext
    ) {
        ByteBuffer block = createBlock(plaintext);

        round.DoEncrypt(block, roundKey1, roundKey2);

        assertArrayEquals(ciphertext, readBlock(block));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("roundTestVectors")
    @DisplayName("Корректное дешифрование одного раунда RC6")
    void shouldDecryptRoundCorrectly(
            String description,
            int[] plaintext,
            int roundKey1,
            int roundKey2,
            int[] ciphertext
    ) {
        ByteBuffer block = createBlock(ciphertext);

        round.DoDecrypt(block, roundKey1, roundKey2);

        assertArrayEquals(plaintext, readBlock(block));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("roundTestVectors")
    @DisplayName("Дешифрование должно восстанавливать исходный блок")
    void shouldRestoreOriginalBlock(
            String description,
            int[] plaintext,
            int roundKey1,
            int roundKey2,
            int[] ciphertext
    ) {
        ByteBuffer block = createBlock(plaintext);

        round.DoEncrypt(block, roundKey1, roundKey2);

        assertArrayEquals(ciphertext, readBlock(block));

        block.rewind();

        round.DoDecrypt(block, roundKey1, roundKey2);

        assertArrayEquals(plaintext, readBlock(block));
    }

    @Test
    @DisplayName("Должны восстанавливаться 1000 случайных блоков")
    void shouldRestoreRandomBlocks() {
        Random random = new Random(42);

        for (int i = 0; i < 1000; i++) {
            int[] plaintext = {
                    random.nextInt(),
                    random.nextInt(),
                    random.nextInt(),
                    random.nextInt()
            };

            int roundKey1 = random.nextInt();
            int roundKey2 = random.nextInt();

            ByteBuffer block = createBlock(plaintext);

            round.DoEncrypt(block, roundKey1, roundKey2);

            block.rewind();

            round.DoDecrypt(block, roundKey1, roundKey2);

            assertArrayEquals(
                    plaintext,
                    readBlock(block),
                    "Ошибка на итерации " + i
            );
        }
    }

    private static Stream<Arguments> roundTestVectors() {
        return Stream.of(
                Arguments.of(
                        "Небольшие значения и нулевые ключи",
                        new int[]{
                                0x00000001, 0x00000002,
                                0x00000003, 0x00000004
                        },
                        0x00000000,
                        0x00000000,
                        new int[]{
                                0x00000002, 0x00000483,
                                0x00000004, 0x00000141
                        }
                ),

                Arguments.of(
                        "Произвольный блок с различными ключами",
                        new int[]{
                                0x12345678, 0x9ABCDEF0,
                                0xDEADBEEF, 0x10203040
                        },
                        0x11223344,
                        0x55667788,
                        new int[]{
                                0x9ABCDEF0, 0x0C4E0C2F,
                                0x10203040, 0xE16A9B56
                        }
                ),

                Arguments.of(
                        "Блок и ключи из единичных битов",
                        new int[]{
                                0xFFFFFFFF, 0xFFFFFFFF,
                                0xFFFFFFFF, 0xFFFFFFFF
                        },
                        0xFFFFFFFF,
                        0xFFFFFFFF,
                        new int[]{
                                0xFFFFFFFF, 0xFFFFFFDE,
                                0xFFFFFFFF, 0xFFFFFFDE
                        }
                ),

                Arguments.of(
                        "Переполнение при сложении",
                        new int[]{
                                0xFFFFFFFF, 0x00000000,
                                0x7FFFFFFF, 0x00000000
                        },
                        0x00000001,
                        0x00000001,
                        new int[]{
                                0x00000000, 0x80000000,
                                0x00000000, 0x00000000
                        }
                ),

                Arguments.of(
                        "Минимальное и максимальное значения int",
                        new int[]{
                                0x00000000, 0x80000000,
                                0x00000000, 0x7FFFFFFF
                        },
                        0x00000000,
                        0x00000000,
                        new int[]{
                                0x80000000, 0x00300000,
                                0x7FFFFFFF, 0x00100000
                        }
                )
        );
    }

    private static ByteBuffer createBlock(int... words) {
        ByteBuffer block = ByteBuffer
                .allocate(BLOCK_SIZE)
                .order(ByteOrder.LITTLE_ENDIAN);

        for (int word : words) {
            block.putInt(word);
        }

        block.flip();

        return block;
    }

    private static int[] readBlock(ByteBuffer block) {
        ByteBuffer copy = block.duplicate()
                .order(block.order());

        copy.rewind();

        return new int[]{
                copy.getInt(),
                copy.getInt(),
                copy.getInt(),
                copy.getInt()
        };
    }
}
