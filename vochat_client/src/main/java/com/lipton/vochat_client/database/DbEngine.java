package com.lipton.vochat_client.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

public class DbEngine implements AutoCloseable {
    private Connection connection;

    public DbEngine(UUID userId) throws SQLException, IOException {
        var dbDirectory = getDirectory(userId);
        var dbFile = getPathDbFile(dbDirectory);
        var dbUrl = getDbUrl(dbFile);

        Files.createDirectories(dbDirectory);

        this.connection = DriverManager.getConnection(dbUrl);

        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    """
                            CREATE TABLE IF NOT EXISTS messages (
                                message_id INTEGER PRIMARY KEY AUTOINCREMENT,
                                room_id UUID NOT NULL,
                                message TEXT NOT NULL,
                                sender_username VARCHAR(256) NOT NULL,
                                created_at INTEGER NOT NULL,
                                is_file BOOLEAN NOT NULL DEFAULT FALSE
                            )
                            """
            );

            statement.execute("""
                            CREATE TABLE IF NOT EXISTS keys (
                                room_id UUID PRIMARY KEY NOT NULL,
                                key BLOB,
                                number TEXT NOT NULL
                            );
                    """);
        } catch (SQLException e) {
            close();
            throw e;
        }

    }

    public Connection getConnection() throws SQLException {
        return connection;
    }

    @Override
    public void close() throws SQLException {
        if (connection != null) {
            connection.close();
            connection = null;
        }
    }

    private static Path getDirectory(UUID userId) {
        return Path.of(System.getProperty("user.home"), ".vochat", "." + userId);
    }

    private static Path getPathDbFile(Path directory) {
        return directory.resolve("chats.db");
    }

    private static String getDbUrl(Path fileDb) {
        return "jdbc:sqlite:" + fileDb.toAbsolutePath();
    }


}
