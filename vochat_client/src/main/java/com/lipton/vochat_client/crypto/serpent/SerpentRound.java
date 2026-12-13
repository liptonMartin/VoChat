package com.lipton.vochat_client.crypto.serpent;

import com.lipton.vochat_client.crypto.interfaces.AlgorithmRound;

public class SerpentRound implements AlgorithmRound {
    @Override
    public void DoEncrypt(int[] block, int[] roundKey, int roundNumber) {
        SerpentOperations.keyMixing(block, roundKey);
        SBoxHelper.applySBox(block, roundNumber % 8);
        SerpentOperations.linearTransformation(block);
    }

    @Override
    public void DoDecrypt(int[] block, int[] roundKey, int roundNumber) {
        SerpentOperations.inverseLinearTransformation(block);
        SBoxHelper.applyInverseSBox(block, roundNumber % 8);
        SerpentOperations.keyMixing(block, roundKey);
    }
}
