package com.f4f.reqeustvalidate.entity;

public enum DataType {
    STRING,
    INTEGER,
    LONG,
    DOUBLE,
    BOOLEAN,
    DATE,
    DATETIME,
    EMAIL,
    ENUM,
    ARRAY,
    JSON;

    public static DataType from(String value) {
        for (DataType dt : values()) {
            if (dt.name().equalsIgnoreCase(value)) {
                return dt;
            }
        }
        throw new IllegalArgumentException("Unknown DataType: " + value);
    }
}
