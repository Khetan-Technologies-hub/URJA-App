import SwiftUI
import FirebaseAnalytics
import FirebaseAuth
import FirebaseCore
import FirebaseFirestore
import FirebaseMessaging
import GoogleSignIn
import Shared
import UserNotifications

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

/// Debug builds only (#93): set `URJA_EMULATOR_HOST` (for example 127.0.0.1 on the Simulator,
/// or your Mac's LAN IP on an iPhone) in Edit Scheme > Run > Environment Variables to use the
/// local Firebase emulators. Release builds compile this to nothing, and the shared code also
/// refuses any host when it isn't told this is a debug build.
private func connectFirebaseEmulatorsIfRequested() {
#if DEBUG
    let host = ProcessInfo.processInfo.environment["URJA_EMULATOR_HOST"]
    FirebaseEmulators.shared.connect(isDebugBuild: true, configuredHost: host)
#endif
}

class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {
    private var authStateHandle: AuthStateDidChangeListenerHandle?
    private var profileListener: ListenerRegistration?
    private var currentUid: String?
    private var profileCompleteUid: String?
    private var fcmToken: String?

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        FirebaseApp.configure()
        connectFirebaseEmulatorsIfRequested()
        // The full-screen stream turns the app to landscape and back (#121).
        UrjaOrientation.shared.onChange = { [weak self] in self?.applyAllowedOrientations() }
        GoogleSignInBridgeRegistration.register()
        AppleSignInBridgeRegistration.register()
        UNUserNotificationCenter.current().delegate = self
        clearLegacySampleNotifications()
        Messaging.messaging().delegate = self
        authStateHandle = Auth.auth().addStateDidChangeListener { [weak self] _, user in
            guard let self else { return }
            let nextUid = user?.uid
            let previousUid = self.currentUid
            self.profileListener?.remove()
            self.profileListener = nil
            self.currentUid = nextUid
            self.profileCompleteUid = nil
            Analytics.setUserProperty(nil, forName: "profile_complete")
            if let previousUid, previousUid != nextUid, nextUid != nil {
                self.removeDeviceRegistration(for: previousUid)
            }
            guard let uid = nextUid else { return }
            self.profileListener = Firestore.firestore()
                .collection("users")
                .document(uid)
                .addSnapshotListener { [weak self] snapshot, error in
                    guard let self else { return }
                    guard self.currentUid == uid else { return }
                    if let error {
                        NSLog("Could not check profile completion for push registration: %@", error.localizedDescription)
                        self.profileCompleteUid = nil
                        Analytics.setUserProperty(nil, forName: "profile_complete")
                        // A signed-out or deleted account has nothing to clean up (and no right to).
                        if Auth.auth().currentUser?.uid == uid { self.removeDeviceRegistration(for: uid) }
                        return
                    }
                    // No profile document (e.g. the account was just deleted): no device writes or deletes.
                    guard snapshot?.exists == true else {
                        self.profileCompleteUid = nil
                        Analytics.setUserProperty(nil, forName: "profile_complete")
                        return
                    }
                    guard snapshot?.get("profileComplete") as? Bool == true else {
                        self.profileCompleteUid = nil
                        Analytics.setUserProperty(nil, forName: "profile_complete")
                        self.removeDeviceRegistration(for: uid)
                        return
                    }
                    self.profileCompleteUid = uid
                    Analytics.setUserProperty("true", forName: "profile_complete")
                    self.syncDeviceRegistration()
                }
        }
        return true
    }

    /// Phones stay in portrait, tablets turn freely, and the full-screen stream is landscape (#121).
    func application(_ application: UIApplication,
                     supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        allowedOrientations
    }

    private var allowedOrientations: UIInterfaceOrientationMask {
        let isPhone = UIDevice.current.userInterfaceIdiom == .phone
        var mask: UIInterfaceOrientationMask = []
        if UrjaOrientation.shared.allowsPortrait(isPhone: isPhone) {
            mask.formUnion(isPhone ? .portrait : [.portrait, .portraitUpsideDown])
        }
        if UrjaOrientation.shared.allowsLandscape(isPhone: isPhone) {
            mask.formUnion(.landscape)
        }
        return mask
    }

    private func applyAllowedOrientations() {
        let mask = allowedOrientations
        for case let scene as UIWindowScene in UIApplication.shared.connectedScenes {
            scene.keyWindow?.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations()
            scene.requestGeometryUpdate(.iOS(interfaceOrientations: mask)) { error in
                NSLog("Could not change orientation: %@", error.localizedDescription)
            }
        }
    }

    func application(_ application: UIApplication,
                     didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        Messaging.messaging().apnsToken = deviceToken
        Messaging.messaging().token { [weak self] token, error in
            if let error {
                NSLog("Could not obtain an FCM registration token: %@", error.localizedDescription)
                return
            }
            self?.fcmToken = token
            self?.syncDeviceRegistration()
        }
    }

    func application(_ application: UIApplication,
                     didFailToRegisterForRemoteNotificationsWithError error: Error) {
        NSLog("Failed to register for APNs: %@", error.localizedDescription)
    }

    func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        self.fcmToken = fcmToken
        syncDeviceRegistration()
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter,
                               willPresent notification: UNNotification,
                               withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .sound])
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter,
                               didReceive response: UNNotificationResponse,
                               withCompletionHandler completionHandler: @escaping () -> Void) {
        if let matchId = response.notification.request.content.userInfo["matchId"] as? String {
            // Opened through the same urja:// parser as any other link (#80).
            DeepLinkInbox.shared.offer(uri: UrjaDeepLink.shared.forNotificationMatch(matchId: matchId))
        }
        completionHandler()
    }

    func application(_ app: UIApplication,
                     open url: URL,
                     options: [UIApplication.OpenURLOptionsKey: Any] = [:]) -> Bool {
        if url.scheme?.lowercased() == UrjaDeepLink.shared.SCHEME {
            DeepLinkInbox.shared.offer(uri: url.absoluteString)
            return true
        }
        return GIDSignIn.sharedInstance.handle(url)
    }

    private func syncDeviceRegistration() {
        guard let uid = currentUid,
              profileCompleteUid == uid,
              let token = fcmToken else { return }
        UNUserNotificationCenter.current().getNotificationSettings { [weak self] settings in
            guard let self else { return }
            guard self.currentUid == uid, self.profileCompleteUid == uid else { return }
            guard settings.authorizationStatus == .authorized ||
                    settings.authorizationStatus == .provisional else {
                self.removeDeviceRegistration(for: uid)
                return
            }
            Firestore.firestore()
                .collection("users")
                .document(uid)
                .collection("notificationDevices")
                .document(self.deviceId)
                .setData([
                    "token": token,
                    "platform": "ios",
                    "profileComplete": true,
                    "categories": FieldValue.delete(),
                    "updatedAt": FieldValue.serverTimestamp()
                ], merge: true) { error in
                    if let error {
                        NSLog("Could not register this device for remote notifications: %@", error.localizedDescription)
                    }
                }
        }
    }

    private func removeDeviceRegistration(for uid: String) {
        Firestore.firestore()
            .collection("users")
            .document(uid)
            .collection("notificationDevices")
            .document(deviceId)
            .delete { error in
                if let error {
                    NSLog("Could not remove the signed-out device registration: %@", error.localizedDescription)
                }
            }
    }

    private func clearLegacySampleNotifications() {
        let identifiers = [
            "kickoff-alert",
            "live-score-update",
            "prediction-won",
            "era-stamp-unlocked"
        ]
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: identifiers)
        center.removeDeliveredNotifications(withIdentifiers: identifiers)
    }

    private var deviceId: String {
        let defaults = UserDefaults.standard
        if let saved = defaults.string(forKey: "urja_remote_notification_device_id") {
            return saved
        }
        let generated = UUID().uuidString
        defaults.set(generated, forKey: "urja_remote_notification_device_id")
        return generated
    }

}
