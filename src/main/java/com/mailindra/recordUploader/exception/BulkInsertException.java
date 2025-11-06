package com.mailindra.recordUploader.exception;
public  class BulkInsertException extends RuntimeException {
    public BulkInsertException(String message) {
        super(message);
    }

    public BulkInsertException(String message, Throwable cause) {
        super(message, cause);
    }
}