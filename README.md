# 📱 NFC Contact Sharing App

A modern Android app built with **Kotlin** that allows users to **instantly share contact information using NFC (Near Field Communication)**.  
Simply tap two NFC-enabled devices together to send or receive contact details — no internet, Bluetooth, or QR scanning required.

---

## 🚀 Features

- 📇 **Instant NFC Contact Sharing** – Share your contact card (name, phone, email, etc.) by tapping devices.  
- ⚡ **Offline Functionality** – Works entirely offline using Android’s NFC API.  
- 🧾 **Save & Manage Contacts** – Received contacts can be saved directly to the user’s phonebook.  
- 🎨 **Modern UI/UX** – Clean Material Design interface with smooth animations.  
- 🔐 **Secure Data Transfer** – Uses Android’s secure `NdefMessage` protocol for safe NFC communication.

---

## 🛠️ Tech Stack

| Component | Description |
|------------|-------------|
| **Language** | Kotlin |
| **Framework** | Android SDK |
| **UI** | XML + Material Components |
| **NFC Handling** | `NfcAdapter`, `NdefMessage`, `NdefRecord` |
| **Storage** | Android Contacts Provider / Local Database (optional Room DB) |
| **Animations** | MotionLayout or Lottie (optional) |

---

## 📋 Requirements

- Android device with **NFC support**  
- **Android 8.0 (API 26)** or higher  
- Android Studio **Giraffe+**  
- Kotlin **1.8+**

---

## ⚙️ Setup Instructions

1. **Clone this repository**
   ```bash
   git clone https://github.com/EvansAnguah/TapConnect.git
