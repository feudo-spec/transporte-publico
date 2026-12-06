package com.transporte.familia.repository;

import com.transporte.familia.entity.Familia;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FamiliaRepository extends JpaRepository<Familia, Long> {
}
