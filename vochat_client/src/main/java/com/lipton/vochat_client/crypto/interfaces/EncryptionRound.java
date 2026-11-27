package com.lipton.vochat_client.crypto.interfaces;

public interface EncryptionRound {
    public void DoEncrypt(byte[][] state, byte[][] roundKey);

    public void DoDecrypt(byte[][] state, byte[][] roundKey);
}
