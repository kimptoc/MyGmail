import Foundation
import shared // Import the shared module

@MainActor
class AuthViewModel: ObservableObject {
    @Published var authState: AuthState = AuthState.Unauthenticated()

    private var authRepository: IosAuthRepository?

    func configure(rootViewController: UIViewController) {
        self.authRepository = IosDependencies.shared.getAuthRepository(
            rootViewController: rootViewController
        )

        // Observe the auth state from the repository
        authRepository?.authState.subscribe { [weak self] state in
            if let state = state {
                self?.authState = state
            }
        }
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
        }
    }

    func signOut() {
        authRepository?.signOut { _, _ in
            print("Signed out.")
        }
    }
}
