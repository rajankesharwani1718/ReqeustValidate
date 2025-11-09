package com.f4f.reqeustvalidate.repository;


import com.f4f.reqeustvalidate.entity.ValidationRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ValidationRuleRepository extends JpaRepository<com.f4f.reqeustvalidate.entity.ValidationRule, Long> {

    /**
     * Fetch all rules for a given resource (like "User", "Order")
     */
    List<ValidationRule> findByResourceIgnoreCase(String resource);

    /**
     * Fetch rules for a resource and a specific nested field (e.g., "contacts[].phone")
     */
    List<ValidationRule> findByResourceIgnoreCaseAndFieldPathIgnoreCase(String resource, String fieldPath);

    /**
     * Custom query: fetch all active/required rules (optional optimization)
     */
    @Query("SELECT v FROM ValidationRule v WHERE LOWER(v.resource) = LOWER(:resource) AND v.required = true")
    List<ValidationRule> findMandatoryRules(@Param("resource") String resource);

    /**
     * Get all available resource names
     */
    @Query("SELECT DISTINCT v.resource FROM ValidationRule v ORDER BY v.resource")
    List<String> findAllResources();
}
