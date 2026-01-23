//
//  ContentView.swift
//  iosApp
//
//  Created by Chris K on 22/01/2026.
//

import SwiftUI
import shared
#if canImport(UIKit)
import UIKit
#endif

struct ContentView: View {
    @StateObject private var authViewModel = AuthViewModel()

    var body: some View {
        VStack {
            switch authViewModel.authState {
            case is AuthState.Authenticated:
                // User is authenticated, show the main app content
                Text("Welcome, " + ((authViewModel.authState as? AuthState.Authenticated)?.userEmail ?? "user"))
                Button("Sign Out") {
                    Task { @MainActor in
                        authViewModel.signOut()
                    }
                }
            case is AuthState.Loading:
                ProgressView()
            default:
                // User is not authenticated, show the sign-in button
                SignInButton {
                    Task { @MainActor in
                        authViewModel.signIn()
                    }
                }
            }
        }
        .onAppear {
            // Get the root view controller to present the sign-in sheet
#if canImport(UIKit)
            if let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
               let rootViewController = windowScene.windows.first?.rootViewController {
                authViewModel.configure(rootViewController: rootViewController)
            }
#endif
        }
    }
}

// A simple sign-in button view
struct SignInButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text("Sign in with Google")
                .padding()
                .background(Color.blue)
                .foregroundColor(.white)
                .cornerRadius(8)
        }
    }
}
