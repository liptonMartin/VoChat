package com.lipton.vochat_client.crypto.serpent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HexFormat;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SerpentTest {
    private static final int BLOCK_SIZE = 16;
    private static final HexFormat HEX = HexFormat.of();

    @Test
    @DisplayName("Размер блока Serpent — 16 байт")
    void reportsBlockSize() {
        assertEquals(BLOCK_SIZE, new Serpent(new byte[16]).getBlockSizeBytes());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("knownVectors")
    @DisplayName("Шифрует блок по контрольному вектору NESSIE")
    void encryptsKnownVector(String name, String key, String plaintext, String ciphertext) {
        var serpent = new Serpent(HEX.parseHex(key));

        assertArrayEquals(HEX.parseHex(ciphertext), serpent.Encrypt(HEX.parseHex(plaintext)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("knownVectors")
    @DisplayName("Расшифровывает блок по контрольному вектору NESSIE")
    void decryptsKnownVector(String name, String key, String plaintext, String ciphertext) {
        var serpent = new Serpent(HEX.parseHex(key));

        assertArrayEquals(HEX.parseHex(plaintext), serpent.Decrypt(HEX.parseHex(ciphertext)));
    }

    @ParameterizedTest(name = "Ключ {0} байт")
    @ValueSource(ints = {16, 24, 32})
    @DisplayName("Decrypt(Encrypt(message)) возвращает исходный блок")
    void decryptsItsOwnCiphertext(int keySize) {
        var random = new Random(0x5EEDL);

        for (int i = 0; i < 32; i++) {
            byte[] key = new byte[keySize];
            byte[] message = new byte[BLOCK_SIZE];
            random.nextBytes(key);
            random.nextBytes(message);
            var serpent = new Serpent(key);
            byte[] expected = message.clone();

            byte[] decrypted = serpent.Decrypt(serpent.Encrypt(message));

            assertArrayEquals(expected, decrypted, "Блок №" + i);
        }
    }

    @ParameterizedTest(name = "Блок {0} байт")
    @ValueSource(ints = {0, 1, 15, 17, 32})
    @DisplayName("Отклоняет блоки неверного размера")
    void rejectsInvalidBlockSize(int size) {
        var serpent = new Serpent(new byte[16]);
        byte[] block = new byte[size];

        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> serpent.Encrypt(block)),
                () -> assertThrows(IllegalArgumentException.class, () -> serpent.Decrypt(block))
        );
    }

    @Test
    @DisplayName("Шифрование и расшифрование сохраняют входные массивы")
    void preservesInputBlocks() {
        var serpent = new Serpent(new byte[16]);
        byte[] plaintext = HEX.parseHex("00112233445566778899AABBCCDDEEFF");
        byte[] ciphertext = HEX.parseHex("563E2CF8740A27C164804560391E9B27");
        byte[] originalPlaintext = plaintext.clone();
        byte[] originalCiphertext = ciphertext.clone();

        serpent.Encrypt(plaintext);
        serpent.Decrypt(ciphertext);

        assertAll(
                () -> assertArrayEquals(originalPlaintext, plaintext),
                () -> assertArrayEquals(originalCiphertext, ciphertext)
        );
    }

    private static Stream<Arguments> knownVectors() {
        // NESSIE, Set 4, vectors 0 and 1, in the published byte order.
        // https://biham.cs.technion.ac.il/Reports/Serpent/
        return Stream.of(
                Arguments.of("128 бит, вектор 0", "000102030405060708090A0B0C0D0E0F",
                        "00112233445566778899AABBCCDDEEFF", "563E2CF8740A27C164804560391E9B27"),
                Arguments.of("128 бит, вектор 1", "2BD6459F82C5B300952C49104881FF48",
                        "EA024714AD5C4D84EA024714AD5C4D84", "92D7F8EF2C36C53409F275902F06539F"),
                Arguments.of("192 бит, вектор 0", "000102030405060708090A0B0C0D0E0F1011121314151617",
                        "00112233445566778899AABBCCDDEEFF", "6AB816C82DE53B93005008AFA2246A02"),
                Arguments.of("192 бит, вектор 1", "2BD6459F82C5B300952C49104881FF482BD6459F82C5B300",
                        "EA024714AD5C4D84EA024714AD5C4D84", "827B18C2678A239DFC5512842000E204"),
                Arguments.of("256 бит, вектор 0", "000102030405060708090A0B0C0D0E0F101112131415161718191A1B1C1D1E1F",
                        "00112233445566778899AABBCCDDEEFF", "2868B7A2D28ECD5E4FDEFAC3C4330074"),
                Arguments.of("256 бит, вектор 1", "2BD6459F82C5B300952C49104881FF482BD6459F82C5B300952C49104881FF48",
                        "EA024714AD5C4D84EA024714AD5C4D84", "3E507730776B93FDEA661235E1DD99F0")
        );
    }
}
