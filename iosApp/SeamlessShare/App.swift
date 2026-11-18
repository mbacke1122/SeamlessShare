import SwiftUI
import SharedApp

// Point d'entrée de l'app iPhone : l'interface est en Compose Multiplatform (code Kotlin commun),
// la découverte Bonjour est fournie par le code Swift (BonjourBrowser).
@main
struct SeamlessShareIOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea()
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    private let browser = BonjourBrowser()

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(browser: browser)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
