package com.lipton.vochat_client.crypto.rc6;

import com.lipton.vochat_client.crypto.interfaces.SymmetricalAlgorithm;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class Rc6 implements SymmetricalAlgorithm {
    private final int supportBlockSizeBytes = 16;
    private final int roundsCount = 20;

    private final Rc6KeyExpansion keyExpansion = new Rc6KeyExpansion();
    private final Rc6Round round = new Rc6Round();

    private final int[] roundKeys;

    public Rc6(byte[] key) {
        this.roundKeys = keyExpansion.expandKey(key);
    }

    @Override
    public int getBlockSizeBytes() {
        return supportBlockSizeBytes;
    }

    @Override
    public byte[] Encrypt(byte[] block) {
        checkBlockSize(block);

        var blockBuffer = ByteBuffer.wrap(block.clone()).order(ByteOrder.LITTLE_ENDIAN);

        var a = blockBuffer.getInt();
        var b = blockBuffer.getInt();
        var c = blockBuffer.getInt();
        var d = blockBuffer.getInt();

        b += roundKeys[0];
        d += roundKeys[1];

        fillBlockBuffer(blockBuffer, a, b, c, d);

        for (int i = 1; i <= roundsCount; ++i) {
            var roundKey1 = roundKeys[2 * i];
            var roundKey2 = roundKeys[2 * i + 1];
            round.DoEncrypt(blockBuffer, roundKey1, roundKey2);
        }

        a = blockBuffer.getInt();
        b = blockBuffer.getInt();
        c = blockBuffer.getInt();
        d = blockBuffer.getInt();

        a += roundKeys[2 * roundsCount + 2];
        c += roundKeys[2 * roundsCount + 3];

        fillBlockBuffer(blockBuffer, a, b, c, d);

        return blockBuffer.array();
    }

    @Override
    public byte[] Decrypt(byte[] block) {
        checkBlockSize(block);

        var blockBuffer = ByteBuffer.wrap(block.clone()).order(ByteOrder.LITTLE_ENDIAN);

        var a = blockBuffer.getInt();
        var b = blockBuffer.getInt();
        var c = blockBuffer.getInt();
        var d = blockBuffer.getInt();

        c -= roundKeys[2 * roundsCount + 3];
        a -= roundKeys[2 * roundsCount + 2];

        fillBlockBuffer(blockBuffer, a, b, c, d);

        for (int i = roundsCount; i >= 1; --i) {
            var roundKey1 = roundKeys[2 * i];
            var roundKey2 = roundKeys[2 * i + 1];

            round.DoDecrypt(blockBuffer, roundKey1, roundKey2);
        }

        a = blockBuffer.getInt();
        b = blockBuffer.getInt();
        c = blockBuffer.getInt();
        d = blockBuffer.getInt();

        b -= roundKeys[0];
        d -= roundKeys[1];

        fillBlockBuffer(blockBuffer, a, b, c, d);

        return blockBuffer.array();
    }

    private void checkBlockSize(byte[] block) {
        var blockSizeBytes = block.length;
        if (blockSizeBytes != supportBlockSizeBytes)
            throw new IllegalArgumentException(
                    String.format("Invalid block size: %s, support only %s", blockSizeBytes, supportBlockSizeBytes)
            );
    }

    private void fillBlockBuffer(ByteBuffer buffer, int a, int b, int c, int d) {
        buffer.clear();

        buffer.putInt(a);
        buffer.putInt(b);
        buffer.putInt(c);
        buffer.putInt(d);

        buffer.rewind();
    }

}
