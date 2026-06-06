package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.api.GeminiClient
import com.example.api.ExtractedJsonInvoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.*

data class Message(val role: String, val content: String, val timestamp: Long = System.currentTimeMillis())
data class MockEmail(
    val id: String,
    val sender: String,
    val subject: String,
    val body: String,
    val date: String,
    val estimatedProduct: String,
    var isSynced: Boolean = false
)

class AssetViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = AssetRepository(database.assetDao)

    val assets: StateFlow<List<Asset>> = repository.allAssets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allServiceRecords: StateFlow<List<ServiceRecord>> = repository.allServiceRecords.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _apiConnected = MutableStateFlow(true)
    val apiConnected: StateFlow<Boolean> = _apiConnected.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<Message>>(emptyList())
    val chatMessages: StateFlow<List<Message>> = _chatMessages.asStateFlow()

    private val _chatLoading = MutableStateFlow(false)
    val chatLoading: StateFlow<Boolean> = _chatLoading.asStateFlow()

    private val _lastExtractedAsset = MutableStateFlow<ExtractedJsonInvoice?>(null)
    val lastExtractedAsset: StateFlow<ExtractedJsonInvoice?> = _lastExtractedAsset.asStateFlow()

    // 3 Mock emails ready for Automatic Import
    private val _mockEmails = MutableStateFlow<List<MockEmail>>(
        listOf(
            MockEmail(
                id = "1",
                sender = "auto-confirm@amazon.com",
                subject = "Your Amazon.com order confirmation #114-984218-9128",
                body = """
                    Amazon.com Order Confirmation
                    Order Date: February 14, 2026
                    Items Ordered:
                    1 of: Apple MacBook Pro 14" M3 - 16GB RAM, 512GB SSD Space Gray (Model: A2918)
                    Price: ${'$'}1,599.00
                    Sold by: Amazon.com Services LLC
                    Warranty: Manufacturer 1-Year Limited Warranty included.
                """.trimIndent(),
                date = "Feb 14, 2026",
                estimatedProduct = "Apple MacBook Pro 14\""
            ),
            MockEmail(
                id = "2",
                sender = "receipts@bestbuy.com",
                subject = "Best Buy e-Receipt: Purchase Completed at Store #491",
                body = """
                    BEST BUY STORE #491 (San Jose, CA)
                    Date: May 02, 2026 14:32 PST
                    Transaction: 9283-1123-4901
                    ---------------------------------------------
                    Sony XR-65A80L OLED 4K UHD Smart Google TV
                    SKU: 6543162
                    Price: ${'$'}1,899.99
                    Standard 24-Month Manufacturer Panel Warranty covers parts & replacement.
                """.trimIndent(),
                date = "May 02, 2026",
                estimatedProduct = "Sony 65\" OLED TV"
            ),
            MockEmail(
                id = "3",
                sender = "support@dyson.com",
                subject = "Thank you for registering your Dyson V15 Detect Absolute",
                body = """
                    DYSON ORDER AND WARRANTY CONFIRMATION
                    Customer Support Invoice #451009
                    Date: Jan 10, 2025
                    Item: Dyson V15 Detect Absolute Cordless Vacuum (Yellow/Nickel)
                    Total: ${'$'}749.99
                    Seller: Dyson Direct.
                    Warranty: Your machine is now registered. Your 2-year warranty starts from the date of purchase (Jan 10, 2025) and covers all original parts and labor.
                """.trimIndent(),
                date = "Jan 10, 2025",
                estimatedProduct = "Dyson V15 Vacuum"
            )
        )
    )
    val mockEmails: StateFlow<List<MockEmail>> = _mockEmails.asStateFlow()

    init {
        checkApiConnection()
    }

    private fun checkApiConnection() {
        viewModelScope.launch {
            _apiConnected.value = GeminiClient.checkApiConnection()
        }
    }

    fun clearExtractedAsset() {
        _lastExtractedAsset.value = null
    }

    // Call Gemini API to extract invoice structured fields from raw receipt text or base64 image
    fun scanReceipt(rawText: String?, bitmap: Bitmap?, mimeType: String?, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isScanning.value = true
            _lastExtractedAsset.value = null
            try {
                var base64Str: String? = null
                if (bitmap != null) {
                    val stream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
                    val byteArray = stream.toByteArray()
                    base64Str = Base64.encodeToString(byteArray, Base64.NO_WRAP)
                }

                val result = GeminiClient.parseReceiptTextOrImage(rawText, base64Str, mimeType ?: "image/jpeg")
                if (result != null) {
                    _lastExtractedAsset.value = result
                    onComplete(true)
                } else {
                    onComplete(false)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                onComplete(false)
            } finally {
                _isScanning.value = false
            }
        }
    }

    // Save final parsed asset info to database
    fun saveExtractedAsset(extracted: ExtractedJsonInvoice, userNote: String = "") {
        viewModelScope.launch {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val purchaseDateMillis = try {
                dateFormat.parse(extracted.purchaseDate)?.time ?: System.currentTimeMillis()
            } catch (e: Exception) {
                System.currentTimeMillis()
            }

            // Estimate warranty expiry
            val cal = Calendar.getInstance()
            cal.timeInMillis = purchaseDateMillis
            cal.add(Calendar.MONTH, extracted.warrantyLengthMonths)
            val expiryMillis = cal.timeInMillis

            val asset = Asset(
                name = extracted.name,
                brand = extracted.brand,
                modelNo = extracted.modelNo ?: "",
                serialNo = extracted.serialNo ?: "",
                purchaseDate = purchaseDateMillis,
                warrantyLengthMonths = extracted.warrantyLengthMonths,
                warrantyExpiryDate = expiryMillis,
                purchasePrice = extracted.purchasePrice ?: 0.0,
                seller = extracted.seller ?: "",
                category = extracted.category ?: "Other",
                isFamilyShared = false,
                note = userNote.ifEmpty { extracted.notes ?: "" }
            )
            repository.insertAsset(asset)
            _lastExtractedAsset.value = null
        }
    }

    fun addManualAsset(
        name: String,
        brand: String,
        modelNo: String,
        serialNo: String,
        purchaseDate: Long,
        warrantyMonths: Int,
        price: Double,
        seller: String,
        category: String,
        note: String
    ) {
        viewModelScope.launch {
            val cal = Calendar.getInstance()
            cal.timeInMillis = purchaseDate
            cal.add(Calendar.MONTH, warrantyMonths)
            val expiry = cal.timeInMillis

            val asset = Asset(
                name = name,
                brand = brand,
                modelNo = modelNo,
                serialNo = serialNo,
                purchaseDate = purchaseDate,
                warrantyLengthMonths = warrantyMonths,
                warrantyExpiryDate = expiry,
                purchasePrice = price,
                seller = seller,
                category = category,
                note = note
            )
            repository.insertAsset(asset)
        }
    }

    fun deleteAsset(asset: Asset) {
        viewModelScope.launch {
            repository.deleteAssetById(asset.id)
        }
    }

    fun toggleFamilyShare(asset: Asset) {
        viewModelScope.launch {
            repository.updateAsset(asset.copy(isFamilyShared = !asset.isFamilyShared))
        }
    }

    // Sync a mock Gmail email trigger
    fun syncMockEmail(email: MockEmail, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val result = GeminiClient.parseReceiptTextOrImage(email.body, null, null)
                if (result != null) {
                    saveExtractedAsset(result, "Auto-imported from Gmail inbox synchronization")
                    _mockEmails.value = _mockEmails.value.map {
                        if (it.id == email.id) it.copy(isSynced = true) else it
                    }
                    onComplete(true)
                } else {
                    // Fallback to offline parsing if API fails/offline
                    val fallback = when (email.id) {
                        "1" -> ExtractedJsonInvoice("MacBook Pro 14 M3", "Apple", "A2918", "", "2026-02-14", 12, "Amazon.com", 1599.00, "Mobile", "Imported without API")
                        "2" -> ExtractedJsonInvoice("65\" OLED TV", "Sony", "XR-65A80L", "", "2026-05-02", 24, "Best Buy Store #491", 1899.99, "Electronics", "Imported without API")
                        "3" -> ExtractedJsonInvoice("V15 Detect Absolute", "Dyson", "V15", "", "2025-01-10", 24, "Dyson Direct", 749.99, "Appliances", "Imported without API")
                        else -> ExtractedJsonInvoice("Smart Appliance", "Unknown", "", "", "2026-01-01", 12, "Online Merchant", 199.99, "Other", "Imported without API")
                    }
                    saveExtractedAsset(fallback, "Auto-imported from Gmail inbox synchronization (Fallback)")
                    _mockEmails.value = _mockEmails.value.map {
                        if (it.id == email.id) it.copy(isSynced = true) else it
                    }
                    onComplete(true)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                onComplete(false)
            } finally {
                _isScanning.value = false
            }
        }
    }

    // Service Record Timeline actions
    fun getServiceRecordsForAsset(assetId: Int) = repository.getServiceRecordsForAsset(assetId)

    fun addServiceRecord(assetId: Int, type: String, cost: Double, provider: String, notes: String, date: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val record = ServiceRecord(
                assetId = assetId,
                date = date,
                type = type,
                cost = cost,
                provider = provider,
                notes = notes
            )
            repository.insertServiceRecord(record)
        }
    }

    fun deleteServiceRecord(record: ServiceRecord) {
        viewModelScope.launch {
            repository.deleteServiceRecordById(record.id)
        }
    }

    // AI Support Assistant conversation state
    fun startSupportChat(asset: Asset) {
        _chatMessages.value = listOf(
            Message(
                role = "assistant",
                content = "Hi! I am your AI Trouble-shooting Partner for **${asset.brand} ${asset.name}**. Wait, let me check your warranty details...\n\nYour warranty is **${if (asset.warrantyExpiryDate > System.currentTimeMillis()) "ACTIVE (Expires on " + formatLongDate(asset.warrantyExpiryDate) + ")" else "EXPIRED"}**. How can I help you troubleshoot today?"
            )
        )
    }

    fun sendSupportUserMessage(asset: Asset, query: String) {
        val userMsg = Message(role = "user", content = query)
        _chatMessages.value = _chatMessages.value + userMsg
        _chatLoading.value = true

        viewModelScope.launch {
            val status = if (asset.warrantyExpiryDate > System.currentTimeMillis()) {
                val remDays = (asset.warrantyExpiryDate - System.currentTimeMillis()) / (1000 * 60 * 60 * 24)
                "Active (Expires in $remDays days on ${formatLongDate(asset.warrantyExpiryDate)})"
            } else {
                "Expired on ${formatLongDate(asset.warrantyExpiryDate)}"
            }

            val reply = GeminiClient.getTroubleshootingHelp(
                assetName = asset.name,
                brand = asset.brand,
                modelNo = asset.modelNo,
                warrantyStatus = status,
                userQuery = query
            )
            _chatMessages.value = _chatMessages.value + Message(role = "assistant", content = reply)
            _chatLoading.value = false
        }
    }

    fun formatLongDate(millis: Long): String {
        val df = SimpleDateFormat("MMM dd, yyyy", Locale.US)
        return df.format(Date(millis))
    }
}
