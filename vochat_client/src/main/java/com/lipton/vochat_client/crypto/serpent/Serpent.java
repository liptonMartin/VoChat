package com.lipton.vochat_client.crypto.serpent;

import com.lipton.vochat_client.crypto.interfaces.AlgorithmRound;
import com.lipton.vochat_client.crypto.interfaces.KeyExpansion;
import com.lipton.vochat_client.crypto.interfaces.SymmetricalAlgorithm;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class Serpent implements SymmetricalAlgorithm {
    private final int BLOCK_SIZE_BYTES = 16;
    private final int ROUNDS_COUNT = 32;

    private final KeyExpansion keyExpansion = new SerpentKeyExpansion();
    private final AlgorithmRound round = new SerpentRound();

    private final int[][] roundKeys;

    public Serpent(byte[] key) {
        this.roundKeys = keyExpansion.expandKey2D(key);
    }

    @Override
    public int getBlockSizeBytes() {
        return BLOCK_SIZE_BYTES;
    }

    @Override
    public byte[] Encrypt(byte[] block) {
        checkBlockSize(block);
        var intBlock = getIntBlock(block);

        for (int i = 0; i < ROUNDS_COUNT - 1; ++i)
            round.DoEncrypt(intBlock, roundKeys[i], i);

        SerpentOperations.keyMixing(intBlock, roundKeys[31]);
        SBoxHelper.applySBox(intBlock, 7);
        SerpentOperations.keyMixing(intBlock, roundKeys[32]);

        return getByteBlock(intBlock);
    }

    @Override
    public byte[] Decrypt(byte[] block) {
        checkBlockSize(block);
        var intBlock = getIntBlock(block);

        SerpentOperations.keyMixing(intBlock, roundKeys[32]);
        SBoxHelper.applyInverseSBox(intBlock, 7);
        SerpentOperations.keyMixing(intBlock, roundKeys[31]);

        for (int i = ROUNDS_COUNT - 2; i >= 0; --i)
            round.DoDecrypt(intBlock, roundKeys[i], i);

        return getByteBlock(intBlock);
    }

    private void checkBlockSize(byte[] block) {
        if (block.length != BLOCK_SIZE_BYTES)
            throw new IllegalArgumentException(
                    String.format("Block should be 128 bits, current value (bytes): %s", block.length)
            );
    }

    private int[] getIntBlock(byte[] block) {
        var blockBuffer = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN);
        var intBlock = new int[4];
        for (int i = 0; i < 4; ++i)
            intBlock[i] = blockBuffer.getInt();

        return intBlock;
    }

    private byte[] getByteBlock(int[] block) {
        var buffer = ByteBuffer.allocate(BLOCK_SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < 4; ++i)
            buffer.putInt(block[i]);

        return buffer.array();
    }
}
