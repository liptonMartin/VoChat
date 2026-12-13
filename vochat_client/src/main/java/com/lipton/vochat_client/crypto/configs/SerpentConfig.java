package com.lipton.vochat_client.crypto.configs;

import com.lipton.vochat_client.crypto.serpent.Serpent;

public record SerpentConfig(byte[] key) implements Config {

    @Override
    public byte[] key() {
        return key.clone();
    }

    @Override
    public Serpent createAlgorithm() {
        return new Serpent(key);
    }
}
