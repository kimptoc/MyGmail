import Foundation
import shared // Import the shared module
#if canImport(UIKit)
import UIKit
#endif

#if canImport(UIKit)
typealias RootViewController = UIViewController
#else
typealias RootViewController = AnyObject
#endif

@MainActor
class AuthViewModel: ObservableObject {
    @Published var authState: AuthState = AuthState.Unauthenticated()

    private var authRepository: AuthRepository?

    func configure(rootViewController: RootViewController) {
        self.authRepository = IosDependencies.shared.getAuthRepository(rootViewController: rootViewController)

        // Update the UI with the current auth state
        updateAuthState()
    }

    private func updateAuthState() {
        // Get the current state from the repository
        if let currentState = self.authRepository?.authState.value as? AuthState {
            self.authState = currentState
        }
    }

    func signIn() {
        Task {
            do {
                try await authRepository?.signIn()
                // Update state after sign in
                await MainActor.run {
                    updateAuthState()
                }
            } catch {
                print("Sign-in error: \(error.localizedDescription)")
                // Update state in case of error
                await MainActor.run {
                    updateAuthState()
                }
            }
        }
    }

    func signOut() {
        Task {
            do {
                try await authRepository?.signOut()
            } catch {
                print("Sign-out error: \(error.localizedDescription)")
            }
            // Update state after sign out
            await MainActor.run {
                updateAuthState()
            }
        }
    }
}
