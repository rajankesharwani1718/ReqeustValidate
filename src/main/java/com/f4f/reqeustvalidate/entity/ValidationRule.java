package com.f4f.reqeustvalidate.entity;


import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "validation_rule")
public class ValidationRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String resource;        // e.g., "User"
    private String fieldPath;       // e.g., "address.street", "contacts[].phone", "items[0].price"
    private Boolean required;

    @Enumerated(EnumType.STRING)
    private DataType dataType;      // top-level expected type for the node targeted by fieldPath

    // If dataType == ARRAY, elementDataType says what each element should be
    @Enumerated(EnumType.STRING)
    private DataType elementDataType;

    private Integer minLength;
    private Integer maxLength;
    private Double minValue;
    private Double maxValue;
    private String regex;
    private String allowedValues; // CSV or JSON array
    private String uniqueInTable;
    private String existsInTable;
    private String conditionExpression;

    // getters / setters
}