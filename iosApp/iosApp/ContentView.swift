import UIKit
import SwiftUI
import GoogleSignIn
import Shared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Self.Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
            .onOpenURL { url in
                // urja:// links go to the shared app (#80); every other URL, including the
                // Google sign-in redirect, still goes to Google Sign-In.
                if url.scheme?.lowercased() == UrjaDeepLink.shared.SCHEME {
                    DeepLinkInbox.shared.offer(uri: url.absoluteString)
                } else {
                    _ = GIDSignIn.sharedInstance.handle(url)
                }
            }
    }
}