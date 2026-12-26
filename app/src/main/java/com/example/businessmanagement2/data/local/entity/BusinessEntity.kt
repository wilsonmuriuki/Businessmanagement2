package com.example.businessmanagement2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "businesses")
data class BusinessEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val businessType: String,
    val location: String,
    val contactPhone: String,
    val currencyCode: String,
    val role: String,
    val subscriptionStatus: String,
    val monthlyAmount: String,
    val trialEndsAt: String?,
    val isActiveBusiness: Boolean,
    val tillNumber: String? = null,
    val mpesaStoreNumber: String? = null,
    val mpesaTillNumber: String? = null,
    val mpesaC2bStatus: String = "NOT_CONFIGURED"
)
