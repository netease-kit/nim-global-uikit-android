# NIM UIKit Overseas Android

## Project Overview

NIM UIKit Overseas Android is a Compose-based instant messaging demo built with the NetEase Yunxin NIM SDK. It provides a complete sample application for testing overseas IM services and serves as a reference for integrating NIM UIKit into an Android application.

The project is organized as a standalone Gradle build. The UI modules are included as source code, while the NIM SDK, call SDK, AndroidX, Compose, and other third-party dependencies are resolved from Maven repositories.

## Features

### Authentication

- Account and token login from the welcome screen.
- Automatic login with the last successfully used credentials.
- Logout and account switching.
- Login status and failure feedback.

### Messaging

- Conversation list with unread message indicators.
- One-to-one and group conversations.
- Text, image, video, file, audio, and other supported message types.
- Message reply, forwarding, recall, read receipt, reaction, and mention scenarios where supported by the SDK.
- Conversation search and message-related screens.

### Contacts and Groups

- Contact and friend list.
- User profile and profile editing.
- Group member browsing and selection.
- Group-related contact and member management pages.

### Media and Calling

- Image selection and compression.
- Media preview and image viewer.
- Audio and video calling entry through `call-ui`.

### UI and Localization

- Jetpack Compose UI components and a shared theme system.
- Light and dark appearance settings.
- Multiple language resources, including English, French, Japanese, and Arabic.
- Overseas service region configuration for Singapore.

## Module Overview

| Module | Description |
| --- | --- |
| `app` | Demo application entry point, navigation, login flow, settings, and sample screens. |
| `chatcore` | NIM SDK initialization, login state, message models, conversation services, shared theme, logging, and common IM utilities. |
| `ui-conversation` | Conversation list, unread state, conversation refresh, and conversation-related UI. |
| `ui-contact` | Contacts, user profiles, group members, friend search, and member selection UI. |
| `ui-chat` | Chat screen, message rendering, message composer, media messages, reactions, replies, forwarding, and team member interactions. |
The `common-ui` and `common-picturechoose` libraries are consumed from Maven as
`com.netease.yunxin.kit.common:common-ui:1.9.0` and
`com.netease.yunxin.kit.common:common-picturechoose:1.1.0`. Neither is included as a source
module in this repository.

## Requirements

- Android Studio with Android SDK support.
- JDK 17.
- Android SDK platform 35 or later.
- Android NDK `23.1.7779620`.
- Gradle 8.11.1 through the included Gradle Wrapper.
- Android Gradle Plugin 8.9.2 and Kotlin 2.1.0 are configured by the project.

## Configure AppKey and Automatic Login

`DemoAccount.kt` is the single configuration file for the demo AppKey and optional automatic-login credentials:

```text
app/src/main/kotlin/com/netease/yunxin/kit/im/os/demo/DemoAccount.kt
```

Update the following values:

```kotlin
internal object DemoAccount {
    const val APP_KEY = "YOUR_OVERSEAS_APP_KEY"
    const val ACCOUNT = "YOUR_ACCOUNT_ID"
    const val TOKEN = "YOUR_LOGIN_TOKEN"
}
```

- `APP_KEY` is required for NIM IM and RTC initialization.
- `ACCOUNT` is the Yunxin account ID used for login.
- `TOKEN` is the login token corresponding to `ACCOUNT`.
- When both `ACCOUNT` and `TOKEN` are non-empty, the app logs in automatically during startup.
- When either value is empty, the app opens the login page and waits for manual input.

The application first checks whether the NIM SDK already has a valid login session. It only starts automatic login when the SDK is not already logged in, which avoids duplicate login requests during a cold start.

> `DemoAccount.kt` is intended for local Demo configuration. Do not commit real account credentials or tokens to a public repository, and do not use embedded tokens in production applications. Production apps should obtain short-lived tokens from a secure server-side service.

## Manual Login

When `ACCOUNT` or `TOKEN` is empty, use the login page:

1. Build and install the debug APK.
2. Launch the app and select **Account Login**.
3. Enter a valid Yunxin account ID in the **Account** field.
4. Enter the corresponding SDK login token in the **Token** field.
5. Tap **Login**.
6. After successful login, the app opens the main page and stores the credentials locally for the next launch.

To switch accounts, log out first and sign in with another account. If login fails, verify that the account, token, AppKey, and service region belong to the same Yunxin application.

## Build and Run

### Build the debug APK

```bash
./gradlew :app:assembleDebug
```

The APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Build all modules

```bash
./gradlew :app:compileDebugKotlin \
  :chatcore:compileDebugKotlin \
  :ui-conversation:compileDebugKotlin \
  :ui-contact:compileDebugKotlin \
  :ui-chat:compileDebugKotlin \
  :common-picturechoose:compileDebugKotlin
```

## License

MIT. See [LICENSE](LICENSE) for details.
