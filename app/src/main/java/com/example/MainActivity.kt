package com.example

import android.app.Application
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDatabase
import com.example.data.ConnectionDevice
import com.example.data.ConnectionRepository
import com.example.network.ConnectionState
import com.example.ui.theme.MyApplicationTheme
import com.example.utils.SERVER_PYTHON_SCRIPT
import com.example.viewmodel.RemoteControlViewModel
import com.example.viewmodel.RemoteControlViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Setup Room database and repository
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = ConnectionRepository(database.connectionDao())
        
        setContent {
            MyApplicationTheme {
                val viewModel: RemoteControlViewModel = viewModel(
                    factory = RemoteControlViewModelFactory(application, repository)
                )
                
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RemoteControlApp(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteControlApp(viewModel: RemoteControlViewModel) {
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SettingsCell,
                            contentDescription = "App Icon Logo",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Remote Trackpad",
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    // Quick status badge
                    val badgeColor = when (connectionState) {
                        is ConnectionState.Connected -> Color(0xFF10B981) // Green
                        is ConnectionState.Connecting -> Color(0xFFF59E0B) // Amber
                        else -> Color(0xFFEF4444) // Red
                    }
                    val badgeText = when (connectionState) {
                        is ConnectionState.Connected -> "Connected"
                        is ConnectionState.Connecting -> "Connecting"
                        else -> "Offline"
                    }
                    
                    Box(
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = 0.2f))
                            .border(1.dp, badgeColor, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(badgeColor, CircleShape)
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val state = connectionState) {
                is ConnectionState.Connected -> {
                    ControllerScreen(
                        hostIp = state.ip,
                        port = state.port,
                        viewModel = viewModel
                    )
                }
                else -> {
                    SetupScreen(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun SetupScreen(viewModel: RemoteControlViewModel) {
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val savedDevices by viewModel.savedDevices.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    
    var ipAddress by remember { mutableStateOf("") }
    var portString by remember { mutableStateOf("8080") }
    var hostName by remember { mutableStateOf("") }
    
    var showExplanation by remember { mutableStateOf(false) }
    
    // Auto populate fields if there is a recently used device
    LaunchedEffect(savedDevices) {
        if (savedDevices.isNotEmpty() && ipAddress.isEmpty()) {
            val lastUsed = savedDevices.first()
            ipAddress = lastUsed.ipAddress
            portString = lastUsed.port.toString()
            hostName = lastUsed.name
        }
    }
    
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Connect to Laptop/PC",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    OutlinedTextField(
                        value = hostName,
                        onValueChange = { hostName = it },
                        label = { Text("Computer Name (Optional)") },
                        placeholder = { Text("e.g. Emmanuel's MacBook") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pc_name_input"),
                        leadingIcon = { Icon(Icons.Default.Devices, contentDescription = null) },
                        singleLine = true
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = ipAddress,
                            onValueChange = { ipAddress = it },
                            label = { Text("IP Address") },
                            placeholder = { Text("e.g. 192.168.1.15") },
                            modifier = Modifier
                                .weight(2f)
                                .testTag("ip_input"),
                            leadingIcon = { Icon(Icons.Default.Wifi, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            )
                        )
                        
                        OutlinedTextField(
                            value = portString,
                            onValueChange = { portString = it },
                            label = { Text("Port") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("port_input"),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            )
                        )
                    }
                    
                    Button(
                        onClick = {
                            val portValue = portString.toIntOrNull() ?: 8080
                            if (ipAddress.isNotBlank()) {
                                viewModel.connectDevice(hostName, ipAddress, portValue)
                            } else {
                                Toast.makeText(context, "Please enter an IP address", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("connect_button"),
                        enabled = connectionState !is ConnectionState.Connecting,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (connectionState is ConnectionState.Connecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null)
                                Text("Connect", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    
                    if (connectionState is ConnectionState.Error) {
                        Text(
                            text = (connectionState as ConnectionState.Error).message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showExplanation = !showExplanation }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Help,
                        contentDescription = "Setup Guide Icon",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "First time setup? How to make it work",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Icon(
                    imageVector = if (showExplanation) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null
                )
            }
        }
        
        item {
            AnimatedVisibility(visible = showExplanation) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Follow these simple steps:",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        
                        Text(
                            text = "1. Make sure your laptop/PC and phone are connected to the SAME Wi-Fi network.\n" +
                                   "2. Download and install Python on your computer.\n" +
                                   "3. Open your computer terminal/command prompt and run:\n" +
                                   "   pip install pyautogui",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        
                        Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "4. Copy & Run Server Script:",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(SERVER_PYTHON_SCRIPT))
                                    Toast.makeText(context, "Python server script copied!", Toast.LENGTH_SHORT).show()
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(32.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text("Copy Script", fontSize = 11.sp)
                                }
                            }
                        }
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = SERVER_PYTHON_SCRIPT,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                ),
                                color = Color(0xFF22D3EE),
                                maxLines = 10,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        
                        Text(
                            text = "Save that script as 'remote_server.py' and run it using 'python remote_server.py'. The terminal will display the IP address to type in above!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        
        item {
            Text(
                text = "Saved Connections",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        
        if (savedDevices.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Computer,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                        )
                        Text(
                            text = "No saved connections yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        } else {
            items(savedDevices, key = { it.id }) { device ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_device_card_${device.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = device.name,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${device.ipAddress}:${device.port}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.connectDevice(device.name, device.ipAddress, device.port)
                                },
                                modifier = Modifier.testTag("quick_connect_${device.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Quick Connect",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            
                            IconButton(
                                onClick = { viewModel.deleteDevice(device) },
                                modifier = Modifier.testTag("delete_${device.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete device logs",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ControllerScreen(hostIp: String, port: Int, viewModel: RemoteControlViewModel) {
    var selectedTab by remember { mutableStateOf(0) }
    
    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
            shape = RoundedCornerShape(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Controlling:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                    Text(
                        text = "$hostIp:$port",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace
                    )
                }
                
                Button(
                    onClick = { viewModel.disconnectDevice() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Disconnect", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(4.dp))
        
        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Touchpad", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.Gesture, contentDescription = null) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Keyboard", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.Keyboard, contentDescription = null) }
            )
        }
        
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (selectedTab == 0) {
                TouchpadPane(viewModel = viewModel)
            } else {
                KeyboardPane(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun TouchpadPane(viewModel: RemoteControlViewModel) {
    val sensitivity by viewModel.sensitivityState.collectAsStateWithLifecycle()
    
    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    var isTouching by remember { mutableStateOf(false) }
    
    // Hidden keyboard textField trigger
    var textValue by remember { mutableStateOf(TextFieldValue(" ")) }
    val focusRequester = remember { FocusRequester() }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sensitivity control
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(
                text = "Mouse Sensitivity: ${String.format("%.1f", sensitivity)}x",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = sensitivity,
                onValueChange = { viewModel.updateSensitivity(it) },
                valueRange = 0.5f..3.0f,
                modifier = Modifier.weight(1f)
            )
        }
        
        // Hidden text field to capture soft keyboard events
        BasicTextField(
            value = textValue,
            onValueChange = { newValue ->
                val oldText = textValue.text
                val newText = newValue.text
                if (newText.length < oldText.length) {
                    viewModel.sendKey("backspace")
                } else if (newText.length > oldText.length) {
                    val diff = newText.substring(oldText.length - (oldText.length - newValue.selection.start))
                    if (diff.isNotEmpty()) {
                        if (diff == "\n") {
                            viewModel.sendKey("enter")
                        } else {
                            viewModel.sendText(diff)
                        }
                    }
                }
                textValue = TextFieldValue(" ", TextRange(1))
            },
            modifier = Modifier
                .size(1.dp)
                .focusRequester(focusRequester)
                .alpha(0f)
        )
        
        // Touchpad + Scroll area row
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Touchpad box
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF020617)) // Slate darkest background
                    .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .pointerInput(sensitivity) {
                        detectTapGestures(
                            onTap = { offset ->
                                viewModel.sendMouseClick("L")
                            },
                            onDoubleTap = { offset ->
                                viewModel.sendMouseClick("DOUBLE")
                            },
                            onLongPress = { offset ->
                                viewModel.sendMouseClick("R")
                            }
                        )
                    }
                    .pointerInput(sensitivity) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                touchPoint = offset
                                isTouching = true
                            },
                            onDragEnd = {
                                isTouching = false
                                touchPoint = null
                            },
                            onDragCancel = {
                                isTouching = false
                                touchPoint = null
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                viewModel.sendMouseMove(dragAmount.x, dragAmount.y)
                                touchPoint = change.position
                            }
                        )
                    }
            ) {
                // Glow trailing render inside canvas
                if (isTouching && touchPoint != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color(0xFF06B6D4), // Cyan neon aura
                            radius = 60f,
                            center = touchPoint!!,
                            alpha = 0.35f
                        )
                        drawCircle(
                            color = Color(0xFF3B82F6), // Blue inner core
                            radius = 18f,
                            center = touchPoint!!,
                            alpha = 0.8f
                        )
                    }
                }
                
                // Guidance text inside the trackpad
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "DRAG TO MOVE CURSOR",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        fontWeight = FontWeight.SemiBold
                    )
                    
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap to click • Long-press to Right-click \nDouble-tap to double click",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            textAlign = TextAlign.Center,
                            lineHeight = 16.sp
                        )
                    }
                    
                    Text(
                        text = "TOUCHPAD CANVAS",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            
            // Scroll strip control
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1E293B))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    .pointerInput(sensitivity) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                viewModel.sendScroll(-dragAmount.y / 6f)
                            }
                        )
                    },
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Scroll up indicator",
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 8.dp)
                )
                
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.UnfoldMore,
                        contentDescription = "Scroll Wheel",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "S\nC\nR\nO\nL\nL",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                        lineHeight = 11.sp
                    )
                }
                
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Scroll down indicator",
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }
        
        // Mouse Left/Right Click Bottom Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { viewModel.sendMouseClick("L") },
                modifier = Modifier
                    .weight(2f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Left Click", fontWeight = FontWeight.Bold)
            }
            
            Button(
                onClick = { viewModel.sendMouseClick("R") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
            ) {
                Text("Right", fontWeight = FontWeight.Bold)
            }
        }
        
        // Floating toggle for Soft Keyboard
        Button(
            onClick = { focusRequester.requestFocus() },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Keyboard, contentDescription = null)
                Text("Show On-Screen Keyboard", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun KeyboardPane(viewModel: RemoteControlViewModel) {
    val ctrlHeld by viewModel.ctrlHeldState.collectAsStateWithLifecycle()
    val altHeld by viewModel.altHeldState.collectAsStateWithLifecycle()
    val shiftHeld by viewModel.shiftHeldState.collectAsStateWithLifecycle()
    val winHeld by viewModel.winHeldState.collectAsStateWithLifecycle()
    
    // Hidden text field trigger 2 (for raw typings)
    var textValue2 by remember { mutableStateOf(TextFieldValue(" ")) }
    val focusRequester2 = remember { FocusRequester() }
    
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            BasicTextField(
                value = textValue2,
                onValueChange = { newValue ->
                    val oldText = textValue2.text
                    val newText = newValue.text
                    if (newText.length < oldText.length) {
                        viewModel.sendKey("backspace")
                    } else if (newText.length > oldText.length) {
                        val diff = newText.substring(oldText.length - (oldText.length - newValue.selection.start))
                        if (diff.isNotEmpty()) {
                            if (diff == "\n") {
                                viewModel.sendKey("enter")
                            } else {
                                viewModel.sendText(diff)
                            }
                        }
                    }
                    textValue2 = TextFieldValue(" ", TextRange(1))
                },
                modifier = Modifier
                    .size(1.dp)
                    .focusRequester(focusRequester2)
                    .alpha(0f)
            )
            
            // Raw text typing panel
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Standard Keyboard Typing",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Press button below to trigger smartphone keyboard and type directly to your computer.",
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { focusRequester2.requestFocus() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Keyboard, contentDescription = null)
                            Text("Type with Keyboard", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        
        item {
            // Modifiers state holds
            Text(
                text = "Modifier Locks",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModifierToggle(text = "Ctrl", isHeld = ctrlHeld, onToggle = { viewModel.toggleCtrl() }, modifier = Modifier.weight(1f))
                ModifierToggle(text = "Alt", isHeld = altHeld, onToggle = { viewModel.toggleAlt() }, modifier = Modifier.weight(1f))
                ModifierToggle(text = "Shift", isHeld = shiftHeld, onToggle = { viewModel.toggleShift() }, modifier = Modifier.weight(1f))
                ModifierToggle(text = "Cmd/Win", isHeld = winHeld, onToggle = { viewModel.toggleWin() }, modifier = Modifier.weight(1f))
            }
        }
        
        item {
            // General quick action keys
            Text(
                text = "Quick Navigation Actions",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionButton(text = "Esc", onClick = { viewModel.sendKey("esc") }, modifier = Modifier.weight(1f))
                    ActionButton(text = "Space", onClick = { viewModel.sendKey("space") }, modifier = Modifier.weight(1f))
                    ActionButton(text = "Tab", onClick = { viewModel.sendKey("tab") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionButton(text = "Enter", icon = Icons.Default.KeyboardReturn, onClick = { viewModel.sendKey("enter") }, modifier = Modifier.weight(1f))
                    ActionButton(text = "Backspace", icon = Icons.Default.Backspace, onClick = { viewModel.sendKey("backspace") }, modifier = Modifier.weight(1f))
                }
            }
        }
        
        item {
            // Direct Directional Keys
            Text(
                text = "Arrow Keys Pad",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionButton(icon = Icons.Default.KeyboardArrowUp, onClick = { viewModel.sendKey("up") }, modifier = Modifier.size(56.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        ActionButton(icon = Icons.Default.KeyboardArrowLeft, onClick = { viewModel.sendKey("left") }, modifier = Modifier.size(56.dp))
                        Spacer(modifier = Modifier.size(56.dp))
                        ActionButton(icon = Icons.Default.KeyboardArrowRight, onClick = { viewModel.sendKey("right") }, modifier = Modifier.size(56.dp))
                    }
                    ActionButton(icon = Icons.Default.KeyboardArrowDown, onClick = { viewModel.sendKey("down") }, modifier = Modifier.size(56.dp))
                }
            }
        }
        
        item {
            // Modern Media Controller Grid
            Text(
                text = "Media Controls",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionButton(icon = Icons.Default.VolumeMute, text = "Mute", onClick = { viewModel.sendKey("volumemute") }, modifier = Modifier.weight(1f))
                ActionButton(icon = Icons.Default.VolumeDown, text = "Vol -", onClick = { viewModel.sendKey("volumedown") }, modifier = Modifier.weight(1f))
                ActionButton(icon = Icons.Default.VolumeUp, text = "Vol +", onClick = { viewModel.sendKey("volumeup") }, modifier = Modifier.weight(1f))
                ActionButton(icon = Icons.Default.PlayArrow, text = "Play", onClick = { viewModel.sendKey("playpause") }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ModifierToggle(text: String, isHeld: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isHeld) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(150)
    )
    val contentColor by animateColorAsState(
        targetValue = if (isHeld) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(150)
    )
    
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .clickable(onClick = onToggle)
            .border(
                1.dp,
                if (isHeld) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                RoundedCornerShape(8.dp)
            )
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isHeld) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(Color(0xFF22D3EE), CircleShape)
                )
            }
            Text(
                text = text,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = contentColor
            )
        }
    }
}

@Composable
fun ActionButton(
    text: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
        border = borderStroke()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.wrapContentSize()
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = text ?: "Key Action Icon",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (text != null) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun borderStroke() = androidx.compose.foundation.BorderStroke(
    width = 1.dp,
    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
)
