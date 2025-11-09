package com.f4f.reqeustvalidate.utitity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class JsonPathUtil {

    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Given a root JsonNode and a fieldPath like "address.street" or "items[].price",
     * returns a list of JsonNodes that match that path (could be 0, 1 or many nodes).
     */
    public List<JsonNode> findMatchingNodes(JsonNode root, String fieldPath) {
        if (root == null || fieldPath == null || fieldPath.isBlank()) return Collections.emptyList();
        String[] parts = fieldPath.split("\\.");
        List<JsonNode> current = new ArrayList<>();
        current.add(root);

        for (String part : parts) {
            List<JsonNode> next = new ArrayList<>();
            // handle array wildcard or index: e.g., contacts[] or items[0]
            if (part.endsWith("[]")) {
                String arrName = part.substring(0, part.length() - 2);
                for (JsonNode node : current) {
                    JsonNode arr = node.get(arrName);
                    if (arr != null && arr.isArray()) {
                        arr.forEach(next::add); // add all elements
                    }
                }
            } else if (part.matches(".+\\[\\d+\\]$")) {
                // e.g., items[2]
                int idxStart = part.indexOf('[');
                String arrName = part.substring(0, idxStart);
                int idx = Integer.parseInt(part.substring(idxStart + 1, part.length() - 1));
                for (JsonNode node : current) {
                    JsonNode arr = node.get(arrName);
                    if (arr != null && arr.isArray() && arr.size() > idx) {
                        next.add(arr.get(idx));
                    }
                }
            } else {
                // simple field
                for (JsonNode node : current) {
                    JsonNode child = node.get(part);
                    if (child != null) next.add(child);
                }
            }
            current = next;
            if (current.isEmpty()) break; // no matches, can stop early
        }
        return current;
    }
}
