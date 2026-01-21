# iOS Setup Guide

The KMP project structure has been set up to support iOS, but building and running the iOS app requires Xcode and a macOS environment.

## Current Status

The shared Kotlin code (models, interfaces, and business logic) is already multiplatform-ready and will work on iOS. However, iOS-specific implementations for authentication and Gmail API integration need to be completed.

## What's Already Done

- KMP project structure with iOS targets (iosX64, iosArm64, iosSimulatorArm64)
- Shared Kotlin code (data models, repositories) in `shared/src/commonMain`
- iOS source sets configured in `shared/src/iosMain`

## To Complete iOS Implementation

### 1. Generate Xcode Project

From the project root directory, run:

```bash
./gradlew :shared:podInstall
```

Or create an iOS app in Xcode and link the shared framework.

### 2. Create iOS App Structure

In Xcode, create a new iOS app project with:
- Bundle identifier: `com.mygmail.app`
- Language: Swift
- UI Framework: SwiftUI

### 3. Link Shared Framework

Add the generated shared framework to your iOS project:
- In Xcode, go to your target's "Frameworks, Libraries, and Embedded Content"
- Add the `shared.framework` from `shared/build/bin/ios/`

### 4. Implement iOS Authentication

You'll need to:
- Add GoogleSignIn SDK for iOS via CocoaPods or SPM
- Create an iOS-specific implementation of `AuthRepository`
- Use Google Sign-In for iOS APIs

Example CocoaPods dependency:
```ruby
pod 'GoogleSignIn'
```

### 5. Implement iOS Gmail API Client

- Add Google API Client libraries for iOS
- Create an iOS-specific implementation of `GmailRepository`
- Handle OAuth token management on iOS

### 6. Create SwiftUI Views

Create SwiftUI views similar to the Android Compose screens:
- `LoginView.swift` - Google Sign-In button
- `InboxView.swift` - List of emails
- `EmailRowView.swift` - Individual email display

### 7. Bridge Kotlin and Swift

Use the shared Kotlin models and repositories from Swift:

```swift
import shared

let platform = PlatformKt.getPlatform()
print(platform.name)

// Use shared models
let email = Email(
    id: "123",
    threadId: "456",
    subject: "Test",
    from: "test@example.com",
    snippet: "Test email",
    receivedDate: 0,
    isUnread: false
)
```

## Required Google Cloud Setup for iOS

In Google Cloud Console:
1. Create an OAuth 2.0 Client ID for iOS
2. Use bundle identifier: `com.mygmail.app`
3. Download the GoogleService-Info.plist
4. Add it to your Xcode project

## Testing

To test the shared code on iOS simulator:

```bash
./gradlew :shared:iosSimulatorArm64Test
```

## Resources

- [Kotlin Multiplatform for iOS](https://kotlinlang.org/docs/multiplatform-mobile-getting-started.html)
- [Google Sign-In for iOS](https://developers.google.com/identity/sign-in/ios/start)
- [Gmail API iOS Quickstart](https://developers.google.com/gmail/api/quickstart/ios)

## Current Limitations

- iOS-specific repository implementations are placeholders
- Full iOS app requires Xcode project setup
- OAuth flow needs iOS-specific handling
- UI needs to be built with SwiftUI

Once the iOS implementation is complete, you'll be able to run the app on both Android and iOS using the same shared business logic!
