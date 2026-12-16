package com.lipton.vochat_client.handles;

import java.nio.file.Path;
import java.util.UUID;

public interface IncomingChatListener {
    UUID roomId();

    void onTextMessage(UUID senderId, String message, String senderUsername, long createdAt);

    void onFileProgress(String id, String filename, long written, long total);

    void onFileError(String id, String filename, long written, long total);

    void onFileCompleted(String id, Path file, String senderUsername, long createdAt);

    void onFileCancelled(String id);
}
