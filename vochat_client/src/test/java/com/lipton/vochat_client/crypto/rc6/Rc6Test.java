
package com.lipton.vochat_client.crypto.rc6;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class Rc6Test {

    private static final int BLOCK_SIZE = 16;
    private static final int KEY_SIZE = 16;

    @Test
    @DisplayName("Размер блока RC6 должен составлять 16 байт")
    void shouldReturnCorrectBlockSize() {
        Rc6 rc6 = new Rc6(new byte[KEY_SIZE]);

        assertEquals(BLOCK_SIZE, rc6.getBlockSizeBytes());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rc6TestVectors")
    @DisplayName("Корректное шифрование по спецификации RC6")
    void shouldEncryptBlockCorrectly(
            String description,
            String keyHex,
            String plaintextHex,
            String ciphertextHex
    ) {
        byte[] key = hexToBytes(keyHex);
        byte[] plaintext = hexToBytes(plaintextHex);
        byte[] expected = hexToBytes(ciphertextHex);

        Rc6 rc6 = new Rc6(key);

        byte[] actual = rc6.Encrypt(plaintext);

        assertArrayEquals(expected, actual);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rc6TestVectors")
    @DisplayName("Корректное дешифрование по спецификации RC6")
    void shouldDecryptBlockCorrectly(
            String description,
            String keyHex,
            String plaintextHex,
            String ciphertextHex
    ) {
        byte[] key = hexToBytes(keyHex);
        byte[] ciphertext = hexToBytes(ciphertextHex);
        byte[] expected = hexToBytes(plaintextHex);

        Rc6 rc6 = new Rc6(key);

        byte[] actual = rc6.Decrypt(ciphertext);

        assertArrayEquals(expected, actual);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rc6TestVectors")
    @DisplayName("Дешифрование должно восстанавливать исходный блок")
    void shouldRestoreOriginalBlock(
            String description,
            String keyHex,
            String plaintextHex,
            String ciphertextHex
    ) {
        byte[] key = hexToBytes(keyHex);
        byte[] plaintext = hexToBytes(plaintextHex);
        byte[] expectedCiphertext = hexToBytes(ciphertextHex);

        Rc6 rc6 = new Rc6(key);

        byte[] encrypted = rc6.Encrypt(plaintext.clone());

        assertArrayEquals(expectedCiphertext, encrypted);

        byte[] decrypted = rc6.Decrypt(encrypted);

        assertArrayEquals(plaintext, decrypted);
    }

    @Test
    @DisplayName("Восстановление 1000 случайных блоков")
    void shouldRestoreRandomBlocks() {
        Random random = new Random(42);

        for (int i = 0; i < 1000; i++) {
            byte[] key = new byte[KEY_SIZE];
            byte[] plaintext = new byte[BLOCK_SIZE];

            random.nextBytes(key);
            random.nextBytes(plaintext);

            Rc6 rc6 = new Rc6(key);

            byte[] encrypted = rc6.Encrypt(plaintext.clone());
            byte[] decrypted = rc6.Decrypt(encrypted);

            assertArrayEquals(
                    plaintext,
                    decrypted,
                    "Ошибка на итерации " + i
            );
        }
    }

    @Test
    @DisplayName("Размер блока после шифрования должен сохраняться")
    void shouldPreserveEncryptedBlockSize() {
        Rc6 rc6 = new Rc6(new byte[KEY_SIZE]);

        byte[] plaintext = new byte[BLOCK_SIZE];

        byte[] encrypted = rc6.Encrypt(plaintext);

        assertEquals(BLOCK_SIZE, encrypted.length);
    }

    @Test
    @DisplayName("Размер блока после дешифрования должен сохраняться")
    void shouldPreserveDecryptedBlockSize() {
        Rc6 rc6 = new Rc6(new byte[KEY_SIZE]);

        byte[] ciphertext = new byte[BLOCK_SIZE];

        byte[] decrypted = rc6.Decrypt(ciphertext);

        assertEquals(BLOCK_SIZE, decrypted.length);
    }

    @ParameterizedTest(name = "Некорректный размер блока: {0}")
    @ValueSource(ints = {0, 1, 4, 8, 15, 17, 24, 32, 64})
    @DisplayName("Шифрование блока некорректного размера запрещено")
    void shouldRejectInvalidBlockSizeOnEncrypt(int blockSize) {
        Rc6 rc6 = new Rc6(new byte[KEY_SIZE]);

        byte[] block = new byte[blockSize];

        assertThrows(
                IllegalArgumentException.class,
                () -> rc6.Encrypt(block)
        );
    }

    @ParameterizedTest(name = "Некорректный размер блока: {0}")
    @ValueSource(ints = {0, 1, 4, 8, 15, 17, 24, 32, 64})
    @DisplayName("Дешифрование блока некорректного размера запрещено")
    void shouldRejectInvalidBlockSizeOnDecrypt(int blockSize) {
        Rc6 rc6 = new Rc6(new byte[KEY_SIZE]);

        byte[] block = new byte[blockSize];

        assertThrows(
                IllegalArgumentException.class,
                () -> rc6.Decrypt(block)
        );
    }

    @Test
    @DisplayName("Повторное шифрование должно давать одинаковый результат")
    void shouldEncryptDeterministically() {
        byte[] key = hexToBytes(
                "0123456789abcdef0112233445566778"
        );

        byte[] plaintext = hexToBytes(
                "02132435465768798a9bacbdcedfe0f1"
        );

        Rc6 rc6 = new Rc6(key);

        byte[] first = rc6.Encrypt(plaintext.clone()).clone();
        byte[] second = rc6.Encrypt(plaintext.clone());

        assertArrayEquals(first, second);
    }

    @Test
    @DisplayName("Повторное дешифрование должно давать одинаковый результат")
    void shouldDecryptDeterministically() {
        byte[] key = hexToBytes(
                "0123456789abcdef0112233445566778"
        );

        byte[] ciphertext = hexToBytes(
                "524e192f4715c6231f51f6367ea43f18"
        );

        Rc6 rc6 = new Rc6(key);

        byte[] first = rc6.Decrypt(ciphertext.clone()).clone();
        byte[] second = rc6.Decrypt(ciphertext.clone());

        assertArrayEquals(first, second);
    }

    @Test
    @DisplayName("Разные экземпляры с одинаковым ключом должны быть совместимы")
    void shouldRestoreBlockUsingAnotherInstance() {
        byte[] key = hexToBytes(
                "0123456789abcdef0112233445566778"
        );

        byte[] plaintext = hexToBytes(
                "02132435465768798a9bacbdcedfe0f1"
        );

        Rc6 encryptor = new Rc6(key.clone());
        Rc6 decryptor = new Rc6(key.clone());

        byte[] encrypted = encryptor.Encrypt(plaintext.clone());
        byte[] decrypted = decryptor.Decrypt(encrypted);

        assertArrayEquals(plaintext, decrypted);
    }

    @Test
    @DisplayName("Один экземпляр RC6 должен поддерживать обработку нескольких блоков")
    void shouldProcessMultipleBlocks() {
        byte[] key = hexToBytes(
                "0123456789abcdef0112233445566778"
        );

        byte[][] blocks = {
                hexToBytes("00000000000000000000000000000000"),
                hexToBytes("ffffffffffffffffffffffffffffffff"),
                hexToBytes("02132435465768798a9bacbdcedfe0f1"),
                hexToBytes("000102030405060708090a0b0c0d0e0f")
        };

        Rc6 rc6 = new Rc6(key);

        byte[][] encryptedBlocks = new byte[blocks.length][];

        for (int i = 0; i < blocks.length; i++) {
            encryptedBlocks[i] = rc6.Encrypt(blocks[i].clone()).clone();
        }

        for (int i = 0; i < blocks.length; i++) {
            byte[] decrypted = rc6.Decrypt(encryptedBlocks[i]);

            assertArrayEquals(
                    blocks[i],
                    decrypted,
                    "Ошибка при обработке блока " + i
            );
        }
    }

    private static Stream<Arguments> rc6TestVectors() {
        return Stream.of(
                // RC6-32/20/16

                Arguments.of(
                        "128-битный нулевой ключ и нулевой блок",
                        "00000000000000000000000000000000",
                        "00000000000000000000000000000000",
                        "8fc3a53656b1f778c129df4e9848a41e"
                ),

                Arguments.of(
                        "128-битный ненулевой ключ и ненулевой блок",
                        "0123456789abcdef0112233445566778",
                        "02132435465768798a9bacbdcedfe0f1",
                        "524e192f4715c6231f51f6367ea43f18"
                )
        );
    }

    private static byte[] hexToBytes(String hex) {
        byte[] result = new byte[hex.length() / 2];

        for (int i = 0; i < result.length; i++) {
            int index = i * 2;

            result[i] = (byte) Integer.parseInt(
                    hex.substring(index, index + 2),
                    16
            );
        }

        return result;
    }
}
