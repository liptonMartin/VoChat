package com.lipton.vochat_client.crypto.configs;

import com.lipton.vochat_client.crypto.interfaces.SymmetricalAlgorithm;

public sealed interface Config permits Rc6Config {
    byte[] getKey();

    SymmetricalAlgorithm createAlgorithm();
}
