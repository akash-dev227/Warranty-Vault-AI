package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Asset
import com.example.data.ServiceRecord
import com.example.ui.AssetViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetDetailScreen(
    viewModel: AssetViewModel,
    asset: Asset,
    onNavigateBack: () -> Unit
) {
    val serviceRecords by viewModel.getServiceRecordsForAsset(asset.id).collectAsState(initial = emptyList())
    val chatMessages by viewModel.chatMessages.collectAsState()
    val chatLoading by viewModel.chatLoading.collectAsState()

    var activeTab by remember { mutableStateOf("Timeline") } // Timeline, AI Support, About Item

    // Form inputs for service logs
    var showAddLogDialog by remember { mutableStateOf(false) }
    var serviceType by remember { mutableStateOf("Repair") }
    var serviceCost by remember { mutableStateOf("") }
    var serviceProvider by remember { mutableStateOf("") }
    var serviceNotes by remember { mutableStateOf("") }

    // Chat queries
    var chatQuery by remember { mutableStateOf("") }

    // Calculate time metrics
    val isExpired = asset.warrantyExpiryDate < System.currentTimeMillis()
    val remainingDaysValue = remember(asset.warrantyExpiryDate) {
        val diff = asset.warrantyExpiryDate - System.currentTimeMillis()
        if (diff < 0) 0L else diff / (1000 * 60 * 60 * 24)
    }

    val totalWarrantyDays = asset.warrantyLengthMonths * 30.4
    val progressPercent = remember(remainingDaysValue) {
        if (isExpired) 0f else (remainingDaysValue / totalWarrantyDays).toFloat().coerceIn(0f, 1f)
    }

    val themeColor = when {
        isExpired -> Color(0xFFEF4444)
        remainingDaysValue <= 90 -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }

    // Trigger AI support reset on launch
    LaunchedEffect(asset.id) {
        viewModel.startSupportChat(asset)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(asset.name) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleFamilyShare(asset) },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(
                            imageVector = if (asset.isFamilyShared) Icons.Default.People else Icons.Default.PersonAdd,
                            contentDescription = "Share",
                            tint = if (asset.isFamilyShared) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.deleteAsset(asset)
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Asset", tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Main Asset Header Card (Basic Cover Progress)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = asset.brand,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = asset.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(themeColor.copy(alpha = 0.15f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isExpired) "Warranty Expired" else "Active Coverage",
                                color = themeColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Progress bar
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { progressPercent },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = themeColor,
                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Purchased: ${viewModel.formatLongDate(asset.purchaseDate)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isExpired) {
                                    "Expired on ${viewModel.formatLongDate(asset.warrantyExpiryDate)}"
                                } else {
                                    "$remainingDaysValue Days left"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColor
                            )
                        }
                    }
                }
            }

            // Tabs Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                TabButton(
                    title = "Timeline",
                    isSelected = activeTab == "Timeline",
                    onClick = { activeTab = "Timeline" },
                    modifier = Modifier.weight(1f)
                )
                TabButton(
                    title = "AI Support",
                    isSelected = activeTab == "AI Support",
                    onClick = { activeTab = "AI Support" },
                    modifier = Modifier.weight(1f)
                )
                TabButton(
                    title = "About Item",
                    isSelected = activeTab == "About Item",
                    onClick = { activeTab = "About Item" },
                    modifier = Modifier.weight(1f)
                )
            }

            // Tab Windows representation
            when (activeTab) {
                "Timeline" -> {
                    Box(modifier = Modifier.weight(1f)) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 80.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Service & Maintenance Timeline",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = { showAddLogDialog = true },
                                        modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Add Service Log", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                            }

                            if (serviceRecords.isEmpty()) {
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.HistoryEdu,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.size(54.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            "No maintenance records logged yet",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            "Log repairs, service visits, or parts replacements to maintain comprehensive ownership timelines.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 24.dp)
                                        )
                                    }
                                }
                            } else {
                                items(serviceRecords) { record ->
                                    ServiceRecordItem(
                                        record = record,
                                        onDelete = { viewModel.deleteServiceRecord(record) }
                                    )
                                }
                            }
                        }
                    }
                }

                "AI Support" -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Support Quick Questions Suggestions chips
                        val helpPrompts = listOf("Helpline phone?", "Troubleshoot common issues", "Warranty extension conditions")
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(helpPrompts) { p ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                                        .clickable {
                                            viewModel.sendSupportUserMessage(asset, p)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(p, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Dialogue list
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(chatMessages) { msg ->
                                val isUser = msg.role == "user"
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(
                                                RoundedCornerShape(
                                                    topStart = 12.dp,
                                                    topEnd = 12.dp,
                                                    bottomStart = if (isUser) 12.dp else 0.dp,
                                                    bottomEnd = if (isUser) 0.dp else 12.dp
                                                )
                                            )
                                            .background(
                                                if (isUser) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                }
                                            )
                                            .padding(10.dp)
                                            .widthIn(max = 280.dp)
                                    ) {
                                        Text(
                                            text = msg.content,
                                            color = if (isUser) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }

                            if (chatLoading) {
                                item {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(6.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("AI Support Advisor is typing...", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        // Query Textfield
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextField(
                                value = chatQuery,
                                onValueChange = { chatQuery = it },
                                placeholder = { Text("Ask troubleshooting query...") },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (chatQuery.trim().isNotEmpty()) {
                                            viewModel.sendSupportUserMessage(asset, chatQuery)
                                            chatQuery = ""
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("support_chat_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                            IconButton(
                                onClick = {
                                    if (chatQuery.trim().isNotEmpty()) {
                                        viewModel.sendSupportUserMessage(asset, chatQuery)
                                        chatQuery = ""
                                    }
                                },
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                                    .size(46.dp)
                                    .testTag("support_chat_send")
                            ) {
                                Icon(Icons.Default.Send, contentDescription = "Query", tint = Color.White)
                            }
                        }
                    }
                }

                "About Item" -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Specification Details", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                        AboutRow(label = "Model ID:", value = asset.modelNo.ifEmpty { "N/A" })
                        AboutRow(label = "Serial Key:", value = asset.serialNo.ifEmpty { "N/A" })
                        AboutRow(label = "Dealer/Seller:", value = asset.seller.ifEmpty { "N/A" })
                        AboutRow(label = "Purchase Price:", value = "$${String.format("%,.2f", asset.purchasePrice)}")
                        AboutRow(label = "Core Category:", value = asset.category)
                        AboutRow(label = "Warranty Term:", value = "${asset.warrantyLengthMonths} Months")

                        if (asset.note.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Warranty & Covered Notes", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = asset.note,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // Add Service Log Dialog
        if (showAddLogDialog) {
            AlertDialog(
                onDismissRequest = { showAddLogDialog = false },
                title = { Text("Log Maintenance Visit") },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Type dropdown simulation
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Repair", "Maintenance", "Replacement").forEach { type ->
                                val isTypeSelected = serviceType == type
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isTypeSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .clickable { serviceType = type }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = type,
                                        color = if (isTypeSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        TextField(
                            value = serviceCost,
                            onValueChange = { serviceCost = it },
                            label = { Text("Service Cost ($)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        TextField(
                            value = serviceProvider,
                            onValueChange = { serviceProvider = it },
                            label = { Text("Service Provider or Specialist") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        TextField(
                            value = serviceNotes,
                            onValueChange = { serviceNotes = it },
                            label = { Text("Repair Details / Notes") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val cost = serviceCost.toDoubleOrNull() ?: 0.0
                            viewModel.addServiceRecord(
                                assetId = asset.id,
                                type = serviceType,
                                cost = cost,
                                provider = serviceProvider,
                                notes = serviceNotes
                            )
                            // reset inputs
                            serviceCost = ""
                            serviceProvider = ""
                            serviceNotes = ""
                            showAddLogDialog = false
                        }
                    ) {
                        Text("Log Details")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddLogDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
fun TabButton(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ServiceRecordItem(
    record: ServiceRecord,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (record.type.lowercase()) {
                        "repair" -> Icons.Default.Handyman
                        "replacement" -> Icons.Default.PublishedWithChanges
                        else -> Icons.Default.Engineering
                    },
                    contentDescription = record.type,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(record.type, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("$${String.format("%,.2f", record.cost)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(modifier = Modifier.height(2.dp))
                if (record.provider.isNotEmpty()) {
                    Text(
                        "Provider: ${record.provider}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (record.notes.isNotEmpty()) {
                    Text(
                        record.notes,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }

            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Close, contentDescription = "Delete record", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
fun AboutRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Text(text = value, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
