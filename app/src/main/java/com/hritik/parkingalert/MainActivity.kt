package com.hritik.parkingalert

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("parking_alerts", "Parking alerts", NotificationManager.IMPORTANCE_HIGH)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        setContent { MaterialTheme { ParkingAlertRoot() } }
    }
}

@Composable
private fun ParkingAlertRoot() {
    val context = LocalContext.current
    val repository = remember { FirebaseRepository() }
    var currentUser by remember { mutableStateOf<AppUser?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var dialog by remember { mutableStateOf("") }
    var showAdminPanel by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (repository.isLoggedIn()) {
            val result = repository.getCurrentUser()
            result.onSuccess { user ->
                currentUser = user
                if (user != null) {
                    startParkingForegroundService(context, user.vehiclePlate)
                }
            }.onFailure { error ->
                dialog = error.localizedMessage ?: "Failed to load user profile"
                repository.logout()
            }
        }
        isLoading = false
    }

    if (isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        if (currentUser == null) {
            AuthScreen(
                repository = repository,
                onLogin = { user ->
                    currentUser = user
                    startParkingForegroundService(context, user.vehiclePlate)
                },
                onMessage = { dialog = it }
            )
        } else {
            if (showAdminPanel && currentUser!!.isAdmin) {
                AdminPanel(
                    repository = repository,
                    onBack = { showAdminPanel = false },
                    onMessage = { dialog = it }
                )
            } else {
                Dashboard(
                    repository = repository,
                    user = currentUser!!,
                    onUserUpdated = { updated ->
                        currentUser = updated
                        startParkingForegroundService(context, updated.vehiclePlate)
                    },
                    onLogout = {
                        repository.logout()
                        currentUser = null
                    },
                    onOpenAdmin = { showAdminPanel = true },
                    onMessage = { dialog = it }
                )
            }
        }
    }

    if (dialog.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("Smart Parking Alert") },
            text = { Text(dialog) },
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text("OK") } }
        )
    }
}

private fun startParkingForegroundService(context: Context, vehiclePlate: String) {
    try {
        val intent = Intent(context, ParkingAlertForegroundService::class.java).apply {
            putExtra("vehiclePlate", vehiclePlate)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    } catch (_: Exception) {}
}

@Composable
private fun AuthScreen(
    repository: FirebaseRepository,
    onLogin: (AppUser) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var isRegister by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var profilePhotoUri by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            profilePhotoUri = saveUriToInternalStorage(context, uri) ?: uri.toString()
        }
    }
    var phone by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var showForgotPassword by remember { mutableStateOf(false) }
    var forgotEmail by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Smart Parking Alert", style = MaterialTheme.typography.headlineLarge)
        Text(if (isRegister) "Create your account" else "Welcome back", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(18.dp))
        if (isRegister) {
            OutlinedTextField(username, { username = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))

            // Profile photo circular cropped preview
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center
            ) {
                if (profilePhotoUri != null) {
                    val modelObj = if (profilePhotoUri!!.startsWith("/")) File(profilePhotoUri!!) else profilePhotoUri
                    AsyncImage(
                        model = modelObj,
                        contentDescription = "Profile Photo Preview",
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Surface(
                        modifier = Modifier.size(96.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                IconButton(
                    onClick = { photoPicker.launch("image/*") },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(32.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                ) {
                    Icon(Icons.Default.Image, contentDescription = "Change Photo", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { photoPicker.launch("image/*") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(if (profilePhotoUri == null) "Add Profile Photo (Optional)" else "Change Profile Photo")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(plate, { plate = it.uppercase(Locale.ROOT) }, label = { Text("Vehicle registration number") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            password,
            { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(18.dp))
        if (isSubmitting) {
            CircularProgressIndicator()
        } else {
            Button(
                onClick = {
                    scope.launch {
                        isSubmitting = true
                        try {
                            if (isRegister) {
                                val result = repository.registerUser(
                                    name = username,
                                    email = email,
                                    password = password,
                                    phoneNumber = phone,
                                    vehicleNumber = plate,
                                    profilePhotoUri = profilePhotoUri
                                )
                                result.onSuccess { user ->
                                    onLogin(user)
                                }.onFailure { error ->
                                    onMessage(error.localizedMessage ?: "Registration failed")
                                }
                            } else {
                                val result = repository.loginUser(email, password)
                                result.onSuccess { user ->
                                    onLogin(user)
                                }.onFailure { error ->
                                    onMessage(error.localizedMessage ?: "Login failed")
                                }
                            }
                        } catch (e: Exception) {
                            onMessage(e.localizedMessage ?: "An unexpected error occurred")
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isRegister) "SIGN UP" else "LOGIN")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { isRegister = !isRegister }) {
                Text(if (isRegister) "Already registered? Login" else "New user? Create account")
            }
            if (!isRegister) {
                TextButton(onClick = { showForgotPassword = true }) {
                    Text("Forgot Password?")
                }
            }
        }
        Text("Secure cloud authentication & role-based access.", style = MaterialTheme.typography.bodySmall)
    }

    if (showForgotPassword) {
        AlertDialog(
            onDismissRequest = { showForgotPassword = false },
            title = { Text("Reset Password") },
            text = {
                Column {
                    Text("Enter your registered email address to receive a secure password reset link.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(forgotEmail, { forgotEmail = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        if (forgotEmail.isBlank()) {
                            onMessage("Please enter your email.")
                            return@launch
                        }
                        val res = repository.sendPasswordReset(forgotEmail)
                        if (res.isSuccess) {
                            onMessage("Password reset email sent successfully.")
                            showForgotPassword = false
                        } else {
                            onMessage("Failed to send reset email: ${res.exceptionOrNull()?.localizedMessage}")
                        }
                    }
                }) { Text("Send Reset Link") }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPassword = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun Dashboard(
    repository: FirebaseRepository,
    user: AppUser,
    onUserUpdated: (AppUser) -> Unit,
    onLogout: () -> Unit,
    onOpenAdmin: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var blockedPlate by remember { mutableStateOf("") }
    var recognizedText by remember { mutableStateOf("") }
    var cameraStatus by remember { mutableStateOf("Capture or select a plate image. AI OCR high-def auto-detects and syncs.") }
    var myBlockedReports by remember { mutableStateOf<List<ParkingRelationModel>>(emptyList()) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var showEnlargedPhoto by remember { mutableStateOf(false) }
    var showEditProfile by remember { mutableStateOf(false) }
    var cameraPhotoUri by remember { mutableStateOf<Uri?>(null) }

    // 24-hour digital clock state (HH:MM:SS)
    var currentTime by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        while (true) {
            currentTime = formatter.format(Date())
            delay(1000)
        }
    }

    DisposableEffect(context) {
        val ttsInstance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("en", "IN")
            }
        }
        tts = ttsInstance
        onDispose {
            ttsInstance.stop()
            ttsInstance.shutdown()
        }
    }

    // Real-time snapshot listener for Hinglish AI voice priority alerts targeting THIS user's vehicle plate
    DisposableEffect(user.vehiclePlate) {
        val registration = repository.listenForParkingAlerts(user.vehiclePlate) { requester, message ->
            val alertMsg = "Vahan $requester: $message"
            postLocalNotification(context, "Smart Parking Alert", alertMsg)
            tts?.speak(alertMsg, TextToSpeech.QUEUE_FLUSH, null, null)
        }
        onDispose {
            registration.remove()
        }
    }

    // Check for unread priority alerts immediately on dashboard load
    LaunchedEffect(user.vehiclePlate) {
        val unreadResult = repository.getUnreadAlertsForPlate(user.vehiclePlate)
        unreadResult.onSuccess { unreadList ->
            for (alert in unreadList) {
                val requester = alert["requesterPlate"] as? String ?: "Unknown Vahan"
                val message = alert["message"] as? String ?: "Kripya dhyan dijiye. Aapki gaadi rasta rok rahi hai."
                val alertMsg = "Vahan $requester: $message"
                postLocalNotification(context, "Smart Parking Alert", alertMsg)
                tts?.speak(alertMsg, TextToSpeech.QUEUE_FLUSH, null, null)
            }
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // High-Resolution Camera Capture Launcher (TakePicture) for 100% accurate AI OCR
    val highResCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && cameraPhotoUri != null) {
            cameraStatus = "AI High-Definition OCR analyzing license plate…"
            try {
                val image = InputImage.fromFilePath(context, cameraPhotoUri!!)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        recognizedText = result.text
                        val plateGuess = extractPlate(result.text)
                        if (plateGuess.isNotBlank()) {
                            blockedPlate = plateGuess
                            val own = normalizePlate(user.vehiclePlate)
                            val blocked = normalizePlate(plateGuess)
                            if (blocked == own) {
                                cameraStatus = "Detected your own vehicle plate. Cannot report."
                                recognizer.close()
                            } else {
                                scope.launch {
                                    val res = repository.saveParkingRelation(
                                        blockingPlate = own,
                                        blockedPlate = blocked,
                                        photoText = recognizedText
                                    )
                                    res.onSuccess {
                                        cameraStatus = "HD Plate $blocked detected & synced to cloud!"
                                        blockedPlate = ""
                                        recognizedText = ""
                                    }.onFailure { err ->
                                        cameraStatus = "Cloud sync failed: ${err.localizedMessage}"
                                    }
                                    recognizer.close()
                                }
                            }
                        } else if (result.text.isNotBlank()) {
                            cameraStatus = "Text read, but plate format uncertain. Verify below."
                            recognizer.close()
                        } else {
                            cameraStatus = "No text found in photo. Enter plate manually."
                            recognizer.close()
                        }
                    }
                    .addOnFailureListener {
                        cameraStatus = "Could not read HD photo. Enter plate manually."
                        recognizer.close()
                    }
            } catch (e: Exception) {
                cameraStatus = "Error loading HD photo: ${e.localizedMessage}"
            }
        } else {
            cameraStatus = "No photo captured. You can enter the plate manually."
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) {
            cameraStatus = "No image selected. You can enter the plate manually."
        } else {
            cameraStatus = "AI OCR analyzing gallery image…"
            try {
                val image = InputImage.fromFilePath(context, uri)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        recognizedText = result.text
                        val plateGuess = extractPlate(result.text)
                        if (plateGuess.isNotBlank()) {
                            blockedPlate = plateGuess
                            val own = normalizePlate(user.vehiclePlate)
                            val blocked = normalizePlate(plateGuess)
                            if (blocked == own) {
                                cameraStatus = "Detected your own vehicle plate. Cannot report."
                                recognizer.close()
                            } else {
                                scope.launch {
                                    val res = repository.saveParkingRelation(
                                        blockingPlate = own,
                                        blockedPlate = blocked,
                                        photoText = recognizedText
                                    )
                                    res.onSuccess {
                                        cameraStatus = "Plate $blocked detected & synced to cloud!"
                                        blockedPlate = ""
                                        recognizedText = ""
                                    }.onFailure { err ->
                                        cameraStatus = "Cloud sync failed: ${err.localizedMessage}"
                                    }
                                    recognizer.close()
                                }
                            }
                        } else if (result.text.isNotBlank()) {
                            cameraStatus = "Text read, but plate format uncertain. Verify below."
                            recognizer.close()
                        } else {
                            cameraStatus = "No text found in image. Enter plate manually."
                            recognizer.close()
                        }
                    }
                    .addOnFailureListener {
                        cameraStatus = "Could not read gallery image. Enter plate manually."
                        recognizer.close()
                    }
            } catch (e: Exception) {
                cameraStatus = "Error loading image: ${e.localizedMessage}"
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Smart Parking Alert", style = MaterialTheme.typography.headlineMedium)
                Text("Welcome, ${user.username}")
            }
            IconButton(onClick = { showEditProfile = true }) {
                Icon(Icons.Default.Edit, contentDescription = "Edit Profile", tint = MaterialTheme.colorScheme.primary)
            }
            if (user.isAdmin) {
                IconButton(onClick = onOpenAdmin) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin Panel", tint = MaterialTheme.colorScheme.primary)
                }
            }
            IconButton(onClick = onLogout) {
                Icon(Icons.Default.Logout, contentDescription = "Logout")
            }
        }

        // 24-Hour Digital Clock Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("System Time (24H):", style = MaterialTheme.typography.titleMedium)
                Text(currentTime.ifBlank { "00:00:00" }, style = MaterialTheme.typography.headlineMedium)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!user.profilePhotoUri.isNullOrBlank()) {
                    val avatarModel = if (user.profilePhotoUri!!.startsWith("/")) File(user.profilePhotoUri!!) else user.profilePhotoUri
                    AsyncImage(
                        model = avatarModel,
                        contentDescription = "Profile Photo",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable { showEnlargedPhoto = true }
                    )
                    Spacer(Modifier.width(16.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("My Registered Vehicle", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(user.vehiclePlate, style = MaterialTheme.typography.headlineSmall)
                    Text("Phone: ${user.phone}", style = MaterialTheme.typography.bodySmall)
                    Text("Email: ${user.email}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Report Blocking Vehicle", style = MaterialTheme.typography.titleLarge)
                Text("Capture high-def photo or select plate image. AI HD OCR instantly detects and syncs.", style = MaterialTheme.typography.bodyMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        try {
                            val photoFile = File(context.cacheDir, "plate_${System.currentTimeMillis()}.jpg")
                            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                            cameraPhotoUri = uri
                            highResCameraLauncher.launch(uri)
                        } catch (e: Exception) {
                            cameraStatus = "Could not launch camera: ${e.localizedMessage}"
                        }
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("CAPTURE HD PHOTO")
                    }
                    OutlinedButton(onClick = { galleryLauncher.launch("image/*") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Image, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("GALLERY")
                    }
                }
                Text(cameraStatus, style = MaterialTheme.typography.bodySmall)
                if (recognizedText.isNotBlank()) {
                    Text("AI OCR Text: $recognizedText", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    blockedPlate,
                    { blockedPlate = it.uppercase(Locale.ROOT) },
                    label = { Text("Blocked Vehicle Plate (Manual Entry)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                } else {
                    Button(
                        enabled = blockedPlate.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                val blocked = normalizePlate(blockedPlate)
                                val own = normalizePlate(user.vehiclePlate)
                                if (blocked == own) {
                                    onMessage("You cannot report your own vehicle as blocked.")
                                    isSaving = false
                                    return@launch
                                }
                                val result = repository.saveParkingRelation(
                                    blockingPlate = own,
                                    blockedPlate = blocked,
                                    photoText = recognizedText
                                )
                                result.onSuccess {
                                    blockedPlate = ""
                                    recognizedText = ""
                                    onMessage("Blocking report successfully synced to cloud!")
                                }.onFailure { err ->
                                    onMessage("Failed to save report: ${err.localizedMessage}")
                                }
                                isSaving = false
                            }
                        }
                    ) {
                        Text("SAVE REPORT MANUALLY")
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vehicle Exit & Movement Request", style = MaterialTheme.typography.titleLarge)
                Text("Notify the blocking driver via Hindi AI voice push alert or initiate a direct phone call.", style = MaterialTheme.typography.bodyMedium)

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            val blockersResult = repository.getActiveBlockersForPlate(user.vehiclePlate)
                            blockersResult.onSuccess { activeMatches ->
                                if (activeMatches.isEmpty()) {
                                    onMessage("No active blocking reports found for your vehicle plate (${user.vehiclePlate}).")
                                } else {
                                    var sentCount = 0
                                    for (relation in activeMatches) {
                                        val alertRes = repository.sendParkingAlert(
                                            targetPlate = relation.blockingPlate,
                                            requesterPlate = user.vehiclePlate
                                        )
                                        if (alertRes.isSuccess) {
                                            sentCount++
                                        }
                                    }
                                    if (sentCount > 0) {
                                        onMessage("Hindi AI push alert successfully delivered to blocking driver!")
                                        postLocalNotification(context, "स्मार्ट पार्किंग अलर्ट", "वाहन हटाने के लिए अनुरोध भेजा गया है।")
                                    } else {
                                        onMessage("Failed to send push alert.")
                                    }
                                }
                            }.onFailure { err ->
                                onMessage("Could not check reports: ${err.localizedMessage}")
                            }
                        }
                    }
                ) {
                    Icon(Icons.Default.DirectionsCar, null)
                    Spacer(Modifier.width(8.dp))
                    Text("NOTIFY BLOCKING DRIVER (HINDI AI)")
                }

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            val blockersResult = repository.getActiveBlockersForPlate(user.vehiclePlate)
                            blockersResult.onSuccess { activeMatches ->
                                var blockingPhone: String? = null
                                for (relation in activeMatches) {
                                    val phone = repository.getPhoneForVehicle(relation.blockingPlate)
                                    if (!phone.isNullOrBlank()) {
                                        blockingPhone = phone
                                        break
                                    }
                                }
                                if (!blockingPhone.isNullOrBlank()) {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$blockingPhone"))
                                    context.startActivity(dialIntent)
                                } else {
                                    onMessage("Phone number for blocking driver not found.")
                                }
                            }
                        }
                    }
                ) {
                    Text("CALL BLOCKING DRIVER")
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Active Reported Blockages", style = MaterialTheme.typography.titleMedium)
                Text("Manage and resolve parking blockages reported by you.", style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = {
                        scope.launch {
                            val result = repository.getBlockedByMe(user.vehiclePlate)
                            result.onSuccess { rows ->
                                myBlockedReports = rows
                                if (rows.isEmpty()) {
                                    onMessage("No active cloud reports found.")
                                }
                            }.onFailure { err ->
                                onMessage("Could not load reports: ${err.localizedMessage}")
                            }
                        }
                    }
                ) {
                    Text("LOAD ACTIVE REPORTS")
                }

                myBlockedReports.forEach { relation ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Blocked Vehicle: ${relation.blockedPlate}", style = MaterialTheme.typography.titleSmall)
                                Text("Expires in < 12 hrs", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        val deleteRes = repository.deleteParkingRelation(relation.id)
                                        deleteRes.onSuccess {
                                            myBlockedReports = myBlockedReports.filter { it.id != relation.id }
                                            onMessage("Blocking report resolved & removed.")
                                        }.onFailure { err ->
                                            onMessage("Failed to remove report: ${err.localizedMessage}")
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Resolve & Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Text("All reports automatically expire after 12 hours.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Park responsibly. Always verify license plate numbers before notifying.", style = MaterialTheme.typography.bodySmall)
    }

    // Full-screen Image Viewer Dialog for Profile Photo
    if (showEnlargedPhoto && !user.profilePhotoUri.isNullOrBlank()) {
        val enlargedModel = if (user.profilePhotoUri!!.startsWith("/")) File(user.profilePhotoUri!!) else user.profilePhotoUri
        AlertDialog(
            onDismissRequest = { showEnlargedPhoto = false },
            title = { Text("Profile Photo") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = enlargedModel,
                        contentDescription = "Enlarged Profile Photo",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showEnlargedPhoto = false }) { Text("Close") }
            }
        )
    }

    // Edit Profile Dialog
    if (showEditProfile) {
        EditProfileDialog(
            repository = repository,
            user = user,
            onDismiss = { showEditProfile = false },
            onUpdated = { updatedUser ->
                onUserUpdated(updatedUser)
            },
            onMessage = onMessage
        )
    }
}

@Composable
private fun EditProfileDialog(
    repository: FirebaseRepository,
    user: AppUser,
    onDismiss: () -> Unit,
    onUpdated: (AppUser) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var username by remember { mutableStateOf(user.username) }
    var phone by remember { mutableStateOf(user.phone) }
    var plate by remember { mutableStateOf(user.vehiclePlate) }
    var profilePhotoUri by remember { mutableStateOf(user.profilePhotoUri) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            profilePhotoUri = saveUriToInternalStorage(context, uri) ?: uri.toString()
        }
    }
    var isUpdating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center
                ) {
                    if (profilePhotoUri != null) {
                        val editModel = if (profilePhotoUri!!.startsWith("/")) File(profilePhotoUri!!) else profilePhotoUri
                        AsyncImage(
                            model = editModel,
                            contentDescription = "Profile Photo",
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(80.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                            }
                        }
                    }
                    IconButton(
                        onClick = { photoPicker.launch("image/*") },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(28.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                    }
                }

                OutlinedTextField(username, { username = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(plate, { plate = it.uppercase(Locale.ROOT) }, label = { Text("Vehicle registration number") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            if (isUpdating) {
                CircularProgressIndicator()
            } else {
                TextButton(onClick = {
                    scope.launch {
                        isUpdating = true
                        val res = repository.updateUserProfile(
                            uid = user.uid,
                            username = username,
                            phoneNumber = phone,
                            vehicleNumber = plate,
                            profilePhotoUri = profilePhotoUri
                        )
                        res.onSuccess { updatedUser ->
                            onUpdated(updatedUser)
                            onMessage("Profile updated successfully!")
                            onDismiss()
                        }.onFailure { err ->
                            onMessage("Failed to update profile: ${err.localizedMessage}")
                        }
                        isUpdating = false
                    }
                }) { Text("Save Changes") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AdminPanel(
    repository: FirebaseRepository,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    var users by remember { mutableStateOf<List<AppUser>>(emptyList()) }
    var relations by remember { mutableStateOf<List<ParkingRelationModel>>(emptyList()) }
    var selectedTab by remember { mutableStateOf(0) } // 0: Users, 1: Blocked Vehicle Data
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val userRes = repository.getAllUsers()
        userRes.onSuccess { users = it }
        val relRes = repository.getAllParkingRelations()
        relRes.onSuccess { relations = it }
        isLoading = false
    }

    val filteredUsers = users.filter {
        it.username.contains(searchQuery, true) ||
        it.email.contains(searchQuery, true) ||
        it.vehiclePlate.contains(searchQuery, true)
    }

    val filteredRelations = relations.filter {
        it.blockedPlate.contains(searchQuery, true) ||
        it.blockingPlate.contains(searchQuery, true) ||
        it.photoText.contains(searchQuery, true)
    }

    val totalUsers = users.size
    val activeUsers = users.count { it.status == "active" }
    val suspendedUsers = users.count { it.status == "suspended" }
    val blockedUsers = users.count { it.status == "blocked" }
    val totalRelations = relations.size

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Admin Control Panel", style = MaterialTheme.typography.headlineMedium)
            Button(onClick = onBack) { Text("Back to App") }
        }

        // Admin Dashboard Stats Card
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("System Statistics", style = MaterialTheme.typography.titleMedium)
                Text("Total Registered Users: $totalUsers (Active: $activeUsers, Suspended: $suspendedUsers, Blocked: $blockedUsers)")
                Text("Total Vehicle Blocked Reports: $totalRelations")
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { selectedTab = 0 },
                colors = ButtonDefaults.buttonColors(containerColor = if (selectedTab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.weight(1f)
            ) {
                Text("Manage Users", color = if (selectedTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = { selectedTab = 1 },
                colors = ButtonDefaults.buttonColors(containerColor = if (selectedTab == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.weight(1f)
            ) {
                Text("Manage Blocked Data", color = if (selectedTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text(if (selectedTab == 0) "Search users by name, email, vehicle" else "Search blocked data by plate") },
            modifier = Modifier.fillMaxWidth()
        )

        if (isLoading) {
            Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (selectedTab == 0) {
            Text("Registered Users Management", style = MaterialTheme.typography.titleMedium)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredUsers) { appUser ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Name: ${appUser.username} (${if (appUser.isAdmin) "Admin" else "User"})", style = MaterialTheme.typography.titleSmall)
                            Text("Email: ${appUser.email}")
                            Text("Vehicle: ${appUser.vehiclePlate} | Phone: ${appUser.phone}")
                            Text("Status: ${appUser.status.uppercase(Locale.ROOT)}", color = if (appUser.status == "active") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)

                            Row(
                                modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.End),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (appUser.status != "suspended") {
                                    TextButton(onClick = {
                                        scope.launch {
                                            val res = repository.updateUserStatus(appUser.uid, "suspended")
                                            res.onSuccess {
                                                users = repository.getAllUsers().getOrDefault(users)
                                                onMessage("User suspended.")
                                            }
                                            res.onFailure {
                                                onMessage("Failed: ${it.localizedMessage}. Check Firestore Rules.")
                                            }
                                        }
                                    }) { Text("Suspend", color = MaterialTheme.colorScheme.tertiary) }
                                }
                                if (appUser.status != "blocked") {
                                    TextButton(onClick = {
                                        scope.launch {
                                            val res = repository.updateUserStatus(appUser.uid, "blocked")
                                            res.onSuccess {
                                                users = repository.getAllUsers().getOrDefault(users)
                                                onMessage("User blocked.")
                                            }
                                            res.onFailure {
                                                onMessage("Failed: ${it.localizedMessage}. Check Firestore Rules.")
                                            }
                                        }
                                    }) { Text("Block", color = MaterialTheme.colorScheme.error) }
                                }
                                if (appUser.status != "active") {
                                    TextButton(onClick = {
                                        scope.launch {
                                            val res = repository.updateUserStatus(appUser.uid, "active")
                                            res.onSuccess {
                                                users = repository.getAllUsers().getOrDefault(users)
                                                onMessage("User activated.")
                                            }
                                            res.onFailure {
                                                onMessage("Failed: ${it.localizedMessage}. Check Firestore Rules.")
                                            }
                                        }
                                    }) { Text("Unblock", color = MaterialTheme.colorScheme.primary) }
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        val res = repository.deleteUserAccount(appUser.uid)
                                        res.onSuccess {
                                            users = users.filter { u -> u.uid != appUser.uid }
                                            val relRes = repository.getAllParkingRelations()
                                            relRes.onSuccess { relations = it }
                                            onMessage("User deleted from Firebase.")
                                        }
                                        res.onFailure {
                                            onMessage("Failed to delete user: ${it.localizedMessage}. Check Firestore Rules.")
                                        }
                                    }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete User", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Text("Vehicle Blocked Data Management", style = MaterialTheme.typography.titleMedium)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredRelations) { relation ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Blocked Vehicle: ${relation.blockedPlate}", style = MaterialTheme.typography.titleSmall)
                                Text("Blocking Vehicle: ${relation.blockingPlate}", style = MaterialTheme.typography.bodySmall)
                                Text("Details: ${relation.photoText}", style = MaterialTheme.typography.bodySmall)
                                Text("Active: ${relation.active}", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    val deleteRes = repository.deleteParkingRelation(relation.id)
                                    deleteRes.onSuccess {
                                        relations = relations.filter { it.id != relation.id }
                                        onMessage("Blocked report deleted from Firebase.")
                                    }
                                    deleteRes.onFailure {
                                        onMessage("Failed to delete: ${it.localizedMessage}")
                                    }
                                }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Blocked Data", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun saveUriToInternalStorage(context: Context, uri: Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val file = File(context.filesDir, "profile_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { outputStream ->
            inputStream.copyTo(outputStream)
        }
        file.absolutePath
    } catch (_: Exception) {
        null
    }
}

private fun normalizePlate(value: String): String = value.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")

private fun extractPlate(text: String): String {
    val cleanedText = text.uppercase(Locale.ROOT)

    // Split into tokens, keeping only alphanumeric characters per token
    val tokens = cleanedText.split(Regex("[\\s\\n\\t\\r,._-]+"))
        .map { it.replace(Regex("[^A-Z0-9]"), "") }
        .filter { it.isNotBlank() }

    // 1. Check individual tokens (e.g. "MH12AB1234")
    for (token in tokens) {
        if (token.length in 4..12 && token.any { it.isDigit() } && token.any { it.isLetter() }) {
            return token
        }
    }

    // 2. Check combinations of adjacent tokens (e.g. "0269" + "LKL" -> "0269LKL")
    for (i in 0 until tokens.size - 1) {
        val combined = tokens[i] + tokens[i+1]
        if (combined.length in 5..12 && combined.any { it.isDigit() } && combined.any { it.isLetter() }) {
            return combined
        }
    }

    // 3. Fallback: entire alphanumeric string if valid length
    val allAlphaNum = cleanedText.replace(Regex("[^A-Z0-9]"), "")
    if (allAlphaNum.length in 4..12 && allAlphaNum.any { it.isDigit() } && allAlphaNum.any { it.isLetter() }) {
        return allAlphaNum
    }

    // 4. Ultimate fallback: whatever alphanumeric text was found
    return allAlphaNum.take(10)
}

private fun postLocalNotification(context: Context, title: String, body: String) {
    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val notification = NotificationCompat.Builder(context, "parking_alerts")
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .build()
    (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
}
