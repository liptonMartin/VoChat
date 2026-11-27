package com.lipton.vochat_client.crypto.rc6;


import com.lipton.vochat_client.crypto.interfaces.KeyExpansion;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class Rc6KeyExpansion implements KeyExpansion {
    private final int supportKeyBytes = 16;
    private final int roundsCount = 20;

    private final int wordBytesSize = 4;
    private final int wordBitsSize = wordBytesSize * 8;

    private final int roundKeysCount = roundsCount * 2 + 4;
    private final int countWords = supportKeyBytes / wordBytesSize;

    private final int constP = 0xB7E15163;
    private final int constQ = 0x9E3779B9;

    @Override
    public int[] expandKey(byte[] key) {
        var keyBytes = key.length;
        var keyBits = keyBytes * 8;

        checkKeySize(keyBytes);
        var keyBuffer = ByteBuffer.wrap(key).order(ByteOrder.LITTLE_ENDIAN);

        var arrayL = generateArrayL(keyBuffer);
        var arrayS = generateArrayS();

        return generateRoundKeys(arrayL, arrayS);
    }

    private int[] generateRoundKeys(int[] arrayL, int[] arrayS) {
        int a = 0, b = 0, i = 0, j = 0;

        var countIteration = 3 * Math.max(countWords, roundKeysCount);
        for (int iteration = 0; iteration < countIteration; ++iteration) {
            a = Integer.rotateLeft(arrayS[i] + a + b, 3);
            b = Integer.rotateLeft(arrayL[j] + a + b, a + b);

            arrayS[i] = a;
            arrayL[j] = b;

            i = (i + 1) % roundKeysCount;
            j = (j + 1) % countWords;
        }

        return arrayS;
    }

    private int[] generateArrayL(ByteBuffer key) {
        var arrayL = new int[countWords];
        for (int wordIndex = 0; wordIndex < countWords; ++wordIndex)
            arrayL[wordIndex] = key.getInt();

        return arrayL;
    }

    private int[] generateArrayS() {
        var arrayS = new int[roundKeysCount];
        arrayS[0] = constP;

        for (int i = 1; i < roundKeysCount; ++i) {
            arrayS[i] = arrayS[i - 1] + constQ;
        }

        return arrayS;
    }

    private void checkKeySize(int keyBytes) {
        if (keyBytes != supportKeyBytes)
            throw new IllegalArgumentException(
                    String.format("Invalid key size: %s, support only %s", keyBytes, supportKeyBytes)
            );
    }


}
