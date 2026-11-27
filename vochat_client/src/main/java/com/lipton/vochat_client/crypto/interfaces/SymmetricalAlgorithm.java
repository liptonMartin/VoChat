package com.lipton.vochat_client.crypto.interfaces;

public interface SymmetricalAlgorithm {
    public int getBlockSizeBytes();

    public byte[] Encrypt(byte[] block);

    public byte[] Decrypt(byte[] block);
}
