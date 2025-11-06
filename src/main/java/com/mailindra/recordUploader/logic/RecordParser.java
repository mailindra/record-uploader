package com.mailindra.recordUploader.logic;

import com.mailindra.recordUploader.exception.RecordParseException;

@FunctionalInterface
public interface RecordParser {
    Record parse(String line, long lineNumber) throws RecordParseException;
}
