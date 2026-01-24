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

@MainActor
class EmailListViewModel: ObservableObject {
    @Published var emailListState: EmailListState = EmailListState.Loading()
    @Published var labelsState: LabelsState = LabelsState.Loading()
    @Published var currentLabel: GmailLabel = GmailLabel.companion.INBOX
    @Published var recentLabelIds: [String] = []
    @Published var userEmail: String = "" // This will be set from AuthViewModel

    private let gmailRepository: GmailRepository
    private let recentLabelsManager: RecentLabelsManager
    private let authRepository: AuthRepository // To get user email

    init(rootViewController: UIViewController) {
        self.gmailRepository = IosDependencies.shared.getGmailRepository(rootViewController: rootViewController)
        self.recentLabelsManager = IosDependencies.shared.getRecentLabelsManager()
        self.authRepository = IosDependencies.shared.getAuthRepository(rootViewController: rootViewController)

        // Observe changes from recentLabelsManager
        Task {
            for await ids in recentLabelsManager.recentLabelIds {
                self.recentLabelIds = ids as! [String]
            }
        }

        // Observe auth state for user email
        Task {
            do {
                for try await authState in authRepository.authState {
                    if let authenticatedState = authState as? AuthStateAuthenticated {
                        self.userEmail = authenticatedState.userEmail
                    } else {
                        self.userEmail = ""
                    }
                }
            } catch {
                print("Error observing auth state: \(error)")
            }
        }
    }

    func loadLabels() {
        Task {
            labelsState = LabelsState.Loading()
            do {
                let labels = try await gmailRepository.getLabels().getOrThrow()
                labelsState = LabelsStateSuccess(labels: labels)
            } catch {
                labelsState = LabelsStateError(message: error.localizedDescription)
            }
        }
    }

    func selectLabel(label: GmailLabel) {
        currentLabel = label
        loadEmailsForCurrentLabel()

        Task {
            await recentLabelsManager.addRecentLabel(labelId: label.id)
        }
    }

    func loadEmails() {
        loadEmailsForCurrentLabel()
    }

    private func loadEmailsForCurrentLabel() {
        Task {
            emailListState = EmailListState.Loading()
            do {
                let emailsResult = try await gmailRepository.getEmailsByLabel(labelId: currentLabel.id).getOrThrow()
                emailListState = EmailListStateSuccess(
                    emails: emailsResult.emails,
                    nextPageToken: emailsResult.nextPageToken,
                    isLoadingMore: false
                )
            } catch {
                emailListState = EmailListStateError(message: error.localizedDescription)
            }
        }
    }

    func loadMoreEmails() {
        guard let currentSuccessState = emailListState as? EmailListStateSuccess,
              let nextPageToken = currentSuccessState.nextPageToken,
              !currentSuccessState.isLoadingMore else {
            return
        }

        Task {
            emailListState = EmailListStateSuccess(
                emails: currentSuccessState.emails,
                nextPageToken: currentSuccessState.nextPageToken,
                isLoadingMore: true
            )
            do {
                let emailsResult = try await gmailRepository.getEmailsByLabel(
                    labelId: currentLabel.id,
                    pageToken: nextPageToken
                ).getOrThrow()

                emailListState = EmailListStateSuccess(
                    emails: currentSuccessState.emails + emailsResult.emails,
                    nextPageToken: emailsResult.nextPageToken,
                    isLoadingMore: false
                )
            } catch {
                emailListState = EmailListStateSuccess(
                    emails: currentSuccessState.emails,
                    nextPageToken: currentSuccessState.nextPageToken,
                    isLoadingMore: false
                )
                // Optionally handle error more visibly
            }
        }
    }

    func signOut() {
        Task {
            await authRepository.signOut()
            emailListState = EmailListState.Loading() // Clear emails on sign out
        }
    }
}

@MainActor
class EmailDetailViewModel: ObservableObject {
    @Published var emailDetailState: EmailDetailState = EmailDetailState.Idle()

    private let emailId: String
    private let gmailRepository: GmailRepository

    init(emailId: String, rootViewController: UIViewController) {
        self.emailId = emailId
        self.gmailRepository = IosDependencies.shared.getGmailRepository(rootViewController: rootViewController)
    }

    func loadEmailDetail() {
        Task {
            emailDetailState = EmailDetailState.Loading()
            do {
                let emailDetail = try await gmailRepository.getEmailDetail(emailId: emailId).getOrThrow()
                emailDetailState = EmailDetailStateSuccess(emailDetail: emailDetail)

                // Mark as read
                _ = await gmailRepository.markAsRead(emailId: emailId)
            } catch {
                emailDetailState = EmailDetailStateError(message: error.localizedDescription)
            }
        }
    }

    func clearEmailDetail() {
        emailDetailState = EmailDetailState.Idle()
    }
}


struct ContentView: View {
    @EnvironmentObject var authViewModel: AuthViewModel
    @StateObject private var emailListViewModel: EmailListViewModel
    @State private var showingMailDetail: Bool = false
    @State private var selectedEmailId: String? = nil
    @State private var showingDrawer: Bool = false

    init() {
#if canImport(UIKit)
        if let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
           let rootViewController = windowScene.windows.first?.rootViewController {
            _emailListViewModel = StateObject(wrappedValue: EmailListViewModel(rootViewController: rootViewController))
        } else {
            fatalError("Could not get root view controller for EmailListViewModel initialization.")
        }
#else
        _emailListViewModel = StateObject(wrappedValue: EmailListViewModel(rootViewController: UIViewController()))
#endif
    }

    var body: some View {
        VStack {
            switch authViewModel.authState {
            case is AuthStateAuthenticated:
                NavigationStack {
                    ZStack {
                        mainContent
                            .toolbar {
                                ToolbarItem(placement: .navigationBarLeading) {
                                    Button {
                                        showingDrawer.toggle()
                                    } label: {
                                        Image(systemName: "line.horizontal.3")
                                    }
                                }
                                ToolbarItem(placement: .navigationBarTrailing) {
                                    Button {
                                        emailListViewModel.loadEmails()
                                    } label: {
                                        Image(systemName: "arrow.clockwise")
                                    }
                                }
                            }

                        if showingDrawer {
                            GeometryReader { geometry in
                                HStack {
                                    DrawerContent(
                                        emailListViewModel: emailListViewModel,
                                        authViewModel: authViewModel,
                                        onCloseDrawer: { showingDrawer = false }
                                    )
                                    .frame(width: geometry.size.width * 0.7)
                                    .background(.white)
                                    .shadow(radius: 5)
                                    Spacer()
                                }
                            }
                            .background(Color.black.opacity(0.3).onTapGesture {
                                showingDrawer = false
                            })
                            .edgesIgnoringSafeArea(.all)
                            .transition(.move(edge: .leading))
                            .animation(.easeInOut, value: showingDrawer)
                        }
                    }
                }
                .onAppear {
                    emailListViewModel.loadLabels()
                    emailListViewModel.loadEmails()
                }
            case is AuthStateLoading:
                ProgressView()
            default:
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

    @ViewBuilder
    private var mainContent: some View {
        Group {
            switch emailListViewModel.emailListState {
            case is EmailListStateLoading:
                ProgressView("Loading Emails...")
            case let success as EmailListStateSuccess:
                if success.emails.isEmpty {
                    Text("No emails in this folder.")
                        .foregroundColor(.gray)
                } else {
                    List {
                        ForEach(success.emails, id: \.id) { email in
                            EmailItemView(email: email)
                                .onTapGesture {
                                    selectedEmailId = email.id
                                    showingMailDetail = true
                                }
                        }

                        if let nextPageToken = success.nextPageToken, !success.isLoadingMore {
                            ProgressView()
                                .onAppear {
                                    emailListViewModel.loadMoreEmails()
                                }
                        } else if success.isLoadingMore {
                            ProgressView()
                        }
                    }
                    .navigationTitle(emailListViewModel.currentLabel.name)
                }
            case let error as EmailListStateError:
                VStack {
                    Text("Error: \(error.message)")
                        .foregroundColor(.red)
                    Button("Retry") {
                        emailListViewModel.loadEmails()
                    }
                }
            default:
                Text("Unexpected State")
            }
        }
        .sheet(isPresented: $showingMailDetail) {
            if let id = selectedEmailId {
                EmailDetailScreen(emailId: id)
            } else {
                Text("Error: No email selected.")
            }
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

struct EmailItemView: View {
    let email: Email

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(email.getFromName())
                .font(.headline)
                .fontWeight(email.isUnread ? .bold : .regular)
            Text(email.subject)
                .font(.subheadline)
                .fontWeight(email.isUnread ? .semibold : .regular)
                .lineLimit(1)
            Text(email.snippet)
                .font(.caption)
                .foregroundColor(.gray)
                .lineLimit(2)
        }
        .padding(.vertical, 4)
    }
}

struct DrawerContent: View {
    @ObservedObject var emailListViewModel: EmailListViewModel
    @ObservedObject var authViewModel: AuthViewModel
    var onCloseDrawer: () -> Void

    var body: some View {
        VStack(alignment: .leading) {
            Text("MyGmail")
                .font(.title2)
                .padding(.bottom, 5)

            Text(emailListViewModel.userEmail)
                .font(.subheadline)
                .foregroundColor(.gray)
                .padding(.bottom, 10)

            Divider()

            ScrollView {
                // Recent Labels
                if !emailListViewModel.recentLabelIds.isEmpty {
                    Text("Recent")
                        .font(.caption)
                        .foregroundColor(.gray)
                        .padding(.top, 10)
                    ForEach(emailListViewModel.recentLabelIds, id: \.self) { labelId in
                        if let label = (emailListViewModel.labelsState as? LabelsStateSuccess)?.labels.first(where: { $0.id == labelId }) {
                            LabelRow(label: label, isSelected: label.id == emailListViewModel.currentLabel.id) {
                                emailListViewModel.selectLabel(label: label)
                                onCloseDrawer()
                            }
                        }
                    }
                    Divider()
                }

                // All Labels
                Text("All Labels")
                    .font(.caption)
                    .foregroundColor(.gray)
                    .padding(.top, 10)
                if let labels = (emailListViewModel.labelsState as? LabelsStateSuccess)?.labels.sorted(by: { $0.name < $1.name }) {
                    ForEach(labels, id: \.id) { label in
                        LabelRow(label: label, isSelected: label.id == emailListViewModel.currentLabel.id) {
                            emailListViewModel.selectLabel(label: label)
                            onCloseDrawer()
                        }
                    }
                } else if emailListViewModel.labelsState is LabelsStateLoading {
                    ProgressView()
                } else if let error = emailListViewModel.labelsState as? LabelsStateError {
                    Text("Error loading labels: \(error.message)")
                        .foregroundColor(.red)
                }
            }

            Spacer()

            Divider()

            Button("Sign Out") {
                emailListViewModel.signOut()
                onCloseDrawer()
            }
            .padding(.vertical, 10)
        }
        .padding()
    }
}

struct LabelRow: View {
    let label: GmailLabel
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack {
                Image(systemName: iconName(for: label.id))
                    .foregroundColor(isSelected ? .blue : .primary)
                Text(label.name)
                    .foregroundColor(isSelected ? .blue : .primary)
                Spacer()
            }
            .padding(.vertical, 8)
            .background(isSelected ? Color.blue.opacity(0.1) : Color.clear)
            .cornerRadius(5)
        }
    }

    private func iconName(for labelId: String) -> String {
        switch labelId {
        case "INBOX": return "tray.fill"
        case "SENT": return "paperplane.fill"
        case "DRAFT": return "doc.on.doc.fill"
        case "STARRED": return "star.fill"
        case "TRASH": return "trash.fill"
        case "SPAM": return "hand.raised.fill"
        case "IMPORTANT": return "exclamationmark.circle.fill"
        default: return "folder.fill"
        }
    }
}

struct EmailDetailScreen: View {
    let emailId: String
    @StateObject private var emailDetailViewModel: EmailDetailViewModel

    init(emailId: String) {
        self.emailId = emailId
        // This is a workaround to pass rootViewController
#if canImport(UIKit)
        if let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
           let rootViewController = windowScene.windows.first?.rootViewController {
            _emailDetailViewModel = StateObject(wrappedValue: EmailDetailViewModel(emailId: emailId, rootViewController: rootViewController))
        } else {
            fatalError("Could not get root view controller for EmailDetailViewModel initialization.")
        }
#else
        _emailDetailViewModel = StateObject(wrappedValue: EmailDetailViewModel(emailId: emailId, rootViewController: UIViewController()))
#endif
    }

    var body: some View {
        Group {
            switch emailDetailViewModel.emailDetailState {
            case is EmailDetailStateLoading:
                ProgressView("Loading Email...")
            case let success as EmailDetailStateSuccess:
                ScrollView {
                    VStack(alignment: .leading, spacing: 10) {
                        Text(success.emailDetail.subject)
                            .font(.title)
                            .fontWeight(.bold)

                        Text("From: \(success.emailDetail.from)")
                            .font(.subheadline)
                            .foregroundColor(.gray)

                        if let to = success.emailDetail.to, !to.isEmpty {
                            Text("To: \(to)")
                                .font(.subheadline)
                                .foregroundColor(.gray)
                        }

                        Divider()

                        if let htmlBody = success.emailDetail.htmlBody {
                            // Basic HTML rendering. In a real app, you'd use a WebView or similar.
                            Text("HTML Content (placeholder)")
                                .font(.body)
                                .padding(.top, 5)
                            Text(htmlBody)
                                .font(.caption)
                                .foregroundColor(.secondary)
                                .lineLimit(5)
                        } else if let plainTextBody = success.emailDetail.plainTextBody {
                            Text(plainTextBody)
                                .font(.body)
                                .padding(.top, 5)
                        } else {
                            Text("No content found for this email.")
                                .font(.body)
                                .foregroundColor(.gray)
                        }
                    }
                    .padding()
                }
                .navigationTitle("")
                .navigationBarTitleDisplayMode(.inline)
            case let error as EmailDetailStateError:
                VStack {
                    Text("Error: \(error.message)")
                        .foregroundColor(.red)
                    Button("Retry") {
                        // Implement retry logic if needed
                    }
                }
                .navigationTitle("Error")
            default:
                Text("Select an email to view details.")
                    .navigationTitle("Email Details")
            }
        }
        .onAppear {
            emailDetailViewModel.loadEmailDetail()
        }
        .onDisappear {
            emailDetailViewModel.clearEmailDetail()
        }
    }
}