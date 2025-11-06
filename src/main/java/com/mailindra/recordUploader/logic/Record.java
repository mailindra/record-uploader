package com.mailindra.recordUploader.logic;

import java.sql.PreparedStatement;
import java.sql.SQLException;

public interface Record {
    void bindToStatement(PreparedStatement ps) throws SQLException;
}