# MyGmail - Kotlin Multiplatform Gmail Client

A simple Gmail inbox viewer built with Kotlin Multiplatform (KMP) supporting Android and iOS.

## Features

- Google OAuth authentication
- View Gmail inbox emails
- Display email sender, subject, snippet, and date
- Material Design 3 UI (Android)
- Support for Android and iOS (iOS requires additional setup)

## Project Structure

```
MyGmail/
├── shared/                     # Shared Kotlin code
│   └── src/
│       ├── commonMain/        # Platform-agnostic code
│       │   └── kotlin/
│       │       ├── model/     # Email and AuthState models
│       │       └── repository/ # Repository interfaces
│       ├── androidMain/       # Android-specific implementations
│       │   └── kotlin/
│       │       └── repository/
│       └── iosMain/           # iOS-specific code (basic structure)
│
├── androidApp/                # Android application
│   └── src/main/
│       ├── java/com/mygmail/app/
│       │   ├── MainActivity.kt
│       │   ├── EmailViewModel.kt
│       │   └── ui/           # Compose UI screens
│       └── res/              # Android resources
│
├── GOOGLE_CLOUD_SETUP.md     # Google Cloud Console setup guide
├── IOS_SETUP.md              # iOS implementation guide
└── README.md                 # This file
```

## Prerequisites

- JDK 17 or higher
- Android Studio Hedgehog (2023.1.1) or newer
- Android SDK with API level 24+
- Google account
- Google Cloud Console project (see setup below)

## Getting Started

### 1. Google Cloud Setup

Before running the app, you need to configure Google OAuth:

**Follow the detailed instructions in [GOOGLE_CLOUD_SETUP.md](GOOGLE_CLOUD_SETUP.md)**

Key steps:
1. Create a Google Cloud project
2. Enable Gmail API
3. Configure OAuth consent screen
4. Create OAuth 2.0 credentials for Android
5. Get your SHA-1 certificate fingerprint
6. Copy your OAuth Client ID

### 2. Configure Local Properties

1. Copy the template file:
   ```bash
   cp local.properties.template local.properties
   ```

2. Edit `local.properties` and add your Google OAuth Client ID:
   ```properties
   GOOGLE_CLIENT_ID=your-client-id-here.apps.googleusercontent.com
   ```

### 3. Build and Run (Android)

1. Open the project in Android Studio
2. Wait for Gradle sync to complete
3. Connect an Android device or start an emulator
4. Run the `androidApp` configuration

Or from command line:
```bash
./gradlew :androidApp:installDebug
```

### 4. Using the App

1. Tap "Sign in with Google"
2. Select your Google account
3. Grant Gmail read permissions
4. View your inbox emails
5. Use the refresh button to reload emails
6. Use the sign out button to log out

## iOS Support

The project includes KMP structure for iOS, but requires additional setup to build the iOS app.

See [IOS_SETUP.md](IOS_SETUP.md) for detailed iOS implementation instructions.

## Architecture

The app follows a clean architecture pattern:

- **Shared Module**: Contains business logic, data models, and repository interfaces
  - Models: `Email`, `AuthState`
  - Repositories: `AuthRepository`, `GmailRepository`

- **Android Module**: Contains Android-specific implementations
  - `AndroidAuthRepository`: Google Sign-In integration
  - `AndroidGmailRepository`: Gmail API client
  - Jetpack Compose UI with Material Design 3
  - MVVM architecture with `EmailViewModel`

## Dependencies

### Shared
- Kotlin Coroutines
- Kotlinx Serialization
- Kotlinx DateTime
- Ktor Client (networking)

### Android
- Jetpack Compose
- Material Design 3
- Google Play Services Auth
- Google API Client for Android
- Gmail API v1

## Troubleshooting

### "Please configure GOOGLE_CLIENT_ID in local.properties"
- Make sure you created `local.properties` with your OAuth Client ID
- Verify the client ID format: `xxxxx.apps.googleusercontent.com`

### "Sign-in failed" or "Access blocked"
- Ensure your Google account is added as a test user in Google Cloud Console
- Verify Gmail API is enabled
- Check SHA-1 certificate matches what's registered

### Gradle sync issues
- Ensure you have JDK 17 or higher
- Try: File → Invalidate Caches → Invalidate and Restart
- Check your internet connection for dependency downloads

### Gmail API errors
- Verify you granted Gmail read permissions during sign-in
- Check the user account has emails in the inbox
- Ensure the OAuth token is valid (try signing out and back in)

## Development

### Adding Features

To add new features:
1. Define models in `shared/src/commonMain/kotlin/model/`
2. Create interfaces in `shared/src/commonMain/kotlin/repository/`
3. Implement for Android in `shared/src/androidMain/kotlin/repository/`
4. Update UI in `androidApp/src/main/java/com/mygmail/app/ui/`

### Testing

Run shared code tests:
```bash
./gradlew :shared:test
```

Run Android instrumented tests:
```bash
./gradlew :androidApp:connectedAndroidTest
```

## Security Notes

- Never commit `local.properties` to version control (it's gitignored)
- Keep your OAuth client secrets secure
- The app requests only `gmail.readonly` scope
- Access tokens are managed by Google Play Services

## License

This project is created as a sample/tutorial application.

## Resources

- [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html)
- [Jetpack Compose](https://developer.android.com/jetpack/compose)
- [Gmail API Documentation](https://developers.google.com/gmail/api)
- [Google Sign-In for Android](https://developers.google.com/identity/sign-in/android/start)
