# EventSphere

EventSphere is a collaborative campus event management application developed for students, organizers, and teachers. It connects event discovery, registration, approval, attendance tracking, certificates, reviews, and post-event media in one role-based Android experience.

## Highlights

- Separate workflows for students, organizers, and teachers
- Event discovery and saved-event support
- Organizer event creation and management
- Teacher review and approval workflow
- Student registration and attendance tracking
- Certificate management
- Event reviews and post-event media
- OpenStreetMap-based event locations

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose with Material 3
- **Architecture:** MVVM with Jetpack ViewModel and Navigation Compose
- **Backend:** Firebase Authentication and Cloud Firestore
- **Storage:** Firebase Storage
- **Maps:** osmdroid / OpenStreetMap
- **Build:** Gradle Kotlin DSL

## Project Structure

```text
app/src/main/java/com/example/eventsphere/
├── firebase/       # Firebase authentication and data repositories
├── model/          # Application data models
├── navigation/     # App routes and navigation setup
├── screens/        # Student, organizer, and teacher interfaces
├── ui/             # Shared components and theme
└── viewmodel/      # Screen state and business logic
```

## Getting Started

### Prerequisites

- Android Studio with SDK 35
- JDK 11 or newer
- A Firebase project

### Installation

1. Clone the repository:

   ```bash
   git clone https://github.com/fahmida-sultana-rifat/EventSphere.git
   cd EventSphere
   ```

2. Open the project in Android Studio.

3. Create a Firebase project and enable:
   - Authentication
   - Cloud Firestore
   - Firebase Storage

4. Register an Android app with the package name `com.example.eventsphere`.

5. Download `google-services.json` from Firebase and place it in:

   ```text
   app/google-services.json
   ```

6. Sync Gradle and run the app on an Android device or emulator.

## Build

```bash
./gradlew assembleDebug
```

For a release build:

```bash
./gradlew assembleRelease
```

## Collaboration

This project was developed collaboratively by a team of developers. Contributions are coordinated through GitHub issues and pull requests.

## Contributing

Contributions, issue reports, and feature suggestions are welcome. Please open an issue before proposing substantial changes.

## Author

**Fahmida Sultana**  
[GitHub](https://github.com/fahmida-sultana-rifat)
