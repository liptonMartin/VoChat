package com.lipton.vochat_client.crypto.configs;

import com.lipton.vochat_client.crypto.rc6.Rc6;

public record Rc6Config(byte[] key) implements Config {

    @Override
    public byte[] key() {
        return key.clone();
    }

    @Override
    public Rc6 createAlgorithm() {
        return new Rc6(key);
    }
}
