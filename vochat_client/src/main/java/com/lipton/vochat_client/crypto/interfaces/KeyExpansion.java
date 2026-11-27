package com.lipton.vochat_client.crypto.interfaces;

public interface KeyExpansion {
    public byte[][][] ExpandKey(byte[] key);
}
