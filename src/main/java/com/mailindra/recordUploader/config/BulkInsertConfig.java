package com.mailindra.recordUploader.config;


public class BulkInsertConfig {
    public final int consumerCount;
    public final int batchSize;
    public final int queueCapacity;
    public final String insertSql;
    public final int maxRetries;
    public final long initialRetryBackoffMs;
    public final long maxRetryBackoffMs;
    public final boolean failOnParseError;
    public final boolean failOnInsertError;

    private BulkInsertConfig(BulkInsertConfig.Builder builder) {
        this.consumerCount = builder.consumerCount;
        this.batchSize = builder.batchSize;
        this.queueCapacity = builder.queueCapacity;
        this.insertSql = builder.insertSql;
        this.maxRetries = builder.maxRetries;
        this.initialRetryBackoffMs = builder.initialRetryBackoffMs;
        this.maxRetryBackoffMs = builder.maxRetryBackoffMs;
        this.failOnParseError = builder.failOnParseError;
        this.failOnInsertError = builder.failOnInsertError;
    }

    public static BulkInsertConfig.Builder builder(String insertSql) {
        return new BulkInsertConfig.Builder(insertSql);
    }

    public static class Builder {
        private final String insertSql;
        private int consumerCount = 50;
        private int batchSize = 5000;
        private int queueCapacity = 20;
        private int maxRetries = 3;
        private long initialRetryBackoffMs = 100;
        private long maxRetryBackoffMs = 5000;
        private boolean failOnParseError = false;
        private boolean failOnInsertError = true;

        private Builder(String insertSql) {
            this.insertSql = insertSql;
        }

        public BulkInsertConfig.Builder consumerCount(int count) {
            this.consumerCount = count;
            return this;
        }

        public BulkInsertConfig.Builder batchSize(int size) {
            this.batchSize = size;
            return this;
        }

        public BulkInsertConfig.Builder queueCapacity(int capacity) {
            this.queueCapacity = capacity;
            return this;
        }

        public BulkInsertConfig.Builder maxRetries(int retries) {
            this.maxRetries = retries;
            return this;
        }

        public BulkInsertConfig.Builder retryBackoff(long initialMs, long maxMs) {
            this.initialRetryBackoffMs = initialMs;
            this.maxRetryBackoffMs = maxMs;
            return this;
        }

        public BulkInsertConfig.Builder failOnParseError(boolean fail) {
            this.failOnParseError = fail;
            return this;
        }

        public BulkInsertConfig.Builder failOnInsertError(boolean fail) {
            this.failOnInsertError = fail;
            return this;
        }

        public BulkInsertConfig build() {
            return new BulkInsertConfig(this);
        }
    }


}

