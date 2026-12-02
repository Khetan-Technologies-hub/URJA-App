import Foundation
import UIKit
import FirebaseCore
import GoogleSignIn
import Shared

/// Swift implementation of the Kotlin `GoogleSignInHandler` bridge.
final class GoogleSignInHandlerImpl: NSObject, GoogleSignInHandler {
    @objc func signIn(callback: GoogleSignInCallback) {
        // GIDSignIn must be driven on the main thread.
        DispatchQueue.main.async {
            guard let clientID = FirebaseApp.app()?.options.clientID else {
                callback.onFailure(message: "Google sign-in is unavailable. Please restart the app.")
                return
            }
            guard let presenter = Self.presentingViewController() else {
                callback.onFailure(message: "Google sign-in could not open. Please try again.")
                return
            }

            GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
            GIDSignIn.sharedInstance.signIn(withPresenting: presenter) { result, error in
                if let error {
                    callback.onFailure(message: Self.message(for: error))
                    return
                }
                guard let idToken = result?.user.idToken?.tokenString else {
                    callback.onFailure(message: "Google sign-in did not return a credential. Please try again.")
                    return
                }
                callback.onSuccess(idToken: idToken, accessToken: result?.user.accessToken.tokenString)
            }
        }
    }

    // MARK: - Error classification

    /// Mirrors the Android actual: distinguish user cancellation, network failures and real
    /// auth failures so the UI can show a meaningful message.
    private static func message(for error: Error) -> String {
        let nsError = error as NSError

        // User cancellation (GIDSignInErrorCodeCanceled == -5).
        if nsError.domain == kGIDSignInErrorDomain && nsError.code == -5 {
            return "Sign-in cancelled. Try again."
        }
        if let underlying = nsError.userInfo[NSUnderlyingErrorKey] as? NSError,
           underlying.domain == kGIDSignInErrorDomain && underlying.code == -5 {
            return "Sign-in cancelled. Try again."
        }

        if isNetworkError(nsError) {
            return "No Internet. Check your connection and try again."
        }

        return "Google sign-in failed. Try again."
    }

    private static func isNetworkError(_ error: NSError) -> Bool {
        if error.domain == NSURLErrorDomain {
            return true
        }
        if let underlying = error.userInfo[NSUnderlyingErrorKey] as? NSError,
           isNetworkError(underlying) {
            return true
        }
        let needles = ["network", "internet", "connection", "offline", "timeout", "timed out",
                       "unable to resolve", "not connected"]
        let haystack = (error.localizedDescription + " " +
            error.userInfo.values.compactMap { $0 as? String }.joined(separator: " ")).lowercased()
        return needles.contains { haystack.contains($0) }
    }

    // MARK: - Presentation

    private static func presentingViewController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let window = scenes.flatMap { $0.windows }.first { $0.isKeyWindow } ?? scenes.first?.windows.first
        var controller = window?.rootViewController
        while let presented = controller?.presentedViewController {
            controller = presented
        }
        return controller
    }
}

enum GoogleSignInBridgeRegistration {
    /// Called once at launch, after FirebaseApp.configure().
    static func register() {
        GoogleSignInBridge.shared.handler = GoogleSignInHandlerImpl()
    }
}