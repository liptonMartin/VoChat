package com.lipton.vochat_client.crypto.context;

import com.lipton.vochat_client.crypto.configs.Config;
import com.lipton.vochat_client.crypto.interfaces.SymmetricalAlgorithm;
import com.lipton.vochat_client.crypto.models.EncryptMode;
import com.lipton.vochat_client.crypto.models.PaddingMode;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public class CryptoContext {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] key;
    private final SymmetricalAlgorithm algorithm;
    private final EncryptMode encryptMode;
    private final PaddingMode paddingMode;

    private final int blockSizeBytes;

    public CryptoContext(
            Config config,
            EncryptMode encryptMode,
            PaddingMode paddingMode
    ) {
        if (config.key() == null || config.key().length == 0)
            throw new IllegalArgumentException("Key cannot be null or empty");

        if (encryptMode == null)
            throw new IllegalArgumentException("Encryption mode cannot be null");

        if (paddingMode == null)
            throw new IllegalArgumentException("Padding mode cannot be null");

        this.key = config.key();
        this.encryptMode = encryptMode;
        this.paddingMode = paddingMode;

        this.algorithm = config.createAlgorithm();
        this.blockSizeBytes = this.algorithm.getBlockSizeBytes();

        if (blockSizeBytes <= 0 || blockSizeBytes > 255)
            throw new IllegalArgumentException("Invalid algorithm block size");
    }

    public byte[] newInitializationVector() {
        if (encryptMode == EncryptMode.ECB) {
            return null;
        }
        var iv = new byte[blockSizeBytes];
        RANDOM.nextBytes(iv);
        return iv;
    }

    private void validateInitializationVector(byte[] initializationVector) {
        if (encryptMode != EncryptMode.ECB
                && (initializationVector == null || initializationVector.length != blockSizeBytes)) {
            throw new IllegalArgumentException("Initialization vector length must equal block size");
        }
    }

    public CompletableFuture<byte[]> encryptAsync(byte[] data, byte[] initializationVector) {
        if (data == null)
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Data cannot be null")
            );

        var iv = initializationVector == null ? null : initializationVector.clone();
        return CompletableFuture.supplyAsync(() -> encrypt(data, iv));
    }

    public CompletableFuture<byte[]> decryptAsync(byte[] data, byte[] initializationVector) {
        if (data == null)
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Data cannot be null")
            );

        var iv = initializationVector == null ? null : initializationVector.clone();
        return CompletableFuture.supplyAsync(() -> decrypt(data, iv));
    }

    public CompletableFuture<Void> encryptFileAsync(
            Path inputPath,
            Path outputPath,
            int chunkSizeBytes,
            byte[] initializationVector
    ) {
        var iv = initializationVector == null ? null : initializationVector.clone();
        return CompletableFuture.runAsync(() -> {
            try {
                processFile(inputPath, outputPath, chunkSizeBytes, true, iv);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        });
    }

    public CompletableFuture<Void> decryptFileAsync(
            Path inputPath,
            Path outputPath,
            int chunkSizeBytes,
            byte[] initializationVector
    ) {
        var iv = initializationVector == null ? null : initializationVector.clone();
        return CompletableFuture.runAsync(() -> {
            try {
                processFile(inputPath, outputPath, chunkSizeBytes, false, iv);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        });
    }

    private void processFile(
            Path inputPath,
            Path outputPath,
            int chunkSizeBytes,
            boolean encrypt,
            byte[] initializationVector
    ) throws IOException {
        if (inputPath == null || outputPath == null)
            throw new IllegalArgumentException("File path cannot be null");

        if (chunkSizeBytes <= 0)
            throw new IllegalArgumentException("Chunk size must be positive");

        var processor = new StreamProcessor(
                algorithm,
                encryptMode,
                initializationVector
        );

        try (
                var input = new BufferedInputStream(
                        Files.newInputStream(inputPath),
                        chunkSizeBytes
                );
                var output = new BufferedOutputStream(
                        Files.newOutputStream(outputPath),
                        chunkSizeBytes
                )
        ) {
            if (encrypt) {
                processFileEncryption(input, output, processor);
            } else {
                processFileDecryption(input, output, processor);
            }
        }
    }

    private void processFileEncryption(
            BufferedInputStream input,
            BufferedOutputStream output,
            StreamProcessor processor
    ) throws IOException {
        while (true) {
            var block = input.readNBytes(blockSizeBytes);

            if (block.length == 0)
                break;

            if (block.length < blockSizeBytes) {
                var paddedBlock = Padding.addPadding(
                        block,
                        blockSizeBytes,
                        paddingMode
                );

                if (paddedBlock.length > 0) {
                    var encryptedBlock = processor.processBlock(paddedBlock, true);
                    output.write(encryptedBlock);
                }

                return;
            }

            var encryptedBlock = processor.processBlock(block, true);
            output.write(encryptedBlock);
        }

        var finalBlock = Padding.addPadding(
                new byte[0],
                blockSizeBytes,
                paddingMode
        );

        if (finalBlock.length > 0) {
            var encryptedBlock = processor.processBlock(finalBlock, true);
            output.write(encryptedBlock);
        }
    }

    private void processFileDecryption(
            BufferedInputStream input,
            BufferedOutputStream output,
            StreamProcessor processor
    ) throws IOException {
        byte[] lastDecryptedBlock = null;

        while (true) {
            var encryptedBlock = input.readNBytes(blockSizeBytes);

            if (encryptedBlock.length == 0)
                break;

            if (encryptedBlock.length != blockSizeBytes)
                throw new IllegalArgumentException("Invalid encrypted file length");

            if (lastDecryptedBlock != null)
                output.write(lastDecryptedBlock);

            lastDecryptedBlock = processor.processBlock(encryptedBlock, false);
        }

        if (lastDecryptedBlock == null) {
            if (paddingMode != PaddingMode.ZEROS)
                throw new IllegalArgumentException("Encrypted file is empty");

            return;
        }

        var unpaddedBlock = Padding.removePadding(
                lastDecryptedBlock,
                blockSizeBytes,
                paddingMode
        );

        output.write(unpaddedBlock);
    }

    private byte[] encrypt(byte[] data, byte[] initializationVector) {
        validateInitializationVector(initializationVector);
        var paddedData = Padding.addPadding(data, blockSizeBytes, paddingMode);
        var countBlocks = paddedData.length / blockSizeBytes;

        if (countBlocks == 0)
            return new byte[0];

        return switch (encryptMode) {
            case ECB -> encryptEcb(paddedData, countBlocks);
            case CBC -> encryptCbc(paddedData, countBlocks, initializationVector);
            case PCBC -> encryptPcbc(paddedData, countBlocks, initializationVector);
            case CFB -> encryptCfb(paddedData, countBlocks, initializationVector);
            case OFB -> encryptOfb(paddedData, countBlocks, initializationVector);
            case CTR -> encryptCounterMode(paddedData, countBlocks, false, initializationVector);
            case RANDOM_DELTA -> encryptCounterMode(paddedData, countBlocks, true, initializationVector);
            default -> throw new UnsupportedOperationException(
                    "Encryption mode is not implemented yet: " + encryptMode
            );
        };
    }

    private byte[] decrypt(byte[] data, byte[] initializationVector) {
        validateInitializationVector(initializationVector);
        if (data.length == 0 || data.length % blockSizeBytes != 0)
            throw new IllegalArgumentException("Invalid encrypted data length");

        var countBlocks = data.length / blockSizeBytes;

        var decryptedData = switch (encryptMode) {
            case ECB -> decryptEcb(data, countBlocks);
            case CBC -> decryptCbc(data, countBlocks, initializationVector);
            case PCBC -> decryptPcbc(data, countBlocks, initializationVector);
            case CFB -> decryptCfb(data, countBlocks, initializationVector);
            case OFB -> decryptOfb(data, countBlocks, initializationVector);
            case CTR -> encryptCounterMode(data, countBlocks, false, initializationVector);
            case RANDOM_DELTA -> encryptCounterMode(data, countBlocks, true, initializationVector);
            default -> throw new UnsupportedOperationException(
                    "Decryption mode is not implemented yet: " + encryptMode
            );
        };

        return Padding.removePadding(decryptedData, blockSizeBytes, paddingMode);
    }

    private byte[] encryptEcb(byte[] data, int countBlocks) {
        var result = new byte[data.length];

        var tasks = new CompletableFuture<?>[countBlocks];

        for (int i = 0; i < countBlocks; ++i) {
            var blockNumber = i;
            tasks[i] = CompletableFuture.runAsync(() -> {
                var block = getBlock(data, blockNumber);
                var encryptedBlock = algorithm.Encrypt(block);

                validateBlock(encryptedBlock);

                System.arraycopy(
                        encryptedBlock, 0,
                        result, blockNumber * blockSizeBytes,
                        blockSizeBytes
                );
            });
        }

        CompletableFuture.allOf(tasks).join();

        return result;
    }

    private byte[] decryptEcb(byte[] data, int countBlocks) {
        var result = new byte[data.length];

        var tasks = new CompletableFuture<?>[countBlocks];

        for (int i = 0; i < countBlocks; ++i) {
            var blockNumber = i;
            tasks[i] = CompletableFuture.runAsync(() -> {
                var block = getBlock(data, blockNumber);
                var decryptedBlock = algorithm.Decrypt(block);

                validateBlock(decryptedBlock);

                System.arraycopy(
                        decryptedBlock, 0,
                        result, blockNumber * blockSizeBytes,
                        blockSizeBytes
                );
            });
        }

        CompletableFuture.allOf(tasks).join();

        return result;
    }

    private byte[] encryptCbc(byte[] data, int countBlocks, byte[] initializationVector) {
        var result = new byte[data.length];

        var previousBlock = initializationVector.clone();

        for (int i = 0; i < countBlocks; ++i) {
            var block = getBlock(data, i);
            var gamma = xor(block, previousBlock);
            var encryptedBlock = algorithm.Encrypt(gamma);

            validateBlock(encryptedBlock);

            System.arraycopy(
                    encryptedBlock, 0,
                    result, i * blockSizeBytes,
                    blockSizeBytes
            );

            previousBlock = encryptedBlock;
        }

        return result;
    }

    private byte[] decryptCbc(byte[] data, int countBlocks, byte[] initializationVector) {
        var result = new byte[data.length];

        for (int i = 0; i < countBlocks; ++i) {
            var block = getBlock(data, i);

            var previousBlock = i == 0
                    ? initializationVector
                    : getBlock(data, i - 1);

            var decryptedBlock = algorithm.Decrypt(block);
            validateBlock(decryptedBlock);

            var plainBlock = xor(decryptedBlock, previousBlock);

            System.arraycopy(
                    plainBlock, 0,
                    result, i * blockSizeBytes,
                    blockSizeBytes
            );
        }

        return result;
    }

    private byte[] encryptPcbc(byte[] data, int countBlocks, byte[] initializationVector) {
        var result = new byte[data.length];

        var previousEncryptedBlock = initializationVector.clone();
        var previousDecryptedBlock = new byte[blockSizeBytes];

        for (int i = 0; i < countBlocks; ++i) {
            var block = getBlock(data, i);

            var gamma = xor(block, previousEncryptedBlock, previousDecryptedBlock);
            var encryptedBlock = algorithm.Encrypt(gamma);

            validateBlock(encryptedBlock);

            System.arraycopy(
                    encryptedBlock, 0,
                    result, i * blockSizeBytes,
                    blockSizeBytes
            );

            previousEncryptedBlock = encryptedBlock;
            previousDecryptedBlock = block;
        }

        return result;
    }

    private byte[] decryptPcbc(byte[] data, int countBlocks, byte[] initializationVector) {
        var result = new byte[data.length];

        var previousEncryptedBlock = initializationVector.clone();
        var previousDecryptedBlock = new byte[blockSizeBytes];

        for (int i = 0; i < countBlocks; ++i) {
            var block = getBlock(data, i);

            var decryptedBlock = algorithm.Decrypt(block);
            validateBlock(decryptedBlock);

            var plainBlock = xor(
                    decryptedBlock,
                    previousEncryptedBlock,
                    previousDecryptedBlock
            );

            System.arraycopy(
                    plainBlock, 0,
                    result, i * blockSizeBytes,
                    blockSizeBytes
            );

            previousEncryptedBlock = block;
            previousDecryptedBlock = plainBlock;
        }

        return result;
    }

    private byte[] encryptCfb(byte[] data, int countBlocks, byte[] initializationVector) {
        var result = new byte[data.length];

        var previousEncryptedBlock = initializationVector.clone();

        for (int i = 0; i < countBlocks; ++i) {
            var block = getBlock(data, i);

            var gamma = algorithm.Encrypt(previousEncryptedBlock);
            validateBlock(gamma);

            var encryptedBlock = xor(block, gamma);

            System.arraycopy(
                    encryptedBlock, 0,
                    result, i * blockSizeBytes,
                    blockSizeBytes
            );

            previousEncryptedBlock = encryptedBlock;
        }

        return result;
    }

    private byte[] decryptCfb(byte[] data, int countBlocks, byte[] initializationVector) {
        var result = new byte[data.length];

        var previousEncryptedBlock = initializationVector.clone();

        for (int i = 0; i < countBlocks; ++i) {
            var block = getBlock(data, i);

            var gamma = algorithm.Encrypt(previousEncryptedBlock);
            validateBlock(gamma);

            var decryptedBlock = xor(block, gamma);

            System.arraycopy(
                    decryptedBlock, 0,
                    result, i * blockSizeBytes,
                    blockSizeBytes
            );

            previousEncryptedBlock = block;
        }

        return result;
    }

    private byte[] encryptOfb(byte[] data, int countBlocks, byte[] initializationVector) {
        var result = new byte[data.length];

        var previousGamma = initializationVector.clone();

        for (int i = 0; i < countBlocks; ++i) {
            var block = getBlock(data, i);

            var gamma = algorithm.Encrypt(previousGamma);
            validateBlock(gamma);

            var encryptedBlock = xor(block, gamma);

            System.arraycopy(
                    encryptedBlock, 0,
                    result, i * blockSizeBytes,
                    blockSizeBytes
            );

            previousGamma = gamma;
        }

        return result;
    }

    private byte[] decryptOfb(byte[] data, int countBlocks, byte[] initializationVector) {
        var result = new byte[data.length];

        var previousGamma = initializationVector.clone();

        for (int i = 0; i < countBlocks; ++i) {
            var block = getBlock(data, i);

            var gamma = algorithm.Encrypt(previousGamma);
            validateBlock(gamma);

            var decryptedBlock = xor(block, gamma);

            System.arraycopy(
                    decryptedBlock, 0,
                    result, i * blockSizeBytes,
                    blockSizeBytes
            );

            previousGamma = gamma;
        }

        return result;
    }

    private byte[] encryptCounterMode(byte[] data, int countBlocks, boolean randomDelta, byte[] initializationVector) {
        var result = new byte[data.length];
        var initialCounter = new BigInteger(1, initializationVector);

        var delta = BigInteger.ONE;

        if (randomDelta) {
            var halfBlockBits = blockSizeBytes * 4;
            var mask = BigInteger.ONE.shiftLeft(halfBlockBits).subtract(BigInteger.ONE);

            delta = initialCounter.and(mask);

            if (!delta.testBit(0))
                delta = delta.add(BigInteger.ONE);
        }

        var counterLimit = BigInteger.ONE.shiftLeft(blockSizeBytes * 8);

        var tasks = new CompletableFuture<?>[countBlocks];

        for (int i = 0; i < countBlocks; ++i) {
            var blockIndex = i;
            var counter = initialCounter.add(delta.multiply(BigInteger.valueOf(blockIndex)));

            if (counter.compareTo(counterLimit) >= 0)
                throw new IllegalArgumentException("Counter overflow");

            var counterBlock = toBlockBytes(counter);

            tasks[i] = CompletableFuture.runAsync(() -> {
                var gamma = algorithm.Encrypt(counterBlock);
                validateBlock(gamma);

                var block = getBlock(data, blockIndex);
                var processedBlock = xor(block, gamma);

                System.arraycopy(
                        processedBlock,
                        0,
                        result,
                        blockIndex * blockSizeBytes,
                        blockSizeBytes
                );
            });
        }

        CompletableFuture.allOf(tasks).join();

        return result;
    }

    private byte[] toBlockBytes(BigInteger value) {
        var encoded = value.toByteArray();
        var result = new byte[blockSizeBytes];

        var sourceStart = Math.max(0, encoded.length - blockSizeBytes);
        var length = encoded.length - sourceStart;

        System.arraycopy(
                encoded,
                sourceStart,
                result,
                blockSizeBytes - length,
                length
        );

        return result;
    }

    private byte[] getBlock(byte[] data, int blockNumber) {
        var offset = blockNumber * blockSizeBytes;

        return Arrays.copyOfRange(
                data,
                offset,
                offset + blockSizeBytes
        );
    }

    private byte[] xor(byte[]... blocks) {
        var result = new byte[blockSizeBytes];

        for (var block : blocks) {
            if (block.length != blockSizeBytes)
                throw new IllegalArgumentException("Blocks have different lengths");

            for (int i = 0; i < blockSizeBytes; ++i)
                result[i] ^= block[i];
        }

        return result;
    }

    private void validateBlock(byte[] block) {
        if (block == null || block.length != blockSizeBytes)
            throw new IllegalStateException(
                    "Algorithm returned a block with invalid length"
            );
    }
}
