import SwiftUI
import UIKit

final class DeskAppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        application.isIdleTimerDisabled = true
        return true
    }
}

@main
struct DeskAODApp: App {
    @UIApplicationDelegateAdaptor(DeskAppDelegate.self) var appDelegate

    var body: some Scene {
        WindowGroup {
            DeskDashboardView()
        }
    }
}
