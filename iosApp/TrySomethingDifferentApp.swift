import Shared
import SwiftUI
import UIKit

@main
struct TrySomethingDifferentApp: App {
    var body: some Scene {
        WindowGroup {
            MenuRoot().ignoresSafeArea()
        }
    }
}

private struct MenuRoot: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
