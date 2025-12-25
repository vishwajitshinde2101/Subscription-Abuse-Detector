package com.saas.abusedetector.domain.repository;

import com.saas.abusedetector.domain.model.AdminAction;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AdminActionRepository extends JpaRepository<AdminAction, Long> {

    @Query("SELECT aa FROM AdminAction aa WHERE aa.targetUserId = :userId ORDER BY aa.createdAt DESC")
    List<AdminAction> findByTargetUserIdOrderByCreatedAtDesc(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT aa FROM AdminAction aa WHERE aa.adminUserId = :adminId ORDER BY aa.createdAt DESC")
    List<AdminAction> findByAdminUserIdOrderByCreatedAtDesc(@Param("adminId") Long adminId, Pageable pageable);

    @Query("SELECT aa FROM AdminAction aa ORDER BY aa.createdAt DESC")
    List<AdminAction> findAllOrderByCreatedAtDesc(Pageable pageable);
}
