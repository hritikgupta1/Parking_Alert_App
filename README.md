# 🚗 Smart Parking Alert (ParkingGuard Pro)

An advanced, enterprise-grade Android application built with **Jetpack Compose**, **Kotlin**, **Firebase Authentication**, **Cloud Firestore**, **Google ML Kit (AI OCR)**, and **Android Foreground Services / WorkManager**. Designed to instantly resolve parking blockages between drivers by auto-detecting vehicle license plates via AI camera OCR, triggering real-time cross-device push alerts, speaking Hindi AI voice synthesis, and placing direct phone calls.

---

## ✨ Key Features

1. **AI-Powered HD License Plate Recognition (OCR):**
   - Capture high-definition license plate photos (`CAPTURE HD PHOTO`) or upload from the **Gallery**.
   - Powered by **Google ML Kit Text Recognition** for high-accuracy character extraction.
   - Automatically detects, cleans, formats, and syncs vehicle plates to the cloud instantly.

2. **Cross-Device Real-Time Cloud Sync & Push Alerts:**
   - Powered by **Cloud Firestore**, eliminating local device silos.
   - Reports and alerts sync instantly across different physical devices and user accounts.

3. **24/7 Background Protection (Foreground Service & WorkManager):**
   - Runs an active **Foreground Service** and periodic **WorkManager** background sync.
   - Receives parking movement requests and triggers high-priority notifications even when the app is closed or removed from recent apps.

4. **Natural Hindi AI Voice Synthesis (Text-to-Speech):**
   - Integrated Android **Text-to-Speech (TTS)** engine speaking natural Hindi alerts aloud through the device speaker:
     > *"कृपया ध्यान दीजिए। आपकी गाड़ी रास्ता रोक रही है। कृपया अपनी गाड़ी हटाइये।"*

5. **Direct Voice Call Integration:**
   - Tap **"CALL BLOCKING DRIVER"** or **"CHECK CLOUD & NOTIFY/CALL"** to instantly query the blocking driver's registered phone number from Firestore and open the phone dialer.

6. **Comprehensive Admin Control Panel:**
   - Role-based authorization (`isAdmin` / `admin@parkingalert.com`).
   - Admin Dashboard showing real-time system stats (Total, Active, Suspended, and Blocked users).
   - User Management: Search users and suspend, block, unblock, or delete user accounts.

7. **Profile Management & Zoomable Viewer:**
   - Profile photo persistence via internal storage (`context.filesDir`).
   - Clickable circular avatar opening an interactive full-screen image zoom viewer.
   - Profile editing support to update username, phone number, and vehicle registration number.

8. **Secure Account Recovery:**
   - Secure password reset via Firebase Authentication (`Forgot Password?`).

---

## 🛠️ Tech Stack & Architecture

- **UI:** Jetpack Compose, Material 3, Material Icons Extended
- **Language:** Kotlin (Coroutines, Flow, StateFlow)
- **Backend / Auth:** Firebase Authentication (Email/Password), Cloud Firestore (NoSQL Database)
- **AI & ML:** Google ML Kit Text Recognition (`com.google.mlkit:text-recognition`)
- **Background Processing:** Android Foreground Services, WorkManager (`androidx.work`)
- **Voice & Media:** Android Text-to-Speech (`android.speech.tts.TextToSpeech`), Coil Compose (`io.coil-kt:coil-compose`)

---

## 📋 Setup & Installation

1. **Clone the Repository:**
   ```bash
   git clone https://github.com/your-username/ParkingAlert.git
   ```
2. **Open in Android Studio:**
   - Open Android Studio, select **Open**, and choose the project root folder.
3. **Configure Firebase:**
   - Ensure `google-services.json` is placed inside the `app/` directory.
4. **Configure Firestore Security Rules:**
   - In your Firebase Console, navigate to **Firestore Database > Rules** and publish the required rules:
     ```javascript
     rules_version = '2';
     service cloud.firestore {
       match /databases/{database}/documents {
         match /users/{userId} {
           allow read: if true;
           allow create, update, delete: if request.auth != null;
         }
         match /parking_relations/{relationId} {
           allow read, create, update, delete: if request.auth != null;
         }
         match /parking_alerts/{alertId} {
           allow read, create, update, delete: if request.auth != null;
         }
       }
     }
     ```
5. **Build and Run:**
   - Connect an Android device or emulator (API 26+) and run the app.

---

## 🛡️ Admin Account Setup
- The designated admin account email is **`admin@parkingalert.com`**.
- Register this email in the app or create it in the Firebase Console to unlock the **Admin Control Panel**.

---

## 📄 License
This project is open-source under the [MIT License](LICENSE).
