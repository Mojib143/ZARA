# ZARA — Connect. Share. Express.

ZARA is a native Android social media application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Navigation Compose**, **Coil**, **Android Media3**, **DataStore**, **Google Credential Manager**, and **Cloud Firestore**.

## Verified Build & Test Outputs
- **Installable Debug APK:** `app/build/outputs/apk/debug/app-debug.apk` (30 MB)
- **Debug Android App Bundle:** `app/build/outputs/bundle/debug/app-debug.aab` (26 MB)
- **Application ID:** `com.aistudio.zara.kpxmqt`
- **Firebase Project:** `gen-lang-client-0645267696`
- **Firestore Named Database:** `ai-studio-android-zara-eea75375-2e4b-4816-80c8-159c81822a13`
- **Tests Verified:**
  - `node --test firestore.test.js`: 5/5 passed
  - `./gradlew :app:testDebugUnitTest` (`ExampleUnitTest` + `ExampleRobolectricTest` on SDK 36): 6/6 passed

## Architecture & Key Modules
- **Models & State (`com.example.model`):** Firestore-compatible models (`ZaraUser`, `UserPrivateInfo`, `ZaraPost`, `ZaraComment`, `ZaraStory`, `ZaraFollow`, `ZaraFollowRequest`, `ZaraLike`, `ZaraBookmark`, `ZaraConversation`, `ZaraMessage`, `ZaraNotification`, `ZaraReport`, `ZaraBlock`, `ZaraHashtag`, `ZaraUserSettings`).
- **Firebase Data Layer (`com.example.data.firebase`):** `ZaraAppContainer`, `AuthHelper` (Google Sign-In via `GetSignInWithGoogleOption`), `UserRepository`, `FeedRepository`, `ChatRepository`, `NotificationRepository`, `MediaCompressionHelper`, and `FirestoreErrorHandler`.
- **Localization & Theme (`com.example.localization`, `com.example.ui.theme`):** Instant runtime switching between **English** and **Hindi (हिन्दी Devanagari)** and **System / Light / Dark** modes persisted via DataStore.
- **UI Screens (`com.example.ui.screens`, `com.example.ui.navigation`):** 34 screens across Splash, Language/Theme setup, Onboarding, Auth/Profile Setup, Home Feed, Stories (24h expiration), Reels (Media3), Explore/Debounced Search, Profile/Followers/Follow Requests/Saved Posts, Real-Time 1-on-1 Chat (typing, reactions, replies, read receipts, Photo/Video picker), Notifications (`POST_NOTIFICATIONS` runtime flow), Privacy/Safety/Blocked/Reporting, DPDP Data Export, and Account Deletion.
- **Backend & Web Console:**
  - `firestore.rules`, `firestore.indexes.json`, `storage.rules`, `firebase-blueprint.json`
  - `firebase/functions/` (Cloud Functions: 24h story cleanup, FCM push dispatch, admin moderation, DPDP cascading deletion)
  - `admin-dashboard/` (Web Moderation Console with Google Sign-In & server-verified admin checks)

## सरल हिन्दी में आगे के चरण (Firebase Console / Play Store के लिए वैकल्पिक सेटअप)
Google Sign-In, Cloud Firestore डेटाबेस और सुरक्षा नियम (Security Rules) पहले से चालू और डिप्लॉय किए जा चुके हैं। नीचे दिए गए अतिरिक्त फ़ीचर्स आप जब चाहें Firebase Console में चालू कर सकते हैं:

1. **Firebase Storage (बड़े वीडियो/फ़ोटो अपलोड के लिए):**
   - Firebase Console खोलें (`gen-lang-client-0645267696`) → **Build → Storage → Get Started** दबाएं।
   - इस प्रोजेक्ट के `storage.rules` को नियमों में पेस्ट करके Publish करें।
2. **Push Notifications (FCM) और Cloud Functions डिप्लॉय करने के लिए:**
   - Firebase Console में प्रोजेक्ट को **Blaze Plan** पर अपग्रेड करें और `firebase/functions` फ़ोल्डर में `firebase deploy --only functions` चलाएं।
3. **Admin Dashboard होस्ट करने के लिए:**
   - `admin-dashboard` फ़ोल्डर को `firebase deploy --only hosting` से होस्ट करें। केवल आपका सत्यापित एडमिन ईमेल (`hfscrv@gmail.com`) या `admins/{uid}` डॉक्यूमेंट वाले खाते ही डैशबोर्ड खोल पाएंगे।
4. **Google Play Store के लिए Release AAB बनाने के लिए:**
   - AI Studio के Settings → APK/AAB विकल्प से या अपने खुद के upload keystore (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) के साथ `./gradlew bundleRelease` चलाएं।
