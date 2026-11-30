package com.lipton.vochat_client.handles;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.crypto.diffiehellman.PrimitiveRootOfUnityGenerator;
import com.lipton.vochat_client.dto.CreateRoomDto;

import java.math.BigInteger;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class ChatHandle {
    private final VoChatClient client;

    private final Random random = new Random();
    private final int numBits = 512;

    public ChatHandle(VoChatClient client) {
        this.client = client;
    }

    public CompletableFuture<CreateRoomDto> createRoom(String jwtToken, UUID partnerId) throws JsonProcessingException {
        var mod = BigInteger.probablePrime(numBits, random);
        var number = new BigInteger(numBits, random);
        var root = PrimitiveRootOfUnityGenerator.generateFirst(mod, true);

        var powNumber = root.modPow(number, mod);

        return client.createRoomAsync(jwtToken, partnerId, powNumber, root, mod);
    }
}
