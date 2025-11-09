package com.f4f.reqeustvalidate.dto;

import lombok.Data;

@Data
public class FieldViolation {
    private String fieldPath;
    private String message;
    private String isRequired;

    public FieldViolation(String fieldPath, String isRequired) {
        this.fieldPath = fieldPath;
        this.message = isRequired;
    }
    // constructors/getters/setters
}
