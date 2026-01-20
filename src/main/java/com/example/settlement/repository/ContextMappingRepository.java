package com.example.settlement.repository;

import com.example.settlement.entity.ContextMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ContextMappingRepository extends JpaRepository<ContextMapping, String> {
    
    Optional<ContextMapping> findByContextId(String contextId);
    
    Optional<ContextMapping> findTopBySettlementMidOrderByCreatedAtDesc(Integer settlementMid);
}
