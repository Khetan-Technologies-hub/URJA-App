import AuthenticationServices
import CryptoKit
import FirebaseAuth
import Foundation
import UIKit
import Shared

/// Swift implementation of the Kotlin `AppleSignInHandler` bridge.
final class AppleSignInHandlerImpl: NSObject, AppleSignInHandler {
    /// Strong reference so the controller delegate outlives `signIn` until it completes.
    private var activeFlow: AppleSignInFlow?

    @objc func revokeAppleToken(authorizationCode: String, revokeCallback: AppleRevokeCallback) {
        DispatchQueue.main.async {
            Auth.auth().revokeToken(withAuthorizationCode: authorizationCode) { error in
                if let error {
                    let nsError = error as NSError
                    let offline = nsError.domain == NSURLErrorDomain
                        || nsError.code == AuthErrorCode.networkError.rawValue
                    revokeCallback.onRevokeFailed(message: offline
                        ? "No Internet. Check your connection and try again."
                        : "Couldn't remove the Sign in with Apple link. Try again.")
                } else {
                    revokeCallback.onRevoked()
                }
            }
        }
    }

    @objc func signInWithApple(callback: AppleSignInCallback) {
        DispatchQueue.main.async {
            guard self.activeFlow == nil else {
                callback.onFailure(message: "Apple sign-in is already in progress.")
                return
            }
            let flow = AppleSignInFlow(callback: callback) { [weak self] in self?.activeFlow = nil }
            self.activeFlow = flow
            flow.start()
        }
    }
}

private final class AppleSignInFlow: NSObject, ASAuthorizationControllerDelegate,
    ASAuthorizationControllerPresentationContextProviding {
    private let callback: AppleSignInCallback
    private let onDone: () -> Void
    private let rawNonce = AppleSignInFlow.randomNonce()

    init(callback: AppleSignInCallback, onDone: @escaping () -> Void) {
        self.callback = callback
        self.onDone = onDone
    }

    func start() {
        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = [.fullName, .email]
        request.nonce = Self.sha256(rawNonce)
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        controller.performRequests()
    }

    func authorizationController(controller: ASAuthorizationController,
                                 didCompleteWithAuthorization authorization: ASAuthorization) {
        defer { onDone() }
        guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
              let tokenData = credential.identityToken,
              let idToken = String(data: tokenData, encoding: .utf8) else {
            callback.onFailure(message: "Apple sign-in did not return a credential. Please try again.")
            return
        }
        let authorizationCode = credential.authorizationCode.flatMap { String(data: $0, encoding: .utf8) }
        callback.onSuccess(idToken: idToken, rawNonce: rawNonce,
                           givenName: credential.fullName?.givenName,
                           familyName: credential.fullName?.familyName,
                           authorizationCode: authorizationCode)
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        defer { onDone() }
        let nsError = error as NSError
        if nsError.domain == ASAuthorizationError.errorDomain,
           nsError.code == ASAuthorizationError.canceled.rawValue {
            callback.onFailure(message: "Sign-in cancelled. Try again.")
        } else if nsError.domain == NSURLErrorDomain {
            callback.onFailure(message: "No Internet. Check your connection and try again.")
        } else {
            callback.onFailure(message: "Apple sign-in failed. Try again.")
        }
    }

    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        return scenes.flatMap { $0.windows }.first { $0.isKeyWindow }
            ?? scenes.first?.windows.first
            ?? ASPresentationAnchor()
    }

    // MARK: - Nonce

    private static func randomNonce(length: Int = 32) -> String {
        let charset = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
        var bytes = [UInt8](repeating: 0, count: length)
        let status = SecRandomCopyBytes(kSecRandomDefault, length, &bytes)
        precondition(status == errSecSuccess, "Unable to generate a secure nonce")
        // Modulo bias is negligible for a nonce (64 symbols divides 256 evenly).
        return String(bytes.map { charset[Int($0) % charset.count] })
    }

    private static func sha256(_ input: String) -> String {
        SHA256.hash(data: Data(input.utf8)).map { String(format: "%02x", $0) }.joined()
    }
}

enum AppleSignInBridgeRegistration {
    /// Called once at launch, after FirebaseApp.configure().
    static func register() {
        AppleSignInBridge.shared.handler = AppleSignInHandlerImpl()
    }
}
