package com.example.settlement.repository;

import com.example.settlement.entity.SettlementAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface SettlementAuditLogRepository extends JpaRepository<SettlementAuditLog, String> {
    
    List<SettlementAuditLog> findByEntityIdOrderByTimestampDesc(String entityId);
    
    List<SettlementAuditLog> findByContextIdOrderByTimestampDesc(String contextId);
    
    List<SettlementAuditLog> findByTimestampBetweenOrderByTimestampDesc(Instant start, Instant end);
    
    List<SettlementAuditLog> findByActionOrderByTimestampDesc(String action);
    
    @Query("SELECT DISTINCT a.contextId FROM SettlementAuditLog a WHERE a.contextId IS NOT NULL ORDER BY a.contextId")
    List<String> findDistinctContextIds();
    
    @Query("SELECT a.settlementMid FROM SettlementAuditLog a WHERE a.contextId = :contextId AND a.settlementMid IS NOT NULL ORDER BY a.timestamp ASC LIMIT 1")
    Integer findSettlementMidByContextId(String contextId);
}
