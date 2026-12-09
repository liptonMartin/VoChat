package com.lipton.vochat_client.database;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

public class Repository {
    private final Connection connection;

    public Repository(Connection connection) {this.connection = connection;}

    public String getKey(UUID roomId) throws SQLException {
        var sql = "SELECT key FROM keys WHERE room_id = ?";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);

            var result = statement.executeQuery();

            if (result.next())
                return result.getString("key");
        }

        return null;
    }
}
