package com.lipton.vochat_client.crypto.configs;

import com.lipton.vochat_client.crypto.rc6.Rc6;

public final class Rc6Config implements Config {
    private final byte[] key;

    public Rc6Config(byte[] key) {
        this.key = key;
    }

    @Override
    public byte[] getKey() {
        return key.clone();
    }

    @Override
    public Rc6 createAlgorithm() {
        return new Rc6(key);
    }
}
