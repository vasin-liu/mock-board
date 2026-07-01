package com.mockboard.repository;

import com.mockboard.domain.RequestLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

public interface RequestLogRepository extends JpaRepository<RequestLog, UUID>, JpaSpecificationExecutor<RequestLog> {

    @Modifying
    @Transactional
    @Query(
            value =
                    """
                    DELETE FROM request_log WHERE id IN (
                      SELECT id FROM request_log ORDER BY timestamp ASC LIMIT :excess
                    )
                    """,
            nativeQuery = true)
    int deleteOldest(@Param("excess") int excess);
}
