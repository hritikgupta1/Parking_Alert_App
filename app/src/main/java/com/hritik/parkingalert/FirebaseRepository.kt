package com.hritik.parkingalert

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class ParkingRelationModel(
    val id: String = "",
    val blockingPlate: String = "",
    val blockedPlate: String = "",
    val photoText: String = "",
    val createdAt: Long = 0L,
    val expiresAt: Long = 0L,
    val active: Boolean = true
)

class FirebaseRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    suspend fun registerUser(
        name: String,
        email: String,
        password: String,
        phoneNumber: String,
        vehicleNumber: String,
        profilePhotoUri: String?
    ): Result<AppUser> {
        return try {
            val normalizedEmail = email.trim().lowercase(Locale.ROOT)
            val normalizedPlate = normalizePlate(vehicleNumber)

            if (name.isBlank() || phoneNumber.isBlank() || normalizedPlate.isBlank() || normalizedEmail.isBlank() || password.length < 6) {
                return Result.failure(Exception("Fill every field. Password must be at least 6 characters."))
            }

            // Check if vehicle number already exists in Firestore securely
            val existingVehicleQuery = db.collection("users")
                .whereEqualTo("vehicleNumber", normalizedPlate)
                .get()
                .await()

            if (!existingVehicleQuery.isEmpty) {
                return Result.failure(Exception("Vehicle registration number is already registered."))
            }

            val authResult = auth.createUserWithEmailAndPassword(normalizedEmail, password).await()
            val uid = authResult.user?.uid ?: throw Exception("Unable to get user ID")

            val isAdmin = normalizedEmail == "admin@parkingalert.com" // Designated admin account

            val userData = hashMapOf(
                "uid" to uid,
                "name" to name.trim(),
                "email" to normalizedEmail,
                "phoneNumber" to phoneNumber.trim(),
                "vehicleNumber" to normalizedPlate,
                "profilePhotoUri" to (profilePhotoUri ?: ""),
                "isAdmin" to isAdmin,
                "status" to "active",
                "fcmToken" to "",
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.collection("users").document(uid).set(userData).await()

            // Try fetching FCM token
            try {
                val token = FirebaseMessaging.getInstance().token.await()
                db.collection("users").document(uid).update("fcmToken", token).await()
            } catch (_: Exception) {}

            val appUser = AppUser(
                uid = uid,
                username = name.trim(),
                phone = phoneNumber.trim(),
                email = normalizedEmail,
                vehiclePlate = normalizedPlate,
                profilePhotoUri = profilePhotoUri,
                isAdmin = isAdmin,
                status = "active"
            )
            Result.success(appUser)
        } catch (e: Exception) {
            try {
                auth.currentUser?.delete()?.await()
            } catch (_: Exception) {}
            Result.failure(e)
        }
    }

    suspend fun loginUser(email: String, password: String): Result<AppUser> {
        return try {
            val normalizedEmail = email.trim().lowercase(Locale.ROOT)
            val authResult = auth.signInWithEmailAndPassword(normalizedEmail, password).await()
            val uid = authResult.user?.uid ?: throw Exception("User not found")

            val document = db.collection("users").document(uid).get().await()
            if (!document.exists()) {
                auth.signOut()
                return Result.failure(Exception("User account has been deleted."))
            }

            val status = document.getString("status") ?: "active"
            if (status == "blocked" || status == "suspended") {
                auth.signOut()
                return Result.failure(Exception("Account is $status. Please contact administrator."))
            }

            // Update FCM token on login
            try {
                val token = FirebaseMessaging.getInstance().token.await()
                db.collection("users").document(uid).update("fcmToken", token).await()
            } catch (_: Exception) {}

            val user = AppUser(
                uid = uid,
                username = document.getString("name") ?: "",
                phone = document.getString("phoneNumber") ?: "",
                email = document.getString("email") ?: normalizedEmail,
                vehiclePlate = document.getString("vehicleNumber") ?: "",
                profilePhotoUri = document.getString("profilePhotoUri"),
                isAdmin = document.getBoolean("isAdmin") ?: (normalizedEmail == "admin@parkingalert.com"),
                status = status
            )
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCurrentUser(): Result<AppUser?> {
        val currentUser = auth.currentUser ?: return Result.success(null)
        return try {
            val document = db.collection("users").document(currentUser.uid).get().await()
            if (!document.exists()) {
                return Result.failure(Exception("User profile not found"))
            }
            val status = document.getString("status") ?: "active"
            if (status == "blocked" || status == "suspended") {
                auth.signOut()
                return Result.success(null)
            }
            val user = AppUser(
                uid = currentUser.uid,
                username = document.getString("name") ?: "",
                phone = document.getString("phoneNumber") ?: "",
                email = document.getString("email") ?: currentUser.email ?: "",
                vehiclePlate = document.getString("vehicleNumber") ?: "",
                profilePhotoUri = document.getString("profilePhotoUri"),
                isAdmin = document.getBoolean("isAdmin") ?: (currentUser.email == "admin@parkingalert.com"),
                status = status
            )
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        uid: String,
        username: String,
        phoneNumber: String,
        vehicleNumber: String,
        profilePhotoUri: String?
    ): Result<AppUser> {
        return try {
            val normalizedPlate = normalizePlate(vehicleNumber)
            if (vehicleNumber.isNotBlank()) {
                val existing = db.collection("users")
                    .whereEqualTo("vehicleNumber", normalizedPlate)
                    .get()
                    .await()
                for (doc in existing.documents) {
                    if (doc.id != uid) {
                        return Result.failure(Exception("Vehicle registration number is already registered by another user."))
                    }
                }
            }

            val updates = mutableMapOf<String, Any>(
                "name" to username.trim(),
                "phoneNumber" to phoneNumber.trim(),
                "vehicleNumber" to normalizedPlate
            )
            if (profilePhotoUri != null) {
                updates["profilePhotoUri"] = profilePhotoUri
            }

            db.collection("users").document(uid).update(updates).await()

            val doc = db.collection("users").document(uid).get().await()
            val updatedUser = AppUser(
                uid = uid,
                username = doc.getString("name") ?: username,
                phone = doc.getString("phoneNumber") ?: phoneNumber,
                email = doc.getString("email") ?: "",
                vehiclePlate = doc.getString("vehicleNumber") ?: normalizedPlate,
                profilePhotoUri = doc.getString("profilePhotoUri"),
                isAdmin = doc.getBoolean("isAdmin") ?: false,
                status = doc.getString("status") ?: "active"
            )
            Result.success(updatedUser)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim().lowercase(Locale.ROOT)).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPhoneForVehicle(vehiclePlate: String): String? {
        return try {
            val normalizedPlate = normalizePlate(vehiclePlate)
            val query = db.collection("users")
                .whereEqualTo("vehicleNumber", normalizedPlate)
                .get()
                .await()
            if (!query.isEmpty) {
                query.documents[0].getString("phoneNumber")
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveParkingRelation(blockingPlate: String, blockedPlate: String, photoText: String): Result<Unit> {
        return try {
            val normalizedBlocking = normalizePlate(blockingPlate)
            val normalizedBlocked = normalizePlate(blockedPlate)
            if (normalizedBlocking == normalizedBlocked) {
                return Result.failure(Exception("You cannot report your own vehicle plate as blocked by yourself."))
            }
            val now = System.currentTimeMillis()
            val relationData = hashMapOf(
                "blockingPlate" to normalizedBlocking,
                "blockedPlate" to normalizedBlocked,
                "photoText" to photoText,
                "createdAt" to now,
                "expiresAt" to now + 12L * 60 * 60 * 1000,
                "active" to true,
                "creatorUid" to (auth.currentUser?.uid ?: "")
            )
            db.collection("parking_relations").add(relationData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteParkingRelation(relationId: String): Result<Unit> {
        return try {
            db.collection("parking_relations").document(relationId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getActiveBlockersForPlate(plate: String): Result<List<ParkingRelationModel>> {
        return try {
            val normalizedPlate = normalizePlate(plate)
            val now = System.currentTimeMillis()
            val query = db.collection("parking_relations")
                .whereEqualTo("blockedPlate", normalizedPlate)
                .whereEqualTo("active", true)
                .get()
                .await()

            val list = query.documents.mapNotNull { doc ->
                val expiresAt = doc.getLong("expiresAt") ?: 0L
                if (expiresAt > now) {
                    ParkingRelationModel(
                        id = doc.id,
                        blockingPlate = doc.getString("blockingPlate") ?: "",
                        blockedPlate = doc.getString("blockedPlate") ?: "",
                        photoText = doc.getString("photoText") ?: "",
                        createdAt = doc.getLong("createdAt") ?: 0L,
                        expiresAt = expiresAt,
                        active = doc.getBoolean("active") ?: true
                    )
                } else {
                    null
                }
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getBlockedByMe(plate: String): Result<List<ParkingRelationModel>> {
        return try {
            val normalizedPlate = normalizePlate(plate)
            val now = System.currentTimeMillis()
            val query = db.collection("parking_relations")
                .whereEqualTo("blockingPlate", normalizedPlate)
                .whereEqualTo("active", true)
                .get()
                .await()

            val list = query.documents.mapNotNull { doc ->
                val expiresAt = doc.getLong("expiresAt") ?: 0L
                if (expiresAt > now) {
                    ParkingRelationModel(
                        id = doc.id,
                        blockingPlate = doc.getString("blockingPlate") ?: "",
                        blockedPlate = doc.getString("blockedPlate") ?: "",
                        photoText = doc.getString("photoText") ?: "",
                        createdAt = doc.getLong("createdAt") ?: 0L,
                        expiresAt = expiresAt,
                        active = doc.getBoolean("active") ?: true
                    )
                } else {
                    null
                }
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendParkingAlert(targetPlate: String, requesterPlate: String): Result<Unit> {
        return try {
            val normalizedTarget = normalizePlate(targetPlate)
            val normalizedRequester = normalizePlate(requesterPlate)
            val hinglishMessage = "Kripya dhyan dijiye. Aapki gaadi ($normalizedTarget) rasta rok rahi hai. Vahan $normalizedRequester ko rasta dene ke liye kripya apni gaadi hataiye."
            val alertData = hashMapOf(
                "targetPlate" to normalizedTarget,
                "requesterPlate" to normalizedRequester,
                "message" to hinglishMessage,
                "timestamp" to System.currentTimeMillis(),
                "read" to false
            )
            db.collection("parking_alerts").add(alertData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUnreadAlertsForPlate(vehiclePlate: String): Result<List<Map<String, Any>>> {
        return try {
            val normalizedPlate = normalizePlate(vehiclePlate)
            val query = db.collection("parking_alerts")
                .whereEqualTo("targetPlate", normalizedPlate)
                .whereEqualTo("read", false)
                .get()
                .await()

            val list = query.documents.map { doc ->
                val data = doc.data ?: emptyMap()
                doc.reference.update("read", true)
                data
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun listenForParkingAlerts(vehiclePlate: String, onAlert: (String, String) -> Unit): ListenerRegistration {
        val normalizedPlate = normalizePlate(vehiclePlate)
        return db.collection("parking_alerts")
            .whereEqualTo("targetPlate", normalizedPlate)
            .whereEqualTo("read", false)
            .addSnapshotListener { snapshots, e ->
                if (e != null) return@addSnapshotListener
                if (snapshots != null) {
                    for (doc in snapshots.documents) {
                        val message = doc.getString("message") ?: "कृपया ध्यान दीजिए। आपकी गाड़ी रास्ता रोक रही है।"
                        val requester = doc.getString("requesterPlate") ?: "अन्य वाहन"
                        onAlert(requester, message)
                        doc.reference.update("read", true)
                    }
                }
            }
    }

    // Admin functions
    suspend fun getAllUsers(): Result<List<AppUser>> {
        return try {
            val query = db.collection("users").get().await()
            val users = query.documents.map { doc ->
                AppUser(
                    uid = doc.getString("uid") ?: doc.id,
                    username = doc.getString("name") ?: "",
                    phone = doc.getString("phoneNumber") ?: "",
                    email = doc.getString("email") ?: "",
                    vehiclePlate = doc.getString("vehicleNumber") ?: "",
                    profilePhotoUri = doc.getString("profilePhotoUri"),
                    isAdmin = doc.getBoolean("isAdmin") ?: false,
                    status = doc.getString("status") ?: "active"
                )
            }
            Result.success(users)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserStatus(uid: String, status: String): Result<Unit> {
        return try {
            db.collection("users").document(uid).update("status", status).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getAllParkingRelations(): Result<List<ParkingRelationModel>> {
        return try {
            val query = db.collection("parking_relations").get().await()
            val list = query.documents.map { doc ->
                ParkingRelationModel(
                    id = doc.id,
                    blockingPlate = doc.getString("blockingPlate") ?: "",
                    blockedPlate = doc.getString("blockedPlate") ?: "",
                    photoText = doc.getString("photoText") ?: "",
                    createdAt = doc.getLong("createdAt") ?: 0L,
                    expiresAt = doc.getLong("expiresAt") ?: 0L,
                    active = doc.getBoolean("active") ?: true
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccount(uid: String): Result<Unit> {
        return try {
            val userDoc = db.collection("users").document(uid).get().await()
            val vehiclePlate = userDoc.getString("vehicleNumber") ?: ""
            if (vehiclePlate.isNotBlank()) {
                val relations = db.collection("parking_relations")
                    .whereEqualTo("blockingPlate", vehiclePlate)
                    .get()
                    .await()
                for (doc in relations.documents) {
                    doc.reference.delete().await()
                }
                val blockedRelations = db.collection("parking_relations")
                    .whereEqualTo("blockedPlate", vehiclePlate)
                    .get()
                    .await()
                for (doc in blockedRelations.documents) {
                    doc.reference.delete().await()
                }
            }
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun logout() {
        auth.signOut()
    }

    fun isLoggedIn(): Boolean {
        return auth.currentUser != null
    }

    private fun normalizePlate(value: String): String {
        return value.uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9]"), "")
    }
}
