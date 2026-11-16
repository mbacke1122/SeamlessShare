# SeamlessShare

SeamlessShare is a production-ready, ultra-fast cross-platform file and clipboard transfer solution built using Kotlin Multiplatform (KMP), Jetpack Compose, and Network Service Discovery (NSD/mDNS). It supports high-speed transfers between Android and Desktop devices seamlessly across local Wi-Fi networks, as well as a PIN-authenticated Web Portal for instant access via any web browser.

## Features

- **Cross-Platform Transfer:** Real-time discovery and transfer between Android and Desktop clients via Kotlin Multiplatform.
- **PIN-Authenticated Web Portal:** Instant browser-based transfers with complete security controls.
- **File Previews:** Direct in-browser visualization of images, videos, texts, and PDFs before downloading.
- **Intelligent Storage Hub:** Automatic categorization and tracking of public files under the `SeamlessShare` subfolder.
- **Security-First Architecture:** Local transfer validation with randomized verification pin codes.

## Getting Started

### Prerequisites
- Android Studio Ladybug (or newer)
- JDK 17 or JDK 21

### Running the App
1. Clone or open this repository in Android Studio.
2. Let Gradle sync and configure the modules (`:app`, `:sharedapp`, `:desktopapp`).
3. Deploy the `:app` configuration to an Android device or emulator, or build the `:desktopapp` for the desktop client.
