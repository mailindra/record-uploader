package com.mailindra.recordUploader.metrics;

import com.mailindra.recordUploader.logic.StructuredBulkInserter;
import com.mailindra.recordUploader.vo.InsertResult;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

public class InsertMetrics {
    private final AtomicLong successCount = new AtomicLong(0);
    private final AtomicLong failedCount = new AtomicLong(0);
    private final AtomicLong parseErrors = new AtomicLong(0);

    public void recordSuccess(int count) {
        successCount.addAndGet(count);
    }

    public void recordFailure(int count) {
        failedCount.addAndGet(count);
    }

    public void incrementParseErrors() {
        parseErrors.incrementAndGet();
    }

    public void reset() {
        successCount.set(0);
        failedCount.set(0);
        parseErrors.set(0);
    }

    public InsertResult buildResult(Duration duration) {
        long total = successCount.get();
        long failed = failedCount.get();
        long errors = parseErrors.get();
        double seconds = duration.toMillis() / 1000.0;
        long throughput = (long) (total / seconds);

        return new InsertResult(total, failed, errors, seconds, throughput);
    }
}
