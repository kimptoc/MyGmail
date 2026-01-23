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

    private var authRepository: IosAuthRepository?

    func configure(rootViewController: RootViewController) {
#if canImport(UIKit)
        self.authRepository = IosDependencies.shared.getAuthRepository(
            rootViewController: rootViewController
        )

        if let state = authRepository?.authState.value as? AuthState {
            self.authState = state
        }
#endif
    }

    func signIn() {
        authRepository?.signIn { result, error in
            if let error = error {
                print("Sign-in error: \(error.localizedDescription)")
                return
            }
            if result != nil {
                print("Sign-in successful!")
            }

            if let state = self.authRepository?.authState.value as? AuthState {
                self.authState = state
            }
        }
    }

    func signOut() {
        authRepository?.signOut { _ in
            print("Signed out.")
        }

        if let state = authRepository?.authState.value as? AuthState {
            self.authState = state
        }
    }
}
