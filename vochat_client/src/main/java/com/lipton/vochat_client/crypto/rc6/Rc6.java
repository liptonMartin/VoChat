package com.lipton.vochat_client.crypto.rc6;

import com.lipton.vochat_client.crypto.interfaces.SymmetricalAlgorithm;

public class Rc6 implements SymmetricalAlgorithm {
    public Rc6(byte[] key) {

    }

    @Override
    public int getBlockSizeBytes() {
        return 0;
    }

    @Override
    public byte[] Encrypt(byte[] block) {
        return new byte[]{};
    }

    @Override
    public byte[] Decrypt(byte[] block) {
        return new byte[]{};
    }
}
