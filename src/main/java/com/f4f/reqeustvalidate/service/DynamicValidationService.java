package com.f4f.reqeustvalidate.service;

import com.f4f.reqeustvalidate.dto.FieldViolation;
import com.f4f.reqeustvalidate.entity.DataType;
import com.f4f.reqeustvalidate.entity.ValidationRule;
import com.f4f.reqeustvalidate.utitity.JsonPathUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class DynamicValidationService {

    private final JsonPathUtil jsonPathUtil = new JsonPathUtil(); // or inject
    private final ObjectMapper mapper = new ObjectMapper();
    private final JdbcTemplate jdbc; // for exists/unique checks if needed

    public DynamicValidationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<FieldViolation> validate(String resource, JsonNode payload, List<ValidationRule> rules) {
        List<FieldViolation> violations = new ArrayList<>();

        for (ValidationRule rule : rules) {
            // optional: evaluate conditionExpression here (SpEL/MVEL). Skip for simplicity.
            List<JsonNode> matches = jsonPathUtil.findMatchingNodes(payload, rule.getFieldPath());

            if (Boolean.TRUE.equals(rule.getRequired()) && matches.isEmpty()) {
                violations.add(new FieldViolation(rule.getFieldPath(), "is required"));
                continue;
            }

            if (matches.isEmpty()) continue; // nothing to validate further

            for (JsonNode node : matches) {
                // If rule.dataType == ARRAY, validate node is array and then validate elements
                if (rule.getDataType() == DataType.JSON) {
                    // optionally validate JSON structure or skip here
                    continue;
                }

                if (rule.getDataType() == DataType.STRING) {
                    validateStringNode(rule, node, violations);
                } else if (rule.getDataType() == DataType.INTEGER) {
                    validateIntegerNode(rule, node, violations);
                } else if (rule.getDataType() == DataType.BOOLEAN) {
                    validateBooleanNode(rule, node, violations);
                } else if (rule.getDataType() == DataType.DATE || rule.getDataType() == DataType.DATETIME) {
                    validateDateNode(rule, node, violations);
                } else if (rule.getDataType() == DataType.ENUM) {
                    validateAllowedValues(rule, node, violations);
                } else if (rule.getDataType() == DataType.JSON) {
                    // optional deep structure validation if desired
                } else if (rule.getDataType() == DataType.ARRAY) {
                  //  if (rule.getElementDataType() != DataType.JSON) {
                        validateArrayNode(rule, node, violations);
                   // }
                    }
                else if (rule.getDataType() == DataType.EMAIL) {
                    validateEmailNode(rule, node, violations);
                }else if (rule.getDataType() == DataType.DOUBLE) {
                   //TODO
                }else {
                    violations.add(new FieldViolation(rule.getFieldPath(),
                        "unsupported data type: " + rule.getDataType()));
                }

                // DB checks like unique/exist can operate using node.asText() value
                if (rule.getUniqueInTable() != null) {
                    if (!isUnique(rule.getUniqueInTable(), node)) {
                        violations.add(new FieldViolation(rule.getFieldPath(), "must be unique"));
                    }
                }
                if (rule.getExistsInTable() != null) {
                    if (!existsInTable(rule.getExistsInTable(), node)) {
                        violations.add(new FieldViolation(rule.getFieldPath(), "referenced entity does not exist"));
                    }
                }
            }
        }

        return violations;
    }

    private void validateStringNode(ValidationRule rule, JsonNode node, List<FieldViolation> out) {
        if (!node.isTextual()) {
            out.add(new FieldViolation(rule.getFieldPath(), "must be a string"));
            return;
        }
        String val = node.asText();
        if (rule.getMinLength() != null && val.length() < rule.getMinLength()) {
            out.add(new FieldViolation(rule.getFieldPath(),
                "length must be >= " + rule.getMinLength()));
        }
        if (rule.getMaxLength() != null && val.length() > rule.getMaxLength()) {
            out.add(new FieldViolation(rule.getFieldPath(),
                "length must be <= " + rule.getMaxLength()));
        }
        if (rule.getRegex() != null && !val.matches(rule.getRegex())) {
            out.add(new FieldViolation(rule.getFieldPath(), "does not match pattern"));
        }
        if (rule.getAllowedValues() != null) {
            List<String> allowed = Arrays.stream(rule.getAllowedValues().split(","))
                                         .map(String::trim).toList();
            if (!allowed.contains(val)) {
                out.add(new FieldViolation(rule.getFieldPath(), "value not allowed"));
            }
        }
    }

    private void validateIntegerNode(ValidationRule rule, JsonNode node, List<FieldViolation> out) {
        if (!node.canConvertToInt()) {
            out.add(new FieldViolation(rule.getFieldPath(), "must be an integer"));
            return;
        }
        int v = node.asInt();
        if (rule.getMinValue() != null && v < rule.getMinValue()) {
            out.add(new FieldViolation(rule.getFieldPath(), "must be >= " + rule.getMinValue()));
        }
        if (rule.getMaxValue() != null && v > rule.getMaxValue()) {
            out.add(new FieldViolation(rule.getFieldPath(), "must be <= " + rule.getMaxValue()));
        }
    }

    private void validateBooleanNode(ValidationRule rule, JsonNode node, List<FieldViolation> out) {
        if (!node.isBoolean()) {
            out.add(new FieldViolation(rule.getFieldPath(), "must be boolean"));
        }
    }

    private void validateDateNode(ValidationRule rule, JsonNode node, List<FieldViolation> out) {
        if (!node.isTextual()) {
            out.add(new FieldViolation(rule.getFieldPath(), "must be a date string"));
            return;
        }
        try {
            java.time.LocalDate.parse(node.asText());
        } catch (Exception ex) {
            out.add(new FieldViolation(rule.getFieldPath(), "must be a valid date (YYYY-MM-DD)"));
        }
    }

    private void validateArrayNode(ValidationRule rule, JsonNode node, List<FieldViolation> out) {
     /*   if (!node.isArray()) {
            out.add(new FieldViolation(rule.getFieldPath(), "must be an array"));
            return;
        }*/
        if (rule.getElementDataType() == null) return; // nothing more to validate

        for (JsonNode elem : node) {
            // validate each element based on elementDataType
            ValidationRule temp = new ValidationRule();
            temp.setFieldPath(rule.getFieldPath());
            temp.setDataType(rule.getElementDataType());
            temp.setMinLength(rule.getMinLength());
            temp.setMaxLength(rule.getMaxLength());
            temp.setRegex(rule.getRegex());
            // call the same per-node validators (you may refactor to reuse)
            if (rule.getElementDataType() == DataType.STRING) validateStringNode(temp, elem, out);
            else if (rule.getElementDataType() == DataType.INTEGER) validateIntegerNode(temp, elem, out);
            else if (rule.getElementDataType() == DataType.BOOLEAN) validateBooleanNode(temp, elem, out);
            else if (rule.getElementDataType() == DataType.JSON) { /* deep object rules via other ValidationRule entries */ }
        }
    }

    // DB check helpers (example simplistic implementations)
    private boolean isUnique(String tableAndField, JsonNode node) {
        // expected format "table.field"
        String[] parts = tableAndField.split("\\.");
        String table = parts[0], field = parts[1];
        String sql = "SELECT COUNT(1) FROM " + table + " WHERE " + field + " = ?";
        Integer count = jdbc.queryForObject(sql, new Object[]{node.asText()}, Integer.class);
        return count == 0;
    }

    private boolean existsInTable(String tableAndField, JsonNode node) {
        String[] parts = tableAndField.split("\\.");
        if (parts.length != 2) return false; // defensive

        String table = parts[0];
        String field = parts[1];

        // IMPORTANT: ensure tableAndField is trusted / whitelist before using it in SQL
        String sql = "SELECT COUNT(*) FROM " + table + " WHERE " + field + " = ?";

        try {
            Object value;
            if (node.isNumber()) {
                value = node.asLong();
            } else {
                value = node.asText();
            }
            Integer count = jdbc.queryForObject(sql, new Object[]{ value }, Integer.class);
            return count != null && count > 0;
        } catch (Exception ex) {
            // log ex for debugging instead of swallowing it silently
            // logger.error("existsInTable failed: {}", ex.getMessage(), ex);
            return false;
        }
    }



    /**
     * Validate if node's value is within allowed values defined in ValidationRule.
     */
    protected void validateAllowedValues(ValidationRule rule, JsonNode node, List<FieldViolation> violations) {
        if (rule.getAllowedValues() == null || rule.getAllowedValues().isBlank()) {
            return; // no restriction defined
        }

        // Parse allowed values (supports CSV or JSON array)
        Set<String> allowed = parseAllowedValues(rule.getAllowedValues());

        // Null-safe check
        if (node == null || node.isNull()) {
            return;
        }

        // If the node is an array (e.g., roles[]), validate each element
        if (node.isArray()) {
            for (JsonNode element : node) {
                if (!isAllowedValue(element.asText(), allowed, rule.getDataType())) {
                    violations.add(new FieldViolation(rule.getFieldPath(),
                            "Invalid value '" + element.asText() +
                                    "'. Allowed values: " + allowed));
                }
            }
        } else {
            String value = node.asText();
            if (!isAllowedValue(value, allowed, rule.getDataType())) {
                violations.add(new FieldViolation(rule.getFieldPath(),
                        "Invalid value '" + value +
                                "'. Allowed values: " + allowed));
            }
        }
    }

    /**
     * Parse allowedValues string into a set (supports CSV or JSON array)
     */
    private Set<String> parseAllowedValues(String raw) {
        Set<String> result = new HashSet<>();
        try {
            // Try JSON array
            if (raw.trim().startsWith("[") && raw.trim().endsWith("]")) {
                List<String> list = mapper.readValue(raw, new com.fasterxml.jackson.core.type.TypeReference
                        <List<String>>() {});
                list.stream().map(String::trim).forEach(result::add);
            } else {
                // CSV fallback
                String[] parts = raw.split(",");
                for (String part : parts) {
                    if (!part.isBlank()) result.add(part.trim());
                }
            }
        } catch (Exception e) {
            // fallback to CSV if parsing fails
            String[] parts = raw.split(",");
            for (String part : parts) {
                if (!part.isBlank()) result.add(part.trim());
            }
        }
        return result;
    }

    /**
     * Compare value to allowed set based on data type
     */
    private boolean isAllowedValue(String value, Set<String> allowed, DataType type) {
        if (value == null) return false;

        try {
            switch (type) {
                case INTEGER:
                case LONG:
                case DOUBLE:
                    // compare numeric equality (string compare fails if "1" vs "1.0")
                    double v = Double.parseDouble(value);
                    for (String a : allowed) {
                        double av = Double.parseDouble(a);
                        if (Double.compare(v, av) == 0) return true;
                    }
                    return false;

                case BOOLEAN:
                    return allowed.contains(value.toLowerCase());

                case ENUM:
                case STRING:
                case EMAIL:
                default:
                    return allowed.contains(value.trim());
            }
        } catch (Exception e) {
            return false; // invalid number format, etc.
        }
    }


    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"
    );

    private void validateEmailNode(ValidationRule rule, JsonNode node, List<FieldViolation> violations) {
        // skip if value is null or empty and not required
        if (node == null || node.isNull() || node.asText().isBlank()) {
            return;
        }

        String value = node.asText().trim();

        // Length check (if specified)
        if (rule.getMaxLength() != null && value.length() > rule.getMaxLength()) {
            violations.add(new FieldViolation(
                    rule.getFieldPath(),
                    "Email length must be <= " + rule.getMaxLength()
            ));
            return;
        }

        // Pattern match
        if (!EMAIL_PATTERN.matcher(value).matches()) {
            violations.add(new FieldViolation(
                    rule.getFieldPath(),
                    "must be a valid email address"
            ));
            return;
        }

     /*   // Optional: Check uniqueness if configured
        if (rule.getUniqueInTable() != null) {
            boolean isUnique = checkUnique(rule.getUniqueInTable(), value);
            if (!isUnique) {
                violations.add(new FieldViolation(
                        rule.getFieldPath(),
                        "must be unique"
                ));
            }
        }*/

       /* // Optional: Check existence if configured (like managerEmail)
        if (rule.getExistsInTable() != null) {
            boolean exists = checkExists(rule.getExistsInTable(), value);
            if (!exists) {
                violations.add(new FieldViolation(
                        rule.getFieldPath(),
                        "does not exist in table " + rule.getExistsInTable()
                ));
            }
        }*/
    }

}
