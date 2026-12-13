package com.lipton.vochat_client.crypto.interfaces;

public interface KeyExpansion {
    default byte[][][] expandKey3D(byte[] key) {
        throw new UnsupportedOperationException("Not implemented!");
    }

    default int[][] expandKey2D(byte[] key) {
        throw new UnsupportedOperationException("Not implemented!");
    }

    default int[] expandKey(byte[] key) {
        throw new UnsupportedOperationException("Not implemented!");
    }
}
