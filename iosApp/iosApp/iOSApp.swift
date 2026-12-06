import SwiftUI
import FirebaseAuth
import FirebaseCore
import FirebaseFirestore
import FirebaseMessaging
import GoogleSignIn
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

class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {
    private var authStateHandle: AuthStateDidChangeListenerHandle?
    private var currentUid: String?
    private var fcmToken: String?

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        FirebaseApp.configure()
        GoogleSignInBridgeRegistration.register()
        UNUserNotificationCenter.current().delegate = self
        Messaging.messaging().delegate = self
        authStateHandle = Auth.auth().addStateDidChangeListener { [weak self] _, user in
            guard let self else { return }
            let nextUid = user?.uid
            self.currentUid = nextUid
            if nextUid != nil {
                self.syncDeviceRegistration()
            }
        }
        NotificationCenter.default.addObserver(
            self,
            selector: #selector(notificationPreferencesChanged),
            name: UserDefaults.didChangeNotification,
            object: nil
        )
        return true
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
        if let category = notification.request.content.userInfo["category"] as? String,
           !isCategoryEnabled(category) {
            completionHandler([])
            return
        }
        completionHandler([.banner, .sound])
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter,
                               didReceive response: UNNotificationResponse,
                               withCompletionHandler completionHandler: @escaping () -> Void) {
        if let matchId = response.notification.request.content.userInfo["matchId"] as? String {
            UserDefaults.standard.set(matchId, forKey: "urja_pending_notification_match_id")
        }
        completionHandler()
    }

    func application(_ app: UIApplication,
                     open url: URL,
                     options: [UIApplication.OpenURLOptionsKey: Any] = [:]) -> Bool {
        return GIDSignIn.sharedInstance.handle(url)
    }

    @objc private func notificationPreferencesChanged() {
        syncDeviceRegistration()
    }

    private func syncDeviceRegistration() {
        guard let uid = currentUid, let token = fcmToken else { return }
        UNUserNotificationCenter.current().getNotificationSettings { [weak self] settings in
            guard let self else { return }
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
                    "categories": self.notificationCategories,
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

    private var deviceId: String {
        let defaults = UserDefaults.standard
        if let saved = defaults.string(forKey: "urja_remote_notification_device_id") {
            return saved
        }
        let generated = UUID().uuidString
        defaults.set(generated, forKey: "urja_remote_notification_device_id")
        return generated
    }

    private var notificationCategories: [String: Bool] {
        let defaults = UserDefaults.standard
        func enabled(_ key: String) -> Bool {
            defaults.object(forKey: key) == nil || defaults.bool(forKey: key)
        }
        return [
            "matchStarting": enabled("urja_notification_match_starting"),
            "liveUpdates": enabled("urja_notification_live_updates"),
            "resultsPosted": enabled("urja_notification_results_posted"),
            "pointsAwarded": enabled("urja_notification_points_awarded")
        ]
    }

    private func isCategoryEnabled(_ category: String) -> Bool {
        notificationCategories[category] ?? false
    }
}
