# Parking_Alert_App
Smart Android app that resolves parking blockages instantly using AI HD camera OCR, cross-device Firebase sync, real-time push alerts, Hindi AI voice synthesis, and direct phone calls.

# 🚗 Smart Parking Alert (ParkingGuard Pro)

An advanced Android application built with **Jetpack Compose**, **Kotlin**, **Firebase Auth**, **Cloud Firestore**, **Google ML Kit (AI OCR)**, and **Android Foreground Services**. Designed to instantly resolve parking blockages between drivers by auto-detecting vehicle plates, syncing cross-device push alerts, speaking natural Hindi AI voice synthesis, and placing direct phone calls.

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
   - Runs an active **Foreground Service** to receive parking movement requests and trigger high-priority notifications even when the app is closed.

4. **Natural Hindi AI Voice Synthesis (Text-to-Speech):**
   - Integrated Android **Text-to-Speech (TTS)** engine speaking natural Hindi alerts aloud through the device speaker:
     > *"कृपया ध्यान दीजिए। आपकी गाड़ी रास्ता रोक रही है। कृपया अपनी गाड़ी हटाइये।"*

5. **Direct Voice Call Integration:**
   - Tap **"CALL BLOCKING DRIVER"** to instantly query the blocking driver's registered phone number from Firestore and open the phone dialer.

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

## 🛠️ Tech Stack

- **UI:** Jetpack Compose, Material 3, Material Icons Extended
- **Language:** Kotlin (Coroutines, Flow)
- **Backend / Auth:** Firebase Authentication, Cloud Firestore
- **AI & ML:** Google ML Kit Text Recognition
- **Background Processing:** Android Foreground Services, WorkManager
- **Voice & Media:** Android Text-to-Speech, Coil Compose

---

## 🛡️ Admin Setup
- Designated admin account email: **`admin@parkingalert.com`**.
- Register this email in the app or create it in the Firebase Console to unlock the **Admin Control Panel**.

---

## 📄 License
This project is open-source under the [MIT License](LICENSE).
