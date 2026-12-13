package com.lipton.vochat_client.crypto.serpent;

public class SerpentOperations {
    public static void keyMixing(int[] block, int[] roundKey) {
        for (int i = 0; i < 4; ++i)
            block[i] ^= roundKey[i];
    }

    public static void linearTransformation(int[] block) {
        block[0] = Helper.cycleRotateLeft(block[0], 13);
        block[2] = Helper.cycleRotateLeft(block[2], 3);

        block[1] = block[1] ^ block[0] ^ block[2];
        block[3] = block[3] ^ block[2] ^ (block[0] << 3);

        block[1] = Helper.cycleRotateLeft(block[1], 1);
        block[3] = Helper.cycleRotateLeft(block[3], 7);

        block[0] = block[0] ^ block[1] ^ block[3];
        block[2] = block[2] ^ block[3] ^ (block[1] << 7);

        block[0] = Helper.cycleRotateLeft(block[0], 5);
        block[2] = Helper.cycleRotateLeft(block[2], 22);
    }

    public static void inverseLinearTransformation(int[] block) {
        block[2] = Helper.cycleRotateRight(block[2], 22);
        block[0] = Helper.cycleRotateRight(block[0], 5);

        block[2] = block[2] ^ block[3] ^ (block[1] << 7);
        block[0] = block[0] ^ block[1] ^ block[3];

        block[3] = Helper.cycleRotateRight(block[3], 7);
        block[1] = Helper.cycleRotateRight(block[1], 1);

        block[3] = block[3] ^ block[2] ^ (block[0] << 3);
        block[1] = block[1] ^ block[0] ^ block[2];

        block[2] = Helper.cycleRotateRight(block[2], 3);
        block[0] = Helper.cycleRotateRight(block[0], 13);
    }

}
