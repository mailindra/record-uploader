package com.mailindra.recordUploader.logic;

import com.mailindra.recordUploader.config.BulkInsertConfig;
import com.mailindra.recordUploader.exception.BulkInsertException;
import com.mailindra.recordUploader.exception.RecordParseException;
import com.mailindra.recordUploader.metrics.InsertMetrics;
import com.mailindra.recordUploader.vo.InsertResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Production-ready bulk inserter using Java 21+ Structured Concurrency and Virtual Threads.
 * Reads records from a file and concurrently inserts them into PostgreSQL.
 */
public class StructuredBulkInserter {

    private static final Logger log = LoggerFactory.getLogger(StructuredBulkInserter.class);

    private final DataSource dataSource;
    private final BulkInsertConfig config;
    private final InsertMetrics metrics;

    public StructuredBulkInserter(DataSource dataSource, BulkInsertConfig config) {
        this.dataSource = dataSource;
        this.config = config;
        this.metrics = new InsertMetrics();
    }

    /**
     * Process file and insert all records into database.
     *
     * @param filePath     Path to input file
     * @param recordParser Function to parse each line into a Record
     * @return InsertResult with statistics
     */
    public InsertResult processFile(Path filePath, RecordParser recordParser)
            throws Exception {

        log.info("Starting bulk insert from file: {}", filePath);
        log.info("Config - Consumers: {}, Batch Size: {}, Queue Capacity: {}",
                config.consumerCount, config.batchSize, config.queueCapacity);

        Instant startTime = Instant.now();
        metrics.reset();

        BlockingQueue<List<Record>> batchQueue =
                new ArrayBlockingQueue<>(config.queueCapacity);

        List<Record> POISON_PILL = Collections.emptyList();
        AtomicBoolean producerFinished = new AtomicBoolean(false);

        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {

            // Fork producer task
            var producerTask = scope.fork(() ->
                    produceRecords(filePath, batchQueue, POISON_PILL, recordParser, producerFinished)
            );

            // Fork consumer tasks
            List<StructuredTaskScope.Subtask<?>> consumerTasks = new ArrayList<>();
            for (int i = 0; i < config.consumerCount; i++) {
                final int consumerId = i;
                consumerTasks.add(scope.fork(() ->
                        consumeAndInsert(consumerId, batchQueue, POISON_PILL)
                ));
            }

            // Wait for all tasks to complete or fail
            scope.join();

            // Check for failures and propagate
            scope.throwIfFailed(ex -> new BulkInsertException(
                    "Bulk insert failed", ex
            ));

            Duration duration = Duration.between(startTime, Instant.now());
            InsertResult result = metrics.buildResult(duration);

            log.info("Bulk insert completed successfully");
            log.info("Total Records: {}, Failed: {}, Duration: {}s, Throughput: {}/sec",
                    result.totalRecords, result.failedRecords,
                    result.durationSeconds, result.recordsPerSecond);

            return result;

        } catch (Exception e) {
            log.error("Bulk insert failed", e);
            throw new BulkInsertException("Bulk insert failed", e);
        }
    }

    /**
     * Producer: Read file and create batches
     */
    private Void produceRecords(
            Path filePath,
            BlockingQueue<List<Record>> batchQueue,
            List<Record> poisonPill,
            RecordParser parser,
            AtomicBoolean finished) throws Exception {

        log.info("Producer started");
        long lineNumber = 0;
        long batchCount = 0;

        try (BufferedReader reader = Files.newBufferedReader(filePath)) {

            List<Record> batch = new ArrayList<>(config.batchSize);
            String line;

            while ((line = reader.readLine()) != null) {
                lineNumber++;

                // Skip empty lines
                if (line.trim().isEmpty()) {
                    continue;
                }

                try {
                    Record record = parser.parse(line, lineNumber);
                    batch.add(record);

                    if (batch.size() >= config.batchSize) {
                        batchQueue.put(new ArrayList<>(batch));
                        batchCount++;
                        batch.clear();

                        if (batchCount % 100 == 0) {
                            log.debug("Producer created {} batches", batchCount);
                        }
                    }

                } catch (RecordParseException e) {
                    log.warn("Failed to parse line {}: {}", lineNumber, e.getMessage());
                    metrics.incrementParseErrors();

                    if (config.failOnParseError) {
                        throw e;
                    }
                }
            }

            // Submit last partial batch
            if (!batch.isEmpty()) {
                batchQueue.put(batch);
                batchCount++;
            }

            // Send poison pills to all consumers
            for (int i = 0; i < config.consumerCount; i++) {
                batchQueue.put(poisonPill);
            }

            finished.set(true);
            log.info("Producer finished. Created {} batches from {} lines",
                    batchCount, lineNumber);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Producer interrupted", e);
        }

        return null;
    }

    /**
     * Consumer: Take batches and insert into database
     */
    private Void consumeAndInsert(
            int consumerId,
            BlockingQueue<List<Record>> batchQueue,
            List<Record> poisonPill) throws Exception {

        log.debug("Consumer-{} started", consumerId);
        long batchesProcessed = 0;

        try {
            while (true) {
                List<Record> batch = batchQueue.take();

                // Check for poison pill
                if (batch == poisonPill) {
                    log.debug("Consumer-{} received poison pill, shutting down", consumerId);
                    break;
                }

                // Insert batch with retry logic
                boolean success = insertBatchWithRetry(batch, consumerId);

                if (success) {
                    metrics.recordSuccess(batch.size());
                    batchesProcessed++;
                } else {
                    metrics.recordFailure(batch.size());

                    if (config.failOnInsertError) {
                        throw new BulkInsertException(
                                String.format("Consumer-%d failed to insert batch after retries", consumerId)
                        );
                    }
                }

                if (batchesProcessed % 50 == 0) {
                    log.debug("Consumer-{} processed {} batches", consumerId, batchesProcessed);
                }
            }

            log.info("Consumer-{} finished. Processed {} batches", consumerId, batchesProcessed);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Consumer-" + consumerId + " interrupted", e);
        }

        return null;
    }

    /**
     * Insert batch with exponential backoff retry
     */
    private boolean insertBatchWithRetry(List<Record> batch, int consumerId) {
        int attempt = 0;
        long backoffMs = config.initialRetryBackoffMs;

        while (attempt < config.maxRetries) {
            try {
                insertBatch(batch);

                if (attempt > 0) {
                    log.info("Consumer-{} succeeded on retry attempt {}", consumerId, attempt);
                }

                return true;

            } catch (SQLException e) {
                attempt++;

                if (attempt >= config.maxRetries) {
                    log.error("Consumer-{} failed after {} attempts: {}",
                            consumerId, attempt, e.getMessage());
                    return false;
                }

                log.warn("Consumer-{} insert failed (attempt {}), retrying in {}ms: {}",
                        consumerId, attempt, backoffMs, e.getMessage());

                try {
                    Thread.sleep(backoffMs);
                    backoffMs = Math.min(backoffMs * 2, config.maxRetryBackoffMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }

        return false;
    }

    /**
     * Insert a single batch into database
     */
    private void insertBatch(List<Record> batch) throws SQLException {

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(config.insertSql)) {

            conn.setAutoCommit(false);

            for (Record record : batch) {
                record.bindToStatement(ps);
                ps.addBatch();
            }

            ps.executeBatch();
            conn.commit();

        } catch (SQLException e) {
            log.error("Batch insert failed: {}", e.getMessage());
            throw e;
        }
    }


}
