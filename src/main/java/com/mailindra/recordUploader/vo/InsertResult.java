package com.mailindra.recordUploader.vo;

public  class InsertResult {
    public final long totalRecords;
    public final long failedRecords;
    public final long parseErrors;
    public final double durationSeconds;
    public final long recordsPerSecond;

    public InsertResult(long total, long failed, long parseErrors,
                        double duration, long throughput) {
        this.totalRecords = total;
        this.failedRecords = failed;
        this.parseErrors = parseErrors;
        this.durationSeconds = duration;
        this.recordsPerSecond = throughput;
    }
}