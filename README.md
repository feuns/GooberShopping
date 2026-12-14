# Goober Shopping App!
Are you constantly forgetting your shopping list? Well, we have, *a lot*.
Introducing Goober Shopping, a mobile shopping list. The reason for making this (and not downloading one off the app store) was mainly to practice mobile development, but also privacy.
Every app I download off the app store isn't truly private, you have to tick through endless vendors just to get to basic functions, no more!

---

### How Does it Work?
This app functions by asking you for a GitHub repo to store your lists and receipts! This way you can set up a private repo, generate your own access key, input it into the app and share your shopping list with the entire flat!
If you do not want synchronized lists, you can continue using the app by simply ignoring the connections screen. Everything will be stored locally, this app is designed with offline-first architecture.
A reason for synchronized lists is living with others, sharing groceries or planning meals.

---

#### Current Core Features
- Shared shopping lists
  - Create, rename, edit, tick off and manage items across multiple lists
  - Dedicated permanent Main List shared across synced systems
  - Real-time item count indicators and swipe to delete support included
- Recipes and ingredients
  - Store and organise custom recipes with optional instructions
  - Add individual or all ingredients from a recipe to the main shopping list
- Receipt tracking
  - Upload purchase receipts of grocery runs to your private GitHub repo
  - View receipts and react to them with emojis when paid
- Peer-to-Peer cloud sync
  - Uses GitHub repos as a free, private backend via GitHub Contents API
  - Offline-first: All edits are saved locally immediately, sync happens automatically when connected
  - Efficient polling using HTTP ETags to conserve network bandwidth with API rate limits
  - Automatic conflict resolution with item-level merging
- Adaptive dark mode
  - Supports Android DayNight system theme switching

---

### Install
If you're on mobile right now, simply switch to the 'apk' branch, download the raw file, and open on your phone. This should install the app.
- You might have to enable installing unknown apps when prompted, allow it and turn it off after download

If you're on PC, scan the QR code below on your mobile device. It will take you directly to the 'apk' branch. Follow the steps above from there.

<img width="307" height="317" alt="image" src="https://github.com/user-attachments/assets/3dd59e8a-a5f4-4a22-bed8-ad888c39f6ab" />

---

### Setting Up GitHub Cloud Sync
To sync your grocery lists, recipes, and receipts across devices:

1.Create a private GitHub repository (e.g. yourname/grocery-sync) with an initial commit.

2.Generate a Personal Access Token (Fine-grained) on GitHub with Contents: Read & Write access to that repository.

3.Open Goober Shopping, tap the Settings icon in the top right bar, and enter:
  - Repository: owner/repo-name
  - Access token: github_pat_...
  - Branch: main

4. Enter the exact same credentials on other devices to keep your shopping lists synchronized!

---

### Dependencies
Language: Java 11 (app source), Kotlin (Gradle scripts)

Minimum SDK: API 24 (Android 7)

Target SDK: API 35 (Android 15)

Build System: Gradle 9.6 with Android Gradle Plugin (AGP) 9.4.1

UI Components:
  - Material Components 1.14.0
  - AndroidX AppCompat & ConstraintLayout
  - RecyclerView & ItemTouchHelper
  - AndroidX Core SplashScreen
    
Dependency Management: Gradle Version Catalog (gradle/libs.versions.toml)

---

### Note
If you encounter any bugs, please email me on natmiko@proton.me

Please do NOT use my work for AI training or redistribute, this is a personal project.

