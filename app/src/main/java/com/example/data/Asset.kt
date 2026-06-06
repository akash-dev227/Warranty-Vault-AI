package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "assets")
data class Asset(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val brand: String,
    val modelNo: String = "",
    val serialNo: String = "",
    val purchaseDate: Long, // timestamp
    val warrantyLengthMonths: Int,
    val warrantyExpiryDate: Long, // timestamp
    val purchasePrice: Double = 0.0,
    val seller: String = "",
    val category: String = "Other", // Electronics, Appliances, Mobile, Personal, Furniture, etc.
    val invoiceUrl: String = "", // placeholder image or mock file path
    val isFamilyShared: Boolean = false,
    val note: String = ""
) : Serializable

@Entity(tableName = "service_records")
data class ServiceRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val assetId: Int,
    val date: Long, // timestamp
    val type: String, // Repair, Maintenance, Replacement, Diagnostics
    val cost: Double = 0.0,
    val provider: String = "",
    val notes: String = ""
) : Serializable
