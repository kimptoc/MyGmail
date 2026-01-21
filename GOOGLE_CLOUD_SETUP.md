# Google Cloud Setup for MyGmail App

Follow these steps to set up Google Cloud Console and obtain OAuth credentials for the Gmail API.

## Prerequisites
- Google Account
- Access to [Google Cloud Console](https://console.cloud.google.com/)

## Step 1: Create a Google Cloud Project

1. Go to [Google Cloud Console](https://console.cloud.google.com/)
2. Click on the project dropdown at the top of the page
3. Click "NEW PROJECT"
4. Enter project name: `MyGmail` (or your preferred name)
5. Click "CREATE"

## Step 2: Enable Gmail API

1. In the Google Cloud Console, go to "APIs & Services" > "Library"
2. Search for "Gmail API"
3. Click on "Gmail API"
4. Click "ENABLE"

## Step 3: Configure OAuth Consent Screen

1. Go to "APIs & Services" > "OAuth consent screen"
2. Select "External" user type (unless you have a Google Workspace account)
3. Click "CREATE"
4. Fill in the required fields:
   - App name: `MyGmail`
   - User support email: (your email)
   - Developer contact information: (your email)
5. Click "SAVE AND CONTINUE"
6. On "Scopes" page, click "ADD OR REMOVE SCOPES"
7. Filter for Gmail and add:
   - `https://www.googleapis.com/auth/gmail.readonly` (Read all resources and metadata)
8. Click "UPDATE" then "SAVE AND CONTINUE"
9. On "Test users" page, add your Gmail address as a test user
10. Click "SAVE AND CONTINUE"

## Step 4: Create OAuth 2.0 Credentials (Android)

1. Go to "APIs & Services" > "Credentials"
2. Click "CREATE CREDENTIALS" > "OAuth client ID"
3. Select "Android" as application type
4. Enter a name: `MyGmail Android Client`
5. Package name: `com.mygmail.app` (we'll use this in the app)
6. Get your SHA-1 signing certificate:
   ```bash
   # For debug keystore (development)
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
   ```
7. Copy the SHA-1 fingerprint and paste it in the Google Cloud Console
8. Click "CREATE"
9. Note: You'll also see a Web client ID created automatically - keep this for API calls

## Step 5: Get Your Credentials

1. After creation, you'll see your client ID
2. Copy the **OAuth 2.0 Client ID** (format: `xxxxx.apps.googleusercontent.com`)
3. You'll need to create a file `local.properties` in your project root with:
   ```properties
   GOOGLE_CLIENT_ID=your-client-id-here.apps.googleusercontent.com
   ```

## Step 6: (Optional) Create OAuth Client for iOS

1. Go back to "Credentials"
2. Click "CREATE CREDENTIALS" > "OAuth client ID"
3. Select "iOS" as application type
4. Enter bundle ID: `com.mygmail.app`
5. Click "CREATE"

## Important Notes

- The app is in "Testing" mode by default, which limits it to test users you added
- To publish for wider use, you'll need to complete OAuth verification process
- Keep your client secrets secure and never commit them to version control
- The `local.properties` file is gitignored by default in Android projects

## Troubleshooting

- **"Access blocked" error**: Make sure your Google account is added as a test user
- **"Invalid client" error**: Verify your SHA-1 certificate matches what's registered
- **API not enabled**: Double-check Gmail API is enabled in your project

## Next Steps

Once you have your credentials configured, the app will be able to:
1. Authenticate with Google
2. Request Gmail read permissions
3. Fetch and display your inbox emails
