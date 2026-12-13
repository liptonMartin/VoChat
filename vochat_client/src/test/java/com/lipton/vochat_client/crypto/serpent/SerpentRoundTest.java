package com.lipton.vochat_client.crypto.serpent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class SerpentRoundTest {
    private final SerpentRound round = new SerpentRound();

    @ParameterizedTest(name = "Раунд {0}")
    @MethodSource("roundVectors")
    @DisplayName("Прямой раунд даёт контрольные слова состояния")
    void encryptsRound(int index, int[] before, int[] roundKey, int[] after) {
        int[] block = before.clone();

        round.DoEncrypt(block, roundKey, index);

        assertArrayEquals(after, block);
    }

    @ParameterizedTest(name = "Раунд {0}")
    @MethodSource("roundVectors")
    @DisplayName("Обратный раунд восстанавливает контрольные слова состояния")
    void decryptsRound(int index, int[] before, int[] roundKey, int[] after) {
        int[] block = after.clone();

        round.DoDecrypt(block, roundKey, index);

        assertArrayEquals(before, block);
    }

    @Test
    @DisplayName("Линейное преобразование и его обращение совпадают с контрольным примером")
    void appliesLinearTransformationInBothDirections() {
        int[] before = {0x89abcdef, 0xfedcba98, 0x76543210, 0x80000001};
        int[] after = {0xa61a42d6, 0x6b81b65c, 0xff355d8a, 0xa70c957f};
        int[] forward = before.clone();
        int[] inverse = after.clone();

        SerpentOperations.linearTransformation(forward);
        SerpentOperations.inverseLinearTransformation(inverse);

        assertAll(
                () -> assertArrayEquals(after, forward, "Прямое преобразование"),
                () -> assertArrayEquals(before, inverse, "Обратное преобразование")
        );
    }

    @ParameterizedTest(name = "S{0}")
    @MethodSource("sBoxVectors")
    @DisplayName("Прямой и обратный S-блоки совпадают с таблицами спецификации")
    void appliesSBoxInBothDirections(int index, int[] substituted) {
        // Bit positions 0–15 encode nibbles 0–F. Positions 16–31 encode F–0.
        int[] input = {0x5555aaaa, 0x3333cccc, 0x0f0ff0f0, 0x00ffff00};
        int[] forward = input.clone();
        int[] inverse = substituted.clone();

        SBoxHelper.applySBox(forward, index);
        SBoxHelper.applyInverseSBox(inverse, index);

        assertAll(
                () -> assertArrayEquals(substituted, forward, "Прямой S-блок"),
                () -> assertArrayEquals(input, inverse, "Обратный S-блок")
        );
    }

    private static Stream<Arguments> roundVectors() {
        // B_i, K_i and B_(i+1) from specification §3–4 and A.5,
        // using the Serpent-128 NESSIE Set 4, vector 0 inputs.
        return Stream.of(
                Arguments.of(0,
                        new int[]{0x33221100, 0x77665544, 0xbbaa9988, 0xffeeddcc},
                        new int[]{0xd9acacc1, 0xf4b57314, 0x3225025c, 0x103119d9},
                        new int[]{0x5873d3d7, 0x29fadfca, 0x97db22e5, 0xb776af70}),
                Arguments.of(7,
                        new int[]{0xee962b38, 0xdc11310a, 0x9f0d0689, 0xe8f76ca3},
                        new int[]{0x485696ef, 0x2a611116, 0xc9d2d319, 0xf078c0f2},
                        new int[]{0xa79a94f5, 0xfe6fca7a, 0xbe155c48, 0xa3965d20}),
                Arguments.of(8,
                        new int[]{0xa79a94f5, 0xfe6fca7a, 0xbe155c48, 0xa3965d20},
                        new int[]{0xffed7325, 0x7b8ddcfd, 0x3d916fe4, 0x6e42d2dd},
                        new int[]{0xde395598, 0x21844d8e, 0xb3c5f652, 0xb57a5a15}),
                Arguments.of(30,
                        new int[]{0x5b15cc9a, 0x8749e18c, 0x3dbfad3f, 0x818c8775},
                        new int[]{0x38e87315, 0xd9370012, 0x57335561, 0x4bc3abda},
                        new int[]{0xca0c847d, 0xbee4ce76, 0x37bd384f, 0x21048a5b})
        );
    }

    private static Stream<Arguments> sBoxVectors() {
        // Serpent specification A.5.
        return Stream.of(
                Arguments.of(0, new int[]{0xb34a52cd, 0xad9819b5, 0x26e99764, 0x69c3c396}),
                Arguments.of(1, new int[]{0x9ac66359, 0xb16a568d, 0xd22db44b, 0xc9742e93}),
                Arguments.of(2, new int[]{0x39c6639c, 0x6b25a4d6, 0x65b24da6, 0x97a425e9}),
                Arguments.of(3, new int[]{0x65c663a6, 0x632db4c6, 0x4a97e952, 0x7c89913e}),
                Arguments.of(4, new int[]{0xd24bd24b, 0x539669ca, 0x4967e692, 0x6a1db856}),
                Arguments.of(5, new int[]{0xd24bd24b, 0xb466662d, 0xc92e7493, 0x97381ce9}),
                Arguments.of(6, new int[]{0x917c3e89, 0xc39669c3, 0xb698196d, 0x29da5b94}),
                Arguments.of(7, new int[]{0xe18e7187, 0x2b95a9d4, 0x68e3c716, 0x6d381cb6})
        );
    }
}
