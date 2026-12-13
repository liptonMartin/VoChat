package com.lipton.vochat_client.crypto.serpent;

import com.lipton.vochat_client.crypto.interfaces.KeyExpansion;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class SerpentKeyExpansion implements KeyExpansion {
    private final int CONST = 0x9E3779B9;

    @Override
    public int[][] expandKey2D(byte[] key) {
        key = padTo256Bits(key);
        var array = new int[140];
        fillArrayFirstWords(array, ByteBuffer.wrap(key).order(ByteOrder.LITTLE_ENDIAN));
        expandKey(array);
        var words = getWordsFromArray(array);
        applySBox(words);
        return words;
    }

    private void applySBox(int[][] words) {
        for (int i = 0; i < 33; ++i) {
            var sBoxNumber = Math.floorMod(3 - i, 8);
            SBoxHelper.applySBox(words[i], sBoxNumber);
        }
    }

    private int[][] getWordsFromArray(int[] array) {
        var words = new int[33][4];
        for (int i = 0; i < 33; ++i) {
            for (int j = 0; j < 4; ++j) {
                words[i][j] = array[4 * i + j + 8];
            }
        }
        return words;
    }

    private void expandKey(int[] array) {
        for (int i = 8; i < 140; ++i) {
            var tmp = array[i - 8] ^ array[i - 5] ^ array[i - 3] ^ array[i - 1] ^ CONST ^ (i - 8);
            array[i] = Helper.cycleRotateLeft(tmp, 11);
        }
    }

    private void fillArrayFirstWords(int[] array, ByteBuffer key) {
        for (int i = 0; i < 8; ++i) {
            array[i] = key.getInt();
        }
    }

    private byte[] padTo256Bits(byte[] key) {
        if (key.length == 32)
            return key.clone();

        if (key.length != 16 && key.length != 24)
            throw new IllegalArgumentException("Key should be 128/192/256 bits");

        var newKey = new byte[32];

        System.arraycopy(key, 0, newKey, 0, key.length);
        newKey[key.length] = 1;

        return newKey;
    }

}
