package com.mailindra.recordUploader;

import com.mailindra.recordUploader.config.BulkInsertConfig;
import com.mailindra.recordUploader.exception.RecordParseException;
import com.mailindra.recordUploader.logic.RecordParser;
import com.mailindra.recordUploader.logic.Record;
import com.mailindra.recordUploader.logic.StructuredBulkInserter;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class ExampleUsage {

    public static void main(String[] args) throws Exception {
        // Setup HikariCP
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl("jdbc:postgresql://localhost:5432/record_uploader");
        hikariConfig.setUsername("user");
        hikariConfig.setPassword("password");
        hikariConfig.setMaximumPoolSize(20);
        hikariConfig.setMinimumIdle(20);
        hikariConfig.setConnectionTimeout(30000);

        HikariDataSource dataSource = new HikariDataSource(hikariConfig);

        // Configure bulk insert
        var config = BulkInsertConfig
                .builder("INSERT INTO users (username, email, age) VALUES (?, ?, ?)")
                .consumerCount(50)
                .batchSize(2000)
                .queueCapacity(20)
                .maxRetries(3)
                .retryBackoff(100, 5000)
                .failOnParseError(false)  // Continue on parse errors
                .failOnInsertError(true)  // Fail fast on DB errors
                .build();

        var inserter = new StructuredBulkInserter(dataSource, config);

        // Define parser (CSV example)
        RecordParser parser = (line, lineNum) -> {
            String[] parts = line.split(",");
            if (parts.length != 3) {
                throw new RecordParseException(
                        "Expected 3 fields, got " + parts.length
                );
            }
            return new UserRecord(parts[0].trim(), parts[1].trim(),
                    Integer.parseInt(parts[2].trim()));
        };

        // Process file
        Path inputFile = Path.of("users.csv");
        var result = inserter.processFile(inputFile, parser);

        System.out.println("Insert completed:");
        System.out.println("  Success: " + result.totalRecords);
        System.out.println("  Failed: " + result.failedRecords);
        System.out.println("  Parse Errors: " + result.parseErrors);
        System.out.println("  Throughput: " + result.recordsPerSecond + " records/sec");

        dataSource.close();
    }

    static class UserRecord implements Record {
        private final String name;
        private final String email;
        private final int age;

        public UserRecord(String name, String email, int age) {
            this.name = name;
            this.email = email;
            this.age = age;
        }


        public void bindToStatement(PreparedStatement ps) throws SQLException {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setInt(3, age);
        }
    }
}
