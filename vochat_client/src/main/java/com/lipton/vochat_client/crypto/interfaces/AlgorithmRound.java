package com.lipton.vochat_client.crypto.interfaces;

import java.nio.ByteBuffer;

public interface AlgorithmRound {
    default void DoEncrypt(int[] block, int[] roundKey, int roundNumber) {
        throw new UnsupportedOperationException("Not implemented!");
    }

    default void DoDecrypt(int[] block, int[] roundKey, int roundNumber) {
        throw new UnsupportedOperationException("Not implemented!");
    }

    default void DoEncrypt(ByteBuffer block, int roundKey1, int roundKey2) {
        throw new UnsupportedOperationException("Not implemented!");
    }

    default void DoDecrypt(ByteBuffer block, int roundKey, int roundKey2) {
        throw new UnsupportedOperationException("Not implemented!");
    }
}
