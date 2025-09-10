package com.jalia.db.value.repository;

import com.jalia.db.value.entity.SysConfigEntity;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface SysConfigRepository extends JpaRepository<SysConfigEntity, String> {
}
