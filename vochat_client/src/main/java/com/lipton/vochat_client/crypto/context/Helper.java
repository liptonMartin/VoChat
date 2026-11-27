package com.lipton.vochat_client.crypto.context;

public class Helper {
    public static int cycleRotateLeft(int number, int distance, int k) {
        return (number << distance) | (number >> (k - distance));
    }
}
