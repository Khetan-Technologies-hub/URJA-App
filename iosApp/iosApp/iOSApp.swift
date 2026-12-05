import SwiftUI
import FirebaseCore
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

class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        FirebaseApp.configure()
        GoogleSignInBridgeRegistration.register()
        let notificationCenter = UNUserNotificationCenter.current()
        notificationCenter.delegate = self
        let permissionRequestedKey = "urja_notification_permission_requested"
        if !UserDefaults.standard.bool(forKey: permissionRequestedKey) {
            notificationCenter.requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
                UserDefaults.standard.set(true, forKey: permissionRequestedKey)
                UserDefaults.standard.set(granted, forKey: "urja_notification_permission_granted")
            }
        }
        return true
    }

    func application(_ app: UIApplication,
                     open url: URL,
                     options: [UIApplication.OpenURLOptionsKey: Any] = [:]) -> Bool {
        return GIDSignIn.sharedInstance.handle(url)
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound])
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        if let matchId = response.notification.request.content.userInfo["matchId"] as? String {
            UserDefaults.standard.set(matchId, forKey: "urja_pending_notification_match_id")
        }
        completionHandler()
    }
}
