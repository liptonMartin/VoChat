package com.lipton.vochat_client.crypto.serpent;

public class Helper {
    public static int cycleRotateLeft(int number, int distance) {
        var integerBitCount = 4 * 8;
        if (distance > integerBitCount)
            distance %= integerBitCount;
        return (number >>> (integerBitCount - distance)) | (number << distance);
    }

    public static int cycleRotateRight(int number, int distance) {
        var integerBitCount = 4 * 8;
        if (distance > integerBitCount)
            distance %= integerBitCount;
        return (number >>> distance) | (number << (integerBitCount - distance));
    }
}
