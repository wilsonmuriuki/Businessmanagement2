package com.example.dukapos.repository;

import com.example.dukapos.model.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface SaleItemRepository extends JpaRepository<SaleItem, UUID> {
}
