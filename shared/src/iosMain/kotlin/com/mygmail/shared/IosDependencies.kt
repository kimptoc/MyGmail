package com.mygmail.shared

import com.mygmail.shared.manager.RecentLabelsManager
import com.mygmail.shared.manager.RecentLabelsManagerFactory
import com.mygmail.shared.repository.AuthRepository
import com.mygmail.shared.repository.GmailRepository
import com.mygmail.shared.repository.IosAuthRepository
import com.mygmail.shared.repository.IosGmailRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import platform.UIKit.UIViewController

object IosDependencies {
    private var authRepository: AuthRepository? = null
    private var gmailRepository: GmailRepository? = null
    private var recentLabelsManager: RecentLabelsManager? = null
    private var httpClient: HttpClient? = null

    fun getAuthRepository(rootViewController: UIViewController): AuthRepository {
        if (authRepository == null) {
            authRepository = IosAuthRepository(rootViewController)
        }
        return authRepository!!
    }

    fun getGmailRepository(rootViewController: UIViewController): GmailRepository {
        if (gmailRepository == null) {
            val authRepo = getAuthRepository(rootViewController)
            gmailRepository = IosGmailRepository(authRepo, getHttpClient())
        }
        return gmailRepository!!
    }

    fun getRecentLabelsManager(): RecentLabelsManager {
        if (recentLabelsManager == null) {
            recentLabelsManager = RecentLabelsManagerFactory().create()
        }
        return recentLabelsManager!!
    }

    private fun getHttpClient(): HttpClient {
        if (httpClient == null) {
            httpClient = HttpClient(Darwin)
        }
        return httpClient!!
    }
}
