# Goober Shopping

**Goober Shopping** is an offline-first native Android application built for households and flatmates to manage shared grocery lists, recipes, and expense receipts. It uses a private GitHub repository as a cloud synchronization back-end via GitHub's REST API.

* **Target Audience:** Households, families, and flatmates sharing groceries and meal planning.
* **Tech Stack:** Java 11, AndroidX, Material Design 3, Gradle 9.6, AGP 9.4.1, and GitHub Contents API.
  
---

### Origin & Motivation
Goober Shopping was created to solve a daily household problem: keeping a synchronized grocery list without relying on third-party commercial apps loaded with ads, subscription paywalls, or aggressive user tracking. Building it provided a practical exercise in mobile development, offline-first data architecture, and privacy-conscious design.

#### Features
- Shared Shopping Lists
  - Create, rename, edit, tick off, and delete items across multiple shopping lists.
  - Permanent **Main List** shared across synced devices.
  - Swipe-to-delete support and real-time open vs. completed item counts.
- Recipe & Ingredient Management
  - Store custom recipes with instructions and ingredient lists.
  - **One-Tap Export**: Add individual ingredients or all recipe ingredients directly to your Main List.
- Receipt Tracking & Reactions
  - Capture receipt photos using the built-in camera or pick images from the device gallery.
  - View receipts in high-resolution full-screen mode.
  - Mark receipts as paid using emoji reactions 
- Peer-to-Peer Cloud Sync
  - Uses your private GitHub repository as a cloud backend (no third-party server required).
  - **Offline-First**: All edits are saved locally immediately; background sync pushes and pulls changes when online.
  - Network efficiency using HTTP ETags (`304 Not Modified`) to stay within API rate limits.
  - Conflict resolution via item-level merging.
- Adaptive Dark Mode
  - Fully supports Android DayNight system theme switching with a custom dark charcoal palette (`#141816`) and terracotta (`#E85A38`) accents.

---

### Privacy, Credentials & Security Notice

Goober Shopping is designed to give you direct ownership of your data without intermediate cloud providers.

#### Data Storage & Transmission
- **Local Storage:** Lists, recipes, and receipt metadata are stored in app-private JSON files (`local-data.json`), and receipt photos are saved in `getFilesDir()/receipt-images/`.
- **Remote Storage:** Synchronized files (`lists/*.json`, `recipes/*.json`, `receipts/*.json`, `images/*.jpg`) are stored inside your designated private GitHub repository.
- **Network Traffic:** All network communication goes directly to official GitHub API endpoints (`https://api.github.com`) over TLS/HTTPS. No analytics, tracking, or intermediate servers are used.

#### Access Token Storage & Security
- **Storage Method:** Your GitHub Personal Access Token (PAT) is stored locally in standard Android `SharedPreferences` (`grocery_prefs.xml`). Note that unencrypted `SharedPreferences` can be read on rooted devices or via device backups.
- **Token Scoping Best Practices:**
  - **Never share or commit your token.**
  - Create a **Fine-grained Personal Access Token** scoped **strictly to your dedicated private repository** with `Contents: Read and write` access ONLY. Do not use legacy tokens with account-wide permissions.

---

### Setting Up GitHub Cloud Sync

To sync shopping lists and receipts between devices:

1. Create a **private GitHub repository** (e.g. `yourname/grocery-sync`) with an initial commit (such as a `README.md`).
2. Generate a **Fine-grained Personal Access Token** on GitHub:
   - **Repository Access:** Only select your new private repository.
   - **Permissions:** `Repository permissions` -> `Contents` -> `Read and write`.
3. Open Goober Shopping, tap the **Settings** gear icon in the top right bar, and enter:
   - **Repository:** `owner/repo-name`
   - **Access token:** `github_pat_...`
   - **Branch:** `main`
4. Enter the exact same credentials on other household devices to keep lists synchronized.

*Note: You can use the app entirely offline without setting up GitHub sync.*

---

### Building & Installation

#### Option A: Build from Source (Recommended)
1. Clone the repository:
   ```bash
   git clone https://github.com/your-username/GooberShopping.git
   cd GooberShopping
   ```
2. Build the debug APK using standard Gradle wrapper:
   ```bash
   ./gradlew assembleDebug
   ```
3. Locate the compiled APK at `app/build/outputs/apk/debug/app-debug.apk` and install it via ADB or copy it to your device:
   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

#### Option B: Pre-built APK Installation
If downloading a pre-built APK file directly onto your device:
1. Download the APK file onto your Android device.
2. Open the file to begin installation. Android will prompt you to grant "Install Unknown Apps" permission for your browser or file manager.
3. *Safety Tip:* Grant permission to install the app, and revoke the "Install Unknown Apps" permission afterward for device security.

---

### Technical Specifications

- **Language:** Java 11 (App source), Kotlin (Gradle build scripts)
- **Minimum SDK:** API 24 (Android 7.0)
- **Target SDK:** API 35 (Android 15)
- **Build Tooling:** Gradle 9.6 with AGP 9.4.1
- **UI & Dependencies:** Material Components 1.14.0, AppCompat, ConstraintLayout, RecyclerView, AndroidX Core SplashScreen.

---

### Contact & Feedback

If you encounter any issues or have questions, feel free to get in touch at `natmiko@proton.me`.

